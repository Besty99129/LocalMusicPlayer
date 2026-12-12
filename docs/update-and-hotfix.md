# 热修复与国内网络：本次改动说明

两个问题的本质：

1. **改一个小 bug 就要走完整发布流程**（改版本号 → 打标签 → CI 5~10 分钟 → Releases → 手机上检查更新）。
   Android 原生 App 的"热更新"（Tinker 类方案）在这个项目里收益低、风险高：
   项目开了 R8 混淆 + Compose，dex 补丁对基线包、混淆映射、AOT 极度敏感，出问题就是全量崩溃。
   **真正划算的做法是把"发版"这一步的成本压低到接近热更新**，同时把一批"改常量"的修复挪到线上配置。
2. **国内网络下载 APK 失败**。原来的下载逻辑是直接请求 `browser_download_url`，
   GitHub 会 302 到 `objects.githubusercontent.com` / `release-assets.githubusercontent.com`，
   这两个域名在国内移动网络上经常被 RST，于是"检查更新能成功、一下载就失败"。

下面按"改了什么 → 怎么用 → 备选方案"组织。

---

## 一、国内下载：多镜像 + 断点续传 + 校验

### App 侧

| 文件 | 改动 |
|---|---|
| `update/NetMirrors.kt`（新） | 镜像模板表，`{{url}}` 占位替换；上次成功的镜像下次优先 |
| `update/GitHubReleaseSource.kt`（改） | 检查更新也走多源：官方 API → 加速镜像；支持预览通道（列 `releases` 自己挑） |
| `update/AppUpdater.kt`（改） | 下载改成"候选地址依次尝试 + `.part` 续传 + SHA-256 校验"，记住可用镜像 |
| `update/ReleaseInfo.kt`（改） | 新增 `tag` / `apkSha256` / `prerelease` 字段 |
| `update/RemoteConfigStore.kt`（新） | 远程配置：镜像表、检查间隔、阈值、开关、规则包，改 JSON 即生效 |

内置镜像顺序（2026-12 实测，`gh-proxy.com` 和 `ghproxy.net` 都支持 Range 续传）：

```
https://gh-proxy.com/{{url}}
https://ghproxy.net/{{url}}
{{url}}                       ← 直连兜底
https://ghfast.top/{{url}}
https://github.moeyy.xyz/{{url}}
```

公共镜像寿命不固定，所以镜像表放在 `update.json` 里，**换镜像不用发版**：

```json
{ "mirrors": ["https://gh-proxy.com/{{url}}", "{{url}}"] }
```

下载失败的细节处理：

- 连接超时 8s、读超时 30s，一个镜像卡住就跳到下一个，不会整体失败；
- `.part` 文件保留，下次（甚至下次启动）从断点续传，弱网下不用每次从头下；
- 有 `digest` 字段时校验 SHA-256（GitHub 新版 API 会给，实测你的 v0.4.5 有），
  防止代理返回错误页却当成 APK 装上。

### 编译侧（本机不用开 VPN 也能编）

| 文件 | 改动 |
|---|---|
| `settings.gradle.kts` | 阿里云 Maven 镜像（google / public / gradle-plugin）放最前，官方仓库兜底 |
| `gradle/wrapper/gradle-wrapper.properties` | Gradle 发行包换腾讯云镜像，超时 10s → 60s |
| `scripts/setup-toolchain.ps1` | JDK 换华为云 OpenJDK 17.0.2；Android SDK cmdline-tools、Gradle 换腾讯云镜像；每个下载都带官方地址兜底 |

这些 URL 都实测过 HTTP 200：

```
mirrors.cloud.tencent.com/AndroidSDK/commandlinetools-win-11076708_latest.zip
mirrors.cloud.tencent.com/gradle/gradle-8.11.1-bin.zip
mirrors.huaweicloud.com/openjdk/17.0.2/openjdk-17.0.2_windows-x64_bin.zip
maven.aliyun.com/repository/google/...
```

> `sdkmanager` 装 `platforms;android-35`、`build-tools` 时还是走 `dl.google.com`，
> 这个域名国内一般能通，慢的话加 `--channel=0` 也只影响首次。

### 想要"绝对稳"：把 APK 放到自己的对象存储

公共镜像迟早失效。阿里云 OSS / 腾讯 COS 都有免费额度，自己的 bucket 走国内 CDN，比任何 GitHub 代理稳：

1. CI 里多一步：把 APK 传到 OSS（`ossutil cp` 或 `actions/upload-release-asset` + COS SDK）；
2. `update.json` 里 `mirrors` 第一项填自己的地址（模板里也支持 `{{url}}`，但更简单是直接写死一个 `latest.apk` 的稳定链接）；
3. 或者更省事：把 `update.json` 放 OSS，`gradle.properties` 的 `app.updateManifestUrl` 填这个地址，
   App 就完全不走 GitHub 了。

---

## 二、热更新：分三层，按收益排序

### 第 0 层（已实现，覆盖 80% 场景）：预览通道，push 即出包

`.github/workflows/preview.yml`：往 `main` 推代码 → 自动编译签名 APK → 发布成 prerelease。

- 不改版本号、不打标签、不写发布说明，推完 5 分钟手机上"检查更新"就能装；
- `versionName` 变成 `0.4.5-preview.37`，**`versionCode` 保持不变**，
  所以和正式版同 code，可以覆盖安装，也能随时装回正式版；
- 只保留最近 5 个预览版，Releases 列表不会被塞满。

切到预览通道：`update.json` 里

```json
{ "channel": "preview" }
```

预览通道的行为：1 小时检查一次、按 tag 比较（同一版本号会反复出包）、
关掉弹窗即视为"这个包看过了"，新包出现前不再打扰。改回 `"stable"` 就回到正式版逻辑。

> 注意：如果在两个预览版之间发了一次正式版（`versionCode` +1），预览包反而 code 更低，装不上 —— 重新推一次 main 拿新预览包即可。

### 第 1 层（已实现）：远程配置，改常量不发版

`update.json` → `RemoteConf`，App 启动时后台拉一次（30 分钟内不重复拉），失败就用本地缓存/默认值。

```json
{
  "channel": "stable",
  "checkIntervalMinutes": 720,
  "flags":    { "xxx_enabled": true },
  "numbers":  { "min_duration_sec": 30 },
  "strings":  { "some_title": "..." },
  "rules":    { "filename_strip": ["\\(臻品母带\\)", "\\s*\\(\\d+\\)$"] }
}
```

已经在用的例子：`numbers.min_duration_sec` 覆盖"扫描时忽略短音频"的默认值
（`SettingsRepository` 里已接上，用户自己改过设置的话仍以用户设置为准）。

> 规则包 `rules` 只是提供存取（`RemoteConf.regexes("filename_strip")`），
> 要让某处逻辑真正用上，得在对应代码里调一下——这是一次性的接线工作。

### 第 2 层：真正的代码热更新（不建议，除非要修线上崩溃）

如果确实需要"不发版也能修逻辑"，可选项：

| 方案 | 适配这个项目 | 说明 |
|---|---|---|
| Tinker（Bugly） | 中 | 最成熟的 dex 补丁方案；但 Compose + R8 要额外 keep 规则、关掉部分优化，patch 与基线包严格绑定，发布链路要额外维护"基线包存档" |
| Robust（美团） | 中低 | 方法级替换，体积开销大；维护活跃度低 |
| 自建 dex 插桩（PathClassLoader 前置） | 低 | Android 10+ 对 `DexClassLoader` 限制多，且必须自己处理类加载顺序 |
| Play Core 动态交付 | 不适用 | 走 GitHub Releases 分发，没有 Play 商店 |

结论：这个 App 的 bug 多是解析/排序/阈值类逻辑，第 0+1 层已经覆盖；
**只有当"用户装不上新版本"或"崩溃必须当天止血"时才值得上 Tinker**。
真要做，先做两件事：给 release 包留一份混淆映射（`mapping.txt`）归档，以及把 `bugly` 的 App ID 走 CI Secret 注入。

---

## 三、首次接入要做的三件事

1. **把 `update.json` 推到仓库根目录的 `main` 分支**（已经放在仓库根，提交即可）。
   App 会依次尝试 `cdn.jsdelivr.net` → `gh-proxy.com` → `raw.githubusercontent.com`。
2. **确认 `preview.yml` 需要的 Secrets 已存在**（和 `release.yml` 同一套）：
   `SIGNING_KEYSTORE_BASE64`、`SIGNING_PASSWORD`。缺了 CI 会直接报错退出。
3. **（可选）`gradle.properties` 的 `app.updateManifestUrl` 填自己的对象存储地址**，
   配置拉取就完全不走 GitHub。

## 四、验证清单

- 设置页点"检查更新" → 能显示最新版本（`CheckState.Available`）；
- 断开 VPN，点下载 → 进度条走起来（说明镜像生效）；
- 下载中杀进程再点下载 → 从断点继续（`.part` 续传）；
- 推一次 main → Actions 出现 `Preview` 任务 → Releases 多一个 prerelease；
- `update.json` 写 `"channel": "preview"` → App 能提示预览版；
- 改 `update.json` 的 `mirrors` 顺序 → 无需发版，App 下次启动生效。
