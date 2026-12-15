package com.example.music.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {

    private fun release(
        version: String,
        tag: String = "v$version",
        prerelease: Boolean = false,
    ) = ReleaseInfo(
        version = version,
        tag = tag,
        title = version,
        notes = "",
        apkUrl = "https://example.com/app.apk",
        apkSize = 1,
        pageUrl = "https://example.com",
        prerelease = prerelease,
    )

    @Test
    fun previewVersionComesFromReleaseNameWhenTagIsPreviewNumber() {
        // 工作流发布的预览版：标签 preview-123，名称 v0.4.6-preview.123
        assertEquals("0.4.6-preview.123", Versions.fromRelease("v0.4.6-preview.123", "preview-123"))
        assertEquals("0.4.6", Versions.fromRelease("v0.4.6", "v0.4.6"))
    }

    @Test
    fun fallsBackToTagWhenReleaseNameIsNotAVersion() {
        assertEquals("preview-7", Versions.fromRelease("修复一些小问题", "preview-7"))
        assertEquals("0.4.6", Versions.fromRelease("", "v0.4.6"))
    }

    @Test
    fun stableChannelPicksHighestStableVersionAndIgnoresPrerelease() {
        // 列表按创建时间从新到旧
        val list = listOf(
            release("0.4.7-preview.20", tag = "preview-20", prerelease = true),
            release("0.4.6"),
            release("0.4.5"),
        )
        val picked = ReleasePicker.pick(list, includePrerelease = false)
        assertEquals("v0.4.6", picked?.tag)
    }

    @Test
    fun previewChannelPicksNewestReleaseInListOrder() {
        // 同一版本号会反复出预览包，版本号一样，只能按列表顺序取最新
        val list = listOf(
            release("0.4.6-preview.21", tag = "preview-21", prerelease = true),
            release("0.4.6-preview.20", tag = "preview-20", prerelease = true),
            release("0.4.6"),
        )
        assertEquals("preview-21", ReleasePicker.pick(list, includePrerelease = true)?.tag)
    }

    @Test
    fun previewChannelDoesNotPromptWhenSameBuildIsInstalled() {
        val latest = release("0.4.6-preview.21", tag = "preview-21", prerelease = true)
        assertFalse(UpdateRules.hasNewer(latest, installedVersionName = "0.4.6-preview.21", previewChannel = true))
    }

    @Test
    fun previewChannelPromptsForNewPreviewBuildWithSameBaseVersion() {
        val latest = release("0.4.6-preview.22", tag = "preview-22", prerelease = true)
        assertTrue(UpdateRules.hasNewer(latest, installedVersionName = "0.4.6-preview.21", previewChannel = true))
        assertTrue(UpdateRules.hasNewer(latest, installedVersionName = "0.4.6", previewChannel = true))
    }

    @Test
    fun stableChannelTreatsPreviewOfSameVersionAsUpToDate() {
        val latest = release("0.4.6")
        assertFalse(UpdateRules.hasNewer(latest, installedVersionName = "0.4.6-preview.21", previewChannel = false))
        assertFalse(UpdateRules.hasNewer(latest, installedVersionName = "0.4.6", previewChannel = false))
        assertTrue(UpdateRules.hasNewer(release("0.4.7"), installedVersionName = "0.4.6", previewChannel = false))
    }

    @Test
    fun skipKeyUsesTagForPreviewAndVersionForStable() {
        val preview = release("0.4.6-preview.21", tag = "preview-21", prerelease = true)
        assertEquals("preview-21", UpdateRules.skipKey(preview, previewChannel = true))
        assertEquals("0.4.6-preview.21", UpdateRules.skipKey(preview, previewChannel = false))
    }
}
