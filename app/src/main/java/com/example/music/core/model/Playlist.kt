package com.example.music.core.model

/** 用户自建的歌单 */
data class Playlist(
    val id: Long,
    val name: String,
    /** 只统计手机上仍然存在的歌曲 */
    val songCount: Int,
    /** 用第一首歌的封面作为歌单封面；空歌单为 null */
    val artwork: Artwork?,
    val createdAt: Long,
)
