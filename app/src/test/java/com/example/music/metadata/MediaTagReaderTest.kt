package com.example.music.metadata

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class MediaTagReaderTest {

    @Test
    fun readsFlacVorbisCommentsAndPicture() {
        val lyrics = "[00:01.00]第一句\n[00:02.00]第二句"
        val cover = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
        val bytes = flac(
            4 to vorbis(
                listOf(
                    "TITLE=到此为止",
                    "ARTIST=徐佳莹",
                    "ALBUM=极限",
                    "LYRICS=$lyrics",
                ),
            ),
            6 to picture(cover),
        )

        val tags = MediaTagReader.read(ByteArrayInputStream(bytes), withArtwork = true)
        assertNotNull(tags)
        assertEquals("到此为止", tags!!.title)
        assertEquals("徐佳莹", tags.artist)
        assertEquals("极限", tags.album)
        assertEquals(lyrics, tags.lyrics)
        assertArrayEquals(cover, tags.picture)
    }

    @Test
    fun ignoresFilesWithoutSupportedTags() {
        val wav = "RIFF....WAVEfmt ".toByteArray()
        assertNull(MediaTagReader.read(ByteArrayInputStream(wav)))
    }

    private fun flac(vararg blocks: Pair<Int, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray())
        blocks.forEachIndexed { index, (type, data) ->
            val last = index == blocks.lastIndex
            out.write((if (last) type or 0x80 else type) and 0xff)
            out.write((data.size shr 16) and 0xff)
            out.write((data.size shr 8) and 0xff)
            out.write(data.size and 0xff)
            out.write(data)
        }
        return out.toByteArray()
    }

    private fun vorbis(entries: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        val vendor = "test encoder".toByteArray()
        writeIntLe(out, vendor.size)
        out.write(vendor)
        writeIntLe(out, entries.size)
        entries.forEach { entry ->
            val data = entry.toByteArray()
            writeIntLe(out, data.size)
            out.write(data)
        }
        return out.toByteArray()
    }

    private fun picture(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        writeIntBe(out, 3) // front cover
        val mime = "image/jpeg".toByteArray()
        writeIntBe(out, mime.size)
        out.write(mime)
        writeIntBe(out, 0) // description
        writeIntBe(out, 100) // width
        writeIntBe(out, 100) // height
        writeIntBe(out, 24) // depth
        writeIntBe(out, 0) // colors
        writeIntBe(out, data.size)
        out.write(data)
        return out.toByteArray()
    }

    private fun writeIntLe(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xff)
        out.write((value shr 8) and 0xff)
        out.write((value shr 16) and 0xff)
        out.write((value shr 24) and 0xff)
    }

    private fun writeIntBe(out: ByteArrayOutputStream, value: Int) {
        out.write((value shr 24) and 0xff)
        out.write((value shr 16) and 0xff)
        out.write((value shr 8) and 0xff)
        out.write(value and 0xff)
    }
}
