package com.example.music.ui.common.actions

/** 歌曲列表所在的场景，决定长按菜单里"删除"的含义。 */
sealed interface SongActionContext {
    /** 歌曲、艺人、文件夹、最近添加：删除 = 从手机删除文件 */
    data object Library : SongActionContext

    /** 歌单详情：删除 = 从歌单移除，文件保留 */
    data class Playlist(val playlistId: Long) : SongActionContext
}
