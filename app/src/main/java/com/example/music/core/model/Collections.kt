package com.example.music.core.model

data class Artist(
    val name: String,
    val songCount: Int,
    val sortKey: String,
    /** 用该艺人的第一首歌的封面作为头像 */
    val artwork: Artwork?,
)

data class Folder(
    val path: String,
    val name: String,
    val songCount: Int,
    val sortKey: String,
)
