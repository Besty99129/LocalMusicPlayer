package com.example.music.update

/**
 * 下载镜像。
 *
 * GitHub 的发布包最终会 302 到 `objects.githubusercontent.com` / `release-assets.githubusercontent.com`，
 * 国内移动网络访问这两个域名时常见 RST / 超时，表现就是"检查更新正常，一下载就失败"。
 *
 * 这里把下载地址做成"模板列表"：模板里的 {{url}} 会被替换成真实的 GitHub 地址，
 * 依次尝试，第一个成功的就记住下次优先用。列表可以通过远程配置 update.json 整体替换，
 * 换镜像域名不用发新版。
 */
object NetMirrors {

    const val PLACEHOLDER = "{{url}}"

    /**
     * 内置兜底顺序，实测可用的排前面（2026-12 实测 gh-proxy / ghproxy 支持 Range 续传）。
     * 公共镜像随时可能失效，所以远程配置能整体覆盖这个列表。
     */
    val DEFAULT: List<String> = listOf(
        "https://gh-proxy.com/$PLACEHOLDER",
        "https://ghproxy.net/$PLACEHOLDER",
        PLACEHOLDER,
        "https://ghfast.top/$PLACEHOLDER",
        "https://github.moeyy.xyz/$PLACEHOLDER",
    )

    /** 检查更新（GitHub API）用的地址模板，{{repo}} 替换成 owner/repo */
    val API_TEMPLATES: List<String> = listOf(
        "https://api.github.com/repos/{{repo}}/releases/latest",
        "https://gh-proxy.com/https://api.github.com/repos/{{repo}}/releases/latest",
    )

    /** 列全部发布（预览通道用，可以取到 prerelease） */
    val API_LIST_TEMPLATES: List<String> = listOf(
        "https://api.github.com/repos/{{repo}}/releases?per_page=15",
        "https://gh-proxy.com/https://api.github.com/repos/{{repo}}/releases?per_page=15",
    )

    fun expand(template: String, rawUrl: String): String =
        if (template.contains(PLACEHOLDER)) template.replace(PLACEHOLDER, rawUrl) else template

    fun expandRepo(template: String, repo: String): String = template.replace("{{repo}}", repo)

    /** 一个候选下载地址：模板（下次可以复用）+ 展开后的真实地址 */
    data class Candidate(val template: String, val url: String)

    /**
     * 生成候选下载地址。[preferred] 是上次成功的模板，会挪到最前面。
     */
    fun candidates(
        rawUrl: String,
        mirrors: List<String> = emptyList(),
        preferred: String? = null,
    ): List<Candidate> {
        val base = (if (mirrors.isEmpty()) DEFAULT else mirrors).toMutableList()
        if (!preferred.isNullOrBlank()) {
            val index = base.indexOf(preferred)
            if (index > 0) {
                base.removeAt(index)
                base.add(0, preferred)
            } else if (index < 0 && preferred.contains(PLACEHOLDER)) {
                base.add(0, preferred)
            }
        }
        return base.map { Candidate(it, expand(it, rawUrl)) }.distinctBy { it.url }
    }
}
