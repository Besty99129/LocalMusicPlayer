# 本地音乐（LocalMusicPlayer）

Android 本地音乐播放器。视觉上保留毛玻璃、大标题的简洁风格，但**动效和交互已统一为 Android / Material 3**：水波纹、Material 进度条、系统返回手势；不再使用 iOS 的按压缩放、下拉手柄、整页视差和"呼吸封面"。

已实现：
- 只扫描用户手动添加的音乐文件夹（首次启动引导选择，支持 SAF 目录含子文件夹；不再默认读取系统媒体库的 Download / Music；可忽略 15/30/60/90 秒以下的短音频）
- 资料库首页：歌单 / 歌曲 / 艺人 / 文件夹 四个分类 + 横向滑动的"最近添加"
- 自建歌单：新建、重命名、删除；批量挑选歌曲加入；拖动调整顺序
- 长按歌曲：下一首播放、添加到歌单、歌曲信息、多选、删除（歌单里是"从歌单移除"，其他地方是"从手机删除"）
- 多选：批量下一首播放、加入歌单、删除
- 搜索（底部"搜索"标签）：搜本地的歌曲、艺人、歌单、文件夹，支持中文、全拼、拼音首字母（如 zjl），保留最近 10 条搜索记录
- 播放：后台播放、通知栏 / 锁屏控制、耳机线控、拔耳机自动暂停、记住上次播放进度
- 播放模式：播放页左下角切换 顺序播放 / 随机播放 / 单曲循环，选择会被记住；顺序和随机都会在列表末尾回到第一首继续放，只有单曲循环反复放同一首
- 播放列表：播放页右下角打开当前播放队列，高亮正在播放的那首，点任意一首直接切歌
- 歌词：在播放页向左滑动封面进入歌词页，逐行同步、自动居中、点击歌词跳转；手动翻歌词后停 4 秒自动回位；没有歌词时显示占位说明
- 音乐标签：直接读取 FLAC 的 Vorbis Comment 和内嵌封面；未写标签的 FLAC 会从文件名拆出艺人和歌名
- 外观设置：8 种主题色，深色模式（跟随系统 / 浅色 / 深色）
- 检查更新：打开 App 时自动检查 GitHub 上的新版本，一键下载安装

完整设计见 [docs/design.md](docs/design.md)。网易云音乐接入的调查结论见 [docs/netease-integration.md](docs/netease-integration.md)。

## 下载安装

到本仓库的 **Releases** 页面下载最新的 `LocalMusicPlayer-vX.Y.Z.apk`，在手机上点开安装即可（需要允许"安装未知应用"）。

装好之后，以后有新版本时 App 会自动提示，也可以在 **资料库 → 设置 → 检查更新** 手动检查。

## 歌词

歌词按下面的顺序查找：

1. 歌曲所在文件夹里的**同名 `.lrc` 文件**，例如 `徐佳莹 - 到此为止.lrc`。支持 UTF-8、UTF-16、GBK 编码。
2. 音频文件**内嵌的歌词**：FLAC 的 `LYRICS` / `UNSYNCEDLYRICS`，MP3 的 `USLT`。

歌词页支持：

- `[mm:ss]`、`[mm:ss.xx]`、`[mm:ss:xx]`、`[h:mm:ss.xx]`
- 一行多个时间标签，例如 `[00:03.00][00:05.00]重复的一句`
- `[offset:+/-毫秒]`
- 没有时间轴的纯文本歌词
- 当前行白色加粗并自动滚动到中间；点击任意一句可以跳到对应位置
- 歌词默认整体提前 0.5 秒；歌词页底部进度卡里有「减慢 0.5s」和「快进 0.5s」，每点一次在新基准上偏移 0.5 秒（绝对范围 ±5 秒）
  - 「快进」让歌词提前出现（下一句更早高亮），「减慢」让歌词延后出现
  - 卡片中间默认显示「默认已提前 0.5s」；改动后显示「已提前 1.0s / 歌词同步 / 已延后 0.5s」等，点中间归零会回到默认提前 0.5 秒
  - 偏移量保存在 DataStore，切歌、退出重进 App 后都保持
- 手动往上翻歌词时会暂停跟随，松手后停留 4 秒再平滑滑回当前行，期间右下角有「回到当前」可以立即回去
- 离当前行越远的歌词越淡，滚动用缓动曲线，不会有硬跳的感觉
- 没有歌词时显示"暂无歌词"，并把 LRC 放到歌曲文件夹后可以点"重新加载"

在播放页**从右向左滑动封面**进入歌词页；歌词页**从左向右滑动**或按返回键回到封面；在封面页按返回键关闭播放页。

## 音乐格式与标签

- **FLAC**：读取文件头里的 Vorbis Comment（TITLE / ARTIST / ALBUM / LYRICS 等）和 PICTURE 内嵌封面；MediaStore 取不到缩略图时直接读 FLAC 文件兜底。实测 24bit / 192kHz FLAC 可以正常播放。
- **MP3**：读取 ID3v2.3 / 2.4 的 TIT2、TPE1、TALB、USLT、APIC。
- **文件名兜底**：没有标签的文件会按常见命名拆开，例如：
  - `徐佳莹 - 到此为止.flac` → 艺人「徐佳莹」、歌名「到此为止」
  - `传奇-李健.flac` → 歌名「传奇」、艺人「李健」
  - `我怀念的 - 孙燕姿 (臻品母带)(2).flac` → 去掉音质后缀后正确拆分
- **没有封面时**：按歌曲生成渐变色 + 歌名首字作为占位图，不再显示灰色的音符方块。
- 播放引擎是 Media3 / ExoPlayer；支持的格式取决于系统解码器，常见 MP3、AAC/M4A、FLAC、WAV、OGG、Opus 都可以。

## 快速修复（预览通道）

改小 bug 不想走完整发布流程时，直接用预览通道：

```powershell
git add -A; git commit -m "fix: ..."; git push
```

推完 `Preview` 工作流（`.github/workflows/preview.yml`）会自动编译签名 APK 并发布成 prerelease，
5 分钟后手机上「设置 → 检查更新」就能装，**不用改版本号、不用打标签**。
预览包的 `versionCode` 和正式版相同，所以能覆盖安装，也能随时装回正式版。

App 端要提示预览版，把仓库根目录 `update.json` 里的 `"channel"` 改成 `"preview"` 即可——
这个文件也是远程配置文件，负责下载镜像表、检查间隔、阈值和规则包，改它不用发版。

连 USB 调试时还有更快的路：`scripts\run.ps1` 编译完直接 adb 覆盖安装并启动。

国内网络相关的细节见 [docs/update-and-hotfix.md](docs/update-and-hotfix.md)。

## 发布新版本

```powershell
# 改完代码并提交后，执行（版本号按需填写）：
powershell -ExecutionPolicy Bypass -File scripts\release.ps1 0.4.0 "这次更新的说明"
```

脚本会自动：修改版本号 → 提交 → 打标签 `v0.4.0` → 推送到 GitHub。
GitHub Actions（`.github/workflows/release.yml`）随后自动编译、签名、跑测试，并把 APK 发布到 Releases，大约 5～10 分钟。

### 首次设置（只需做一次）

在 GitHub 仓库 **Settings → Secrets and variables → Actions → New repository secret** 添加两项：

| Name | 内容 |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | `..\.signing\` 里签名文件的 base64 内容（首次设置时的 `github-secret-SIGNING_KEYSTORE_BASE64.txt`） |
| `SIGNING_PASSWORD` | 签名密码（首次设置时的 `github-secret-SIGNING_PASSWORD.txt`） |

签名文件在 `..\.signing\`（不在仓库里），**务必备份**：丢了以后就无法发布能直接覆盖升级的新版本。
这两个明文 Secret 文件在填好 GitHub 后已经删除；需要时可以从 `.signing` 里的 `.jks` 和 `keystore.properties` 重新生成。

## 版本管理与回滚

这个项目用 Git 分支 + 标签管理版本，任何一次提交都可以回退。

- 改动前的基线：`main` 分支的 `7de8150`，对应标签 **`v0.3.0`**
- 本次开发分支：**`feature/android-ui-lyrics-v0.4.0`**（已推送到 GitHub）
- 本次发布标签：**`v0.4.0`**

```powershell
# 查看所有分支、标签和历史
git log --oneline --graph --all --decorate

# 只看某个版本的代码（不会改动当前分支）
git checkout v0.3.0

# 回到改动前的状态（会丢弃当前未提交修改，谨慎）
git reset --hard v0.3.0

# 撤销某一次提交，但保留完整历史（推荐用于已经推送过的提交）
git revert <commit>

# 回到本次开发分支
git checkout feature/android-ui-lyrics-v0.4.0
```

**手机上的回滚：** Android 不允许 `versionCode` 降级，装回旧 APK 前通常要先卸载当前版本（会清空歌单），或者用 `adb install -r -d 旧版本.apk` 强制降级（部分系统仍会拒绝）。旧版本 APK 一直保留在 GitHub Releases 的 `v0.3.0` 页面。

## 不会上传到 GitHub 的文件

`.gitignore` 已排除：`secrets.properties`（网易云凭证）、`keystore.properties` 和 `*.jks`（签名）、`local.properties`（本机 SDK 路径）、`build/` 等编译产物。

## 目录结构

```
LocalMusicPlayer/
├── app/                         唯一的 App 模块
│   ├── build.gradle.kts         依赖与编译配置
│   └── src/main/
│       ├── AndroidManifest.xml  权限、后台播放服务声明
│       ├── res/                 文案（values/strings.xml）、图标、字体
│       └── java/com/example/music/
│           ├── app/             入口：Application、MainActivity、依赖注入
│           ├── core/            数据模型、设置、文件名解析、工具函数
│           ├── scanner/         扫描系统媒体库
│           ├── metadata/        直接读取 FLAC / MP3 标签和内嵌封面
│           ├── lyrics/          LRC 解析、歌词来源（内嵌 / 同名 .lrc）
│           ├── library/         媒体库（Room 缓存、封面加载）
│           ├── playback/        播放（后台服务、播放控制器、状态保存）
│           ├── update/          检查更新（GitHub Releases、下载、安装）
│           └── ui/              所有界面（播放页、歌词页、Material 组件）
├── .github/workflows/release.yml  自动打包发布
├── gradle.properties            版本号、检查更新用的仓库地址
├── gradle/libs.versions.toml    所有依赖库的版本，统一在这里改
├── scripts/
│   ├── setup-toolchain.ps1      下载免安装的编译环境
│   ├── build.ps1                编译
│   └── release.ps1              发布新版本
└── docs/
    ├── design.md                设计文档
    └── licenses/                第三方字体许可（Inter, OFL）
```

各层的职责和依赖方向：`ui → library / playback / lyrics → scanner / metadata → 系统媒体库 / 音频文件`。界面只通过
`LibraryRepository`（读数据）和 `PlayerController`（控制播放）两个入口访问下层。

## 编译

编译环境（JDK 17、Android SDK、Gradle）放在上一级目录的 `.toolchain/` 里，不影响系统其他软件。

```powershell
# 第一次使用：下载编译环境（约 1～2 GB）
powershell -ExecutionPolicy Bypass -File scripts\setup-toolchain.ps1

# 编译 debug 包
powershell -ExecutionPolicy Bypass -File scripts\build.ps1
# 产物：app\build\outputs\apk\debug\app-debug.apk

# 编译 release 包（已开启代码压缩，体积更小、运行更快）
powershell -ExecutionPolicy Bypass -File scripts\build.ps1 assembleRelease
# 产物：app\build\outputs\apk\release\app-release.apk
```

也可以直接用 Android Studio 打开 `LocalMusicPlayer` 文件夹。

## 安装到手机

1. 把 APK 发到手机上点击安装（需要允许"安装未知来源应用"）；或者
2. 手机打开 USB 调试并连上电脑，执行：
   ```powershell
   ..\.toolchain\android-sdk\platform-tools\adb.exe install -r app\build\outputs\apk\debug\app-debug.apk
   ```

首次打开会请求"音乐和音频"权限。部分手机（小米、华为、OPPO 等）建议在 App 的设置页里关闭电池优化，避免后台播放被系统中断。

## 系统要求

- Android 8.0（API 26）及以上
- 毛玻璃实时模糊、播放页的模糊背景需要 Android 12 及以上；更低版本自动改为半透明效果

## 常见修改入口

| 想改的内容 | 位置 |
|---|---|
| 界面文案 | `app/src/main/res/values/strings.xml` |
| 主题色、颜色 | `ui/theme/Color.kt`、`ui/theme/AccentPalette.kt`（可选主题色） |
| 字号 | `ui/theme/Type.kt` |
| 毛玻璃效果强度 | `ui/theme/Glass.kt` |
| 资料库首页加分类（如"专辑"） | `ui/library/LibraryCategory.kt` + `ui/navigation/LibraryGraph.kt` |
| 底部加标签 | `ui/navigation/TopLevelDestination.kt` + `ui/navigation/AppNavHost.kt` |
| 长按菜单的选项 | `ui/common/actions/SongActions.kt` |
| 多选底部操作栏 | `ui/common/actions/SelectionActionBar.kt` |
| 歌单页面 | `ui/playlists/` |
| 歌单数据（增删改、排序） | `library/PlaylistRepository.kt`、`library/db/PlaylistDao.kt` |
| 设置项 | `core/prefs/SettingsRepository.kt` + `ui/settings/SettingsScreen.kt` |
| 搜索匹配规则（拼音、排序） | `library/search/LocalSearch.kt`（测试：`app/src/test/.../LocalSearchTest.kt`） |
| 搜索页面 | `ui/search/` |
| 播放页 / 歌词页 | `ui/player/NowPlayingScreen.kt` |
| 歌词解析 / 偏移换算 | `lyrics/Lyrics.kt`（测试：`LrcParserTest.kt`、`LyricOffsetTest.kt`） |
| FLAC / MP3 标签 | `metadata/MediaTagReader.kt`（测试：`app/src/test/.../MediaTagReaderTest.kt`） |
| 文件名拆歌手 / 歌名 | `core/util/FileNameMetadata.kt`（测试：`app/src/test/.../FileNameMetadataTest.kt`） |
| 扫描过滤规则 | `scanner/CustomFolderScanner.kt`（SAF 直接扫描已添加的文件夹） |
| 播放行为（出错跳过、后台策略） | `playback/PlaybackService.kt` |

## 运行单元测试

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1 testDebugUnitTest
```

目前共 32 个单元测试：搜索 7 个、歌词解析 5 个、歌词偏移 6 个、文件名解析 5 个、版本号比较 4 个、FLAC / ID3 标签读取 2 个、封面色相 3 个。
