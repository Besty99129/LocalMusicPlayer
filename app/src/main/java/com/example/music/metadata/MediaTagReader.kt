package com.example.music.metadata

import android.content.Context
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.util.Locale

/** 从音频文件本身读出来的标签。FLAC 的 Vorbis Comment、MP3 的 ID3 都汇总成这个结构。 */
data class MediaTags(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    /** 内嵌歌词（LRC 文本） */
    val lyrics: String? = null,
    /** 内嵌封面（JPEG/PNG 原始字节），不需要时为 null */
    val picture: ByteArray? = null,
)

/**
 * 直接读文件头里的标签，不依赖 MediaStore。
 * 用户的 FLAC 里既可能没有标签，也可能带着 LYRICS 和 PICTURE，MediaStore 并不保证全部提供。
 */
object MediaTagReader {

    private const val MAX_COMMENT_BLOCK = 4 * 1024 * 1024
    private const val MAX_PICTURE_BLOCK = 16 * 1024 * 1024
    private const val MAX_TAG_SIZE = 32 * 1024 * 1024

    fun read(context: Context, uri: Uri, withArtwork: Boolean = false): MediaTags? =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { read(it, withArtwork) }
        }.getOrNull()

    fun read(input: InputStream, withArtwork: Boolean = false): MediaTags? {
        val head = ByteArray(12)
        val read = readFully(input, head, head.size)
        if (read < 4) return null
        val stream = SequenceInputStream(ByteArrayInputStream(head, 0, read), input)
        return when {
            head.startsWithAscii("fLaC") -> readFlac(stream, withArtwork)
            head.startsWithAscii("ID3") -> readId3(stream, withArtwork)
            else -> null
        }
    }

    // ---- FLAC ----

    private fun readFlac(input: InputStream, withArtwork: Boolean): MediaTags? {
        if (readExactly(input, 4) == null) return null // fLaC
        var comments: Map<String, String> = emptyMap()
        var picture: ByteArray? = null

        while (true) {
            val header = readExactly(input, 4) ?: break
            val type = header[0].toInt() and 0x7f
            val last = header[0].toInt() and 0x80 != 0
            val length = ((header[1].toInt() and 0xff) shl 16) or
                ((header[2].toInt() and 0xff) shl 8) or
                (header[3].toInt() and 0xff)

            when {
                type == 4 -> {
                    val block = readBlock(input, length, MAX_COMMENT_BLOCK)
                    if (block != null) comments = parseVorbisComments(block)
                }
                type == 6 && withArtwork && picture == null -> {
                    val block = readBlock(input, length, MAX_PICTURE_BLOCK)
                    if (block != null) picture = parseFlacPicture(block)
                }
                else -> skipFully(input, length)
            }
            if (last) break
        }

        if (comments.isEmpty() && picture == null) return null
        return MediaTags(
            title = comments["TITLE"],
            artist = comments["ARTIST"] ?: comments["ALBUMARTIST"],
            album = comments["ALBUM"],
            lyrics = comments.lyrics(),
            picture = picture,
        )
    }

    private fun parseVorbisComments(block: ByteArray): Map<String, String> {
        val result = HashMap<String, String>()
        var offset = 0
        if (offset + 4 > block.size) return result
        val vendorLength = readIntLe(block, offset)
        offset += 4
        if (vendorLength < 0 || offset + vendorLength > block.size) return result
        offset += vendorLength
        if (offset + 4 > block.size) return result
        val count = readIntLe(block, offset)
        offset += 4
        var remaining = count.coerceAtMost(MAX_COMMENTS)
        while (remaining > 0 && offset + 4 <= block.size) {
            val length = readIntLe(block, offset)
            offset += 4
            if (length < 0 || offset + length > block.size) break
            val entry = String(block, offset, length, Charsets.UTF_8)
            offset += length
            val split = entry.indexOf('=')
            if (split > 0) {
                val key = entry.substring(0, split).trim().uppercase(Locale.ROOT)
                val value = entry.substring(split + 1).trimEnd('\u0000', '\r', '\n', ' ')
                if (value.isNotEmpty()) result[key] = value
            }
            remaining--
        }
        return result
    }

    private fun Map<String, String>.lyrics(): String? =
        this["LYRICS"] ?: this["UNSYNCEDLYRICS"] ?: this["UNSYNCED_LYRICS"] ?: this["SYNCEDLYRICS"]

    private fun parseFlacPicture(block: ByteArray): ByteArray? {
        var offset = 0
        if (offset + 4 > block.size) return null
        offset += 4 // picture type
        if (offset + 4 > block.size) return null
        val mimeLength = readIntBe(block, offset)
        offset += 4
        if (mimeLength < 0 || offset + mimeLength > block.size) return null
        offset += mimeLength
        if (offset + 4 > block.size) return null
        val descriptionLength = readIntBe(block, offset)
        offset += 4
        if (descriptionLength < 0 || offset + descriptionLength > block.size) return null
        offset += descriptionLength
        offset += 16 // width, height, depth, colors
        if (offset + 4 > block.size) return null
        val dataLength = readIntBe(block, offset)
        offset += 4
        if (dataLength <= 0 || offset + dataLength > block.size) return null
        return block.copyOfRange(offset, offset + dataLength)
    }

    // ---- MP3 / ID3v2 ----

    private fun readId3(input: InputStream, withArtwork: Boolean): MediaTags? {
        val header = readExactly(input, 10) ?: return null
        if (!header.startsWithAscii("ID3")) return null
        val major = header[3].toInt() and 0xff
        if (major !in 3..4) return null
        val flags = header[5].toInt() and 0xff
        val size = syncSafe(header, 6)
        if (size <= 0 || size > MAX_TAG_SIZE) return null
        var body = readExactly(input, size) ?: return null
        if (flags and 0x80 != 0) body = removeUnsynchronisation(body)

        var offset = 0
        if (flags and 0x40 != 0) {
            offset = if (major == 3) 4 + readIntBe(body, 0) else syncSafe(body, 0)
        }

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var lyrics: String? = null
        var picture: ByteArray? = null

        while (offset + 10 <= body.size) {
            if (body[offset] == 0.toByte()) break
            val id = String(body, offset, 4, Charsets.ISO_8859_1)
            if (!id.all { it.isLetterOrDigit() }) break
            val frameSize = if (major == 4) syncSafe(body, offset + 4) else readIntBe(body, offset + 4)
            val frameFlags = ((body[offset + 8].toInt() and 0xff) shl 8) or (body[offset + 9].toInt() and 0xff)
            offset += 10
            if (frameSize <= 0 || offset + frameSize > body.size) break
            val frame = body.copyOfRange(offset, offset + frameSize)
            offset += frameSize
            // 压缩、加密或属于其他帧的帧不处理
            val compression = frameFlags and 0x00C0 != 0 || frameFlags and 0x0008 != 0
            if (compression || frame.isEmpty()) continue

            when (id) {
                "TIT2" -> title = decodeId3Text(frame).ifBlank { null }
                "TPE1" -> artist = decodeId3Text(frame).ifBlank { null }
                "TALB" -> album = decodeId3Text(frame).ifBlank { null }
                "USLT" -> lyrics = decodeUslt(frame)?.ifBlank { null }
                "APIC" -> if (withArtwork && picture == null) picture = decodeApic(frame)
            }
        }

        if (title == null && artist == null && album == null && lyrics == null && picture == null) return null
        return MediaTags(title, artist, album, lyrics, picture)
    }

    private fun decodeId3Text(frame: ByteArray): String {
        if (frame.isEmpty()) return ""
        val encoding = frame[0].toInt() and 0xff
        return decodeText(frame, 1, frame.size, encoding).trim('\u0000', ' ', '\uFEFF')
    }

    private fun decodeUslt(frame: ByteArray): String? {
        if (frame.size < 5) return null
        val encoding = frame[0].toInt() and 0xff
        var start = 4 // 编码 1 字节 + 语言 3 字节
        start = skipTerminated(frame, start, encoding) ?: return null
        if (start >= frame.size) return null
        return decodeText(frame, start, frame.size, encoding).trim('\u0000', ' ', '\uFEFF')
    }

    private fun decodeApic(frame: ByteArray): ByteArray? {
        if (frame.size < 4) return null
        val encoding = frame[0].toInt() and 0xff
        var offset = 1
        val mimeEnd = indexOfZero(frame, offset) ?: return null
        offset = mimeEnd + 1
        if (offset >= frame.size) return null
        offset += 1 // picture type
        offset = skipTerminated(frame, offset, encoding) ?: return null
        if (offset >= frame.size) return null
        return frame.copyOfRange(offset, frame.size)
    }

    private fun decodeText(data: ByteArray, start: Int, end: Int, encoding: Int): String {
        if (start >= end) return ""
        val bytes = data.copyOfRange(start, end)
        return when (encoding) {
            0 -> String(bytes, Charsets.ISO_8859_1)
            1 -> when {
                bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                    String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
                bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                    String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
                else -> String(bytes, Charsets.UTF_16)
            }
            2 -> String(bytes, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }
    }

    private fun skipTerminated(data: ByteArray, start: Int, encoding: Int): Int? {
        if (encoding == 1 || encoding == 2) {
            var i = start
            while (i + 1 < data.size) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) return i + 2
                i += 2
            }
            return null
        }
        val end = indexOfZero(data, start) ?: return null
        return end + 1
    }

    private fun indexOfZero(data: ByteArray, start: Int): Int? {
        for (i in start until data.size) if (data[i] == 0.toByte()) return i
        return null
    }

    private fun removeUnsynchronisation(data: ByteArray): ByteArray {
        val out = ByteArray(data.size)
        var size = 0
        var i = 0
        while (i < data.size) {
            out[size++] = data[i]
            if (data[i] == 0xFF.toByte() && i + 1 < data.size && data[i + 1] == 0x00.toByte()) i++
            i++
        }
        return out.copyOf(size)
    }

    // ---- 工具 ----

    private fun readBlock(input: InputStream, length: Int, max: Int): ByteArray? {
        if (length < 0 || length > max) {
            skipFully(input, length)
            return null
        }
        return readExactly(input, length)
    }

    private fun readExactly(input: InputStream, length: Int): ByteArray? {
        if (length < 0) return null
        val data = ByteArray(length)
        return if (readFully(input, data, length) == length) data else null
    }

    private fun readFully(input: InputStream, data: ByteArray, length: Int): Int {
        var read = 0
        while (read < length) {
            val n = input.read(data, read, length - read)
            if (n < 0) break
            read += n
        }
        return read
    }

    private fun skipFully(input: InputStream, length: Int) {
        var remaining = length.toLong()
        val buffer = ByteArray(8 * 1024)
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (n < 0) return
                remaining -= n
            }
        }
    }

    private fun readIntLe(data: ByteArray, offset: Int): Int =
        if (offset + 4 > data.size) -1 else
            (data[offset].toInt() and 0xff) or
                ((data[offset + 1].toInt() and 0xff) shl 8) or
                ((data[offset + 2].toInt() and 0xff) shl 16) or
                ((data[offset + 3].toInt() and 0xff) shl 24)

    private fun readIntBe(data: ByteArray, offset: Int): Int =
        if (offset + 4 > data.size) -1 else
            ((data[offset].toInt() and 0xff) shl 24) or
                ((data[offset + 1].toInt() and 0xff) shl 16) or
                ((data[offset + 2].toInt() and 0xff) shl 8) or
                (data[offset + 3].toInt() and 0xff)

    /** ID3v2 的大小：4 个字节，每个字节只用低 7 位 */
    private fun syncSafe(data: ByteArray, offset: Int): Int =
        if (offset + 4 > data.size) -1 else
            ((data[offset].toInt() and 0x7f) shl 21) or
                ((data[offset + 1].toInt() and 0x7f) shl 14) or
                ((data[offset + 2].toInt() and 0x7f) shl 7) or
                (data[offset + 3].toInt() and 0x7f)

    private fun ByteArray.startsWithAscii(text: String): Boolean =
        size >= text.length && text.indices.all { this[it] == text[it].code.toByte() }

    private const val MAX_COMMENTS = 512
}
