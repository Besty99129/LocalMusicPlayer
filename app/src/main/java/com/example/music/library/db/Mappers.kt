package com.example.music.library.db

import com.example.music.core.model.Artist
import com.example.music.core.model.Artwork
import com.example.music.core.model.Folder
import com.example.music.core.model.Playlist
import com.example.music.core.model.Song

fun SongEntity.toModel() = Song(
    id = id,
    uri = uri,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    folderPath = folderPath,
    folderName = folderName,
    fileName = fileName,
    mimeType = mimeType,
    size = size,
    dateAdded = dateAdded,
    titleSortKey = titleSortKey,
    artistSortKey = artistSortKey,
    folderSortKey = folderSortKey,
)

fun Song.toEntity() = SongEntity(
    id = id,
    uri = uri,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    folderPath = folderPath,
    folderName = folderName,
    fileName = fileName,
    mimeType = mimeType,
    size = size,
    dateAdded = dateAdded,
    titleSortKey = titleSortKey,
    artistSortKey = artistSortKey,
    folderSortKey = folderSortKey,
)

fun ArtistRow.toModel() = Artist(
    name = name,
    songCount = songCount,
    sortKey = sortKey,
    artwork = Artwork(songId = coverSongId, albumId = -1L, songUri = coverSongUri),
)

fun FolderRow.toModel() = Folder(
    path = path,
    name = name,
    songCount = songCount,
    sortKey = sortKey,
)

fun PlaylistRow.toModel() = Playlist(
    id = id,
    name = name,
    songCount = songCount,
    artwork = if (coverSongId != null && coverAlbumId != null) {
        Artwork(coverSongId, coverAlbumId, coverSongUri)
    } else if (coverSongId != null) {
        Artwork(coverSongId, -1L, coverSongUri)
    } else {
        null
    },
    createdAt = createdAt,
)
