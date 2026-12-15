# 升级与体验优化（第一批）

- 日期：2026-12-15
- 分支：`feature/ui-foundation`
- 承接 `docs/ui-foundation.md` 中列出的后续项

## 1. 预览通道修复

原来的预览通道实际拿不到预览包：

1. 预览通道也先请求 `/releases/latest`，而 GitHub 的这个接口只返回正式版；只要发过正式版，就永远看不到预览包。
2. 预览工作流发布的标签是 `preview-123`，版本名在发布名称里（`v0.4.6-preview.123`）；代码直接拿标签当版本号（解析成 0），列表里挑最新时预览版会输给正式版。
3. `markInstalled()` 从未被调用，关闭弹窗和"已安装"混用同一个键。

修复（`GitHubReleaseSource`、`ReleaseInfo`、`AppUpdater`、`.github/workflows/preview.yml`）：

- 预览通道直接列发布列表，按创建时间取最新的一条；正式通道仍先走 `latest` 接口，失败再列列表挑版本号最大的稳定版。
- 版本号优先从发布名称解析（`Versions.fromRelease`），名称不是版本号时退回标签；新增的预览工作流标签改为 `v<版本名>`。
- 预览通道判断是否有新版本改为比较当前安装包的 `VERSION_NAME`（`UpdateRules.hasNewer`），去掉从未使用的 `markInstalled` / `installed_tag`；关闭弹窗视为看过当前包，写入 `skipped_version`。
- `UpdateRulesTest`：8 个测试覆盖版本解析、列表挑选、有无新版本和跳过键。

## 2. 依赖升级

在 AGP 8.7.3 / Kotlin 2.1.0 / compileSdk 35 工具链下升到兼容的最新稳定版：

| 依赖 | 原版本 | 新版本 | 说明 |
|---|---|---|---|
| Compose BOM | 2024.12.01（UI 1.7.6） | 2026.03.01（UI 1.10.6，Material3 1.4.0） | 1.12+ 需要 compileSdk 37 / AGP 9.1 |
| Haze | 1.1.1 | 1.6.10 | 1.7+ 需要 Kotlin 2.2，2.x 需要 compileSdk 37 |
| Media3 | 1.5.1 | 1.9.4 | 1.10+ 需要 compileSdk 36 |

适配：

- Haze：`Modifier.haze` → `hazeSource`，`Modifier.hazeChild` → `hazeEffect`。
- Media3：`DataSourceBitmapLoader(context)` → `DataSourceBitmapLoader.Builder(context).build()`。
- Compose 1.10 把 lifecycle 传递升级到 2.9.4，它自带的 `NullSafeMutableLiveData` lint 检测器与 AGP 8.7.3 的 lint 不兼容（发布构建 `lintVitalAnalyzeRelease` 抛 `IncompatibleClassChangeError`），在 `app/build.gradle.kts` 的 `lint` 里关闭这一项，其余检查照常。

## 3. 封面页当前歌词

- 封面页歌名、歌手下方显示当前正在唱的一句（有时间轴的歌词才显示），换句淡入淡出。
- 还没到第一句时留空一行，布局高度不变；文字用播放页配色的次要文字色。
- 对应 `CoverLyricLine`（`NowPlayingScreen.kt`）。

## 4. 迷你播放条与播放页封面的共享元素过渡

- `SharedTransitionLayout` 包住主界面和播放页浮层，迷你播放条封面（44dp）与播放页大封面共用 `sharedElement` key。
- 展开：迷你播放条收起的同一时间，播放页淡入，封面从迷你播放条的位置飞到播放页封面位置；收起时反向飞回。
- 关键点：
  - 打开播放页时迷你播放条要先退出。如果迷你播放条的 `AnimatedVisibility` 一直静止可见，会被共享元素状态机当成"目标"（它的 target 恒为 true），起始边界取成播放页自己的边界，飞行不会发生。
  - 播放页淡入淡出、迷你播放条进出、封面飞行统一用 `NowPlayingTransitionMs = 340`，时长一致共享元素才能完整飞完。
  - 播放页不再整页上移（进入 / 退出只淡入淡出），避免目标位置在飞行途中移动。
- 预览和截图测试不传共享修饰，静态画面不变。

## 验证

- `scripts\build.ps1 testDebugUnitTest`：31 个单元测试全部通过（原 23 + 配色 3 + 更新规则 8；截图测试默认不跑）。
- `scripts\build.ps1 verifyRoborazziDebug`：43 个测试全部通过（含 9 个截图测试），截图与基准一致。
- `scripts\build.ps1 assembleRelease -Papp.versionName=0.4.6-ui.2`：构建成功（含 lintVital），签名与 v0.4.6 一致。
- 模拟器（1080×1920 / 480dpi）：安装后展开播放页、切到歌词页、返回、收起均正常，无崩溃；歌名下方显示当前歌词；用临时放慢到 4 秒的包抓帧确认了封面飞行过程（起点约 44dp、中间帧在移动、终点为播放页封面）。

## 产物

- 安装包：`D:\IGG AI - Create\ui-review\LocalMusicPlayer-0.4.6-ui.2.apk`（versionCode 8，versionName `0.4.6-ui.2`）
