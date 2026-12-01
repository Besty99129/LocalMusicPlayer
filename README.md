# 本地音乐（LocalMusicPlayer）

Android 本地音乐播放器，界面风格参考 iOS 原生"音乐" App。

第一阶段已实现：
- 扫描手机上的本地音乐（基于系统媒体库，自动跟随新增和删除；可忽略 15/30/60/90 秒以下的短音频）
- 资料库首页：歌单 / 歌曲 / 艺人 / 文件夹 四个分类 + 横向滑动的"最近添加"
- 自建歌单：新建、重命名、删除；批量挑选歌曲加入；拖动调整顺序
- 长按歌曲：下一首播放、添加到歌单、歌曲信息、多选、删除（歌单里是"从歌单移除"，其他地方是"从手机删除"）
- 多选：批量下一首播放、加入歌单、删除
- 搜索（底部"搜索"标签）：搜本地的歌曲、艺人、歌单、文件夹，支持中文、全拼、拼音首字母（如 zjl），保留最近 10 条搜索记录
- 播放：后台播放、通知栏 / 锁屏控制、耳机线控、拔耳机自动暂停、记住上次播放进度
- iOS 风格界面：大标题、毛玻璃顶栏 / 标签栏 / 迷你播放条、全屏播放页
- 外观设置：8 种主题色，深色模式（跟随系统 / 浅色 / 深色）
- 检查更新：打开 App 时自动检查 GitHub 上的新版本，一键下载安装

完整设计见 [docs/design.md](docs/design.md)。网易云音乐接入的调查结论见 [docs/netease-integration.md](docs/netease-integration.md)。

## 下载安装

到本仓库的 **Releases** 页面下载最新的 `LocalMusicPlayer-vX.Y.Z.apk`，在手机上点开安装即可（需要允许"安装未知应用"）。

装好之后，以后有新版本时 App 会自动提示，也可以在 **资料库 → 设置 → 检查更新** 手动检查。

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
| `SIGNING_KEYSTORE_BASE64` | `..\.signing\github-secret-SIGNING_KEYSTORE_BASE64.txt` 的全部内容 |
| `SIGNING_PASSWORD` | `..\.signing\github-secret-SIGNING_PASSWORD.txt` 的内容 |

签名文件在 `..\.signing\`（不在仓库里），**务必备份**：丢了以后就无法发布能直接覆盖升级的新版本。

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
│           ├── core/            数据模型、设置、工具函数
│           ├── scanner/         扫描系统媒体库
│           ├── library/         媒体库（Room 缓存、封面加载）
│           ├── playback/        播放（后台服务、播放控制器、状态保存）
│           ├── update/          检查更新（GitHub Releases、下载、安装）
│           └── ui/              所有界面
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

各层的职责和依赖方向：`ui → library / playback → scanner → 系统媒体库`。界面只通过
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
- 毛玻璃实时模糊、全屏播放页的模糊背景需要 Android 12 及以上；更低版本自动改为半透明效果

## 常见修改入口

| 想改的内容 | 位置 |
|---|---|
| 界面文案 | `app/src/main/res/values/strings.xml` |
| 主题色、颜色 | `ui/theme/Color.kt`、`ui/theme/AccentPalette.kt`（可选主题色） |
| 字号 | `ui/theme/Type.kt` |
| 毛玻璃效果强度 | `ui/theme/Glass.kt` |
| 资料库首页加分类（如"专辑"） | `ui/library/LibraryCategory.kt` + `ui/navigation/LibraryGraph.kt` |
| 底部加标签（如"搜索"） | `ui/navigation/TopLevelDestination.kt` + `ui/navigation/AppNavHost.kt` |
| 长按菜单的选项 | `ui/common/actions/SongActions.kt` |
| 多选底部操作栏 | `ui/common/actions/SelectionActionBar.kt` |
| 歌单页面 | `ui/playlists/` |
| 歌单数据（增删改、排序） | `library/PlaylistRepository.kt`、`library/db/PlaylistDao.kt` |
| 设置项 | `core/prefs/SettingsRepository.kt` + `ui/settings/SettingsScreen.kt` |
| 搜索匹配规则（拼音、排序） | `library/search/LocalSearch.kt`（测试：`app/src/test/.../LocalSearchTest.kt`） |
| 搜索页面 | `ui/search/` |

## 运行单元测试

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1 testDebugUnitTest
```
| 扫描过滤规则 | `scanner/MediaStoreScanner.kt` |
| 播放行为（出错跳过、后台策略） | `playback/PlaybackService.kt` |
