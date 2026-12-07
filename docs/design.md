# 本地音乐播放器 · 设计文档（第一阶段）

- 日期：2026-11-30
- 平台：仅 Android（iOS 暂不做）
- 用途：个人学习 / 自用
- 状态：已确认，第一阶段代码已实现

---

## 1. 目标与范围

### 1.1 第一阶段要做的
1. 扫描手机上的本地音乐文件
2. 在"资料库"中按 **歌曲 / 艺人 / 文件夹** 三种方式浏览
3. 播放本地音乐，支持后台播放、通知栏 / 锁屏控制、耳机线控
4. iOS 原生音乐 App 风格的界面，带毛玻璃质感

### 1.2 第一阶段不做的（只在代码里预留）
- 自建歌单、收藏
- 专辑分类、搜索
- 歌词、均衡器、睡眠定时
- 底部多个标签页（第一阶段底部只有"资料库"一个标签）
- iOS 版本

---

## 2. 技术选型

| 项目 | 选择 | 理由 |
|---|---|---|
| 语言 | Kotlin | Android 官方首选 |
| UI | Jetpack Compose + Material3 基础组件（样式全部自定义） | 适合做自定义的 iOS 风格 UI |
| 播放 | Media3 ExoPlayer + MediaSessionService | 官方方案，自带后台播放、通知栏、锁屏、线控、音频焦点 |
| 扫描 | MediaStore（ContentResolver 查询） | 系统已经建好音频索引，速度快，不需要遍历文件 |
| 本地数据库 | Room | 缓存扫描结果，启动时秒开；为歌单预留表 |
| 设置 / 状态持久化 | DataStore | 保存播放模式、上次播放的队列和进度 |
| 图片加载 | Coil | 加载专辑封面缩略图 |
| 毛玻璃效果 | Haze（chrisbanes/haze） | Compose 下的实时背景模糊 |
| 依赖注入 | Hilt | 理清模块之间的依赖关系 |
| 导航 | Navigation Compose（类型安全路由） | 支持每个标签页有自己独立的页面栈 |
| 拼音排序 | 系统自带的 ICU（`android.icu.text.Transliterator`） | 不用额外的库；Android 9 及以下只能按首字母分组 | 中文歌名、艺人名按拼音排序，生成 A–Z 索引 |
| 系统版本 | 最低 API 26（Android 8.0），目标 API 35 | API 31 及以上用实时模糊，更低版本退回成半透明 |

未选用的方案：Flutter（插件拼接多，后台播放问题排查困难）、React Native（音频生态弱）。

---

## 3. 整体架构

```
┌──────────────────────────────────────────────────┐
│ UI 层 (Compose)                                  │
│  AppScaffold：底部标签栏 + 全局迷你播放条 + 全屏播放页  │
│  资料库首页 / 歌曲列表 / 艺人列表 / 艺人详情 /          │
│  文件夹列表 / 文件夹详情 / 设置                       │
│  ViewModel：把数据转换成页面状态（StateFlow）           │
└────────────────┬────────────────────┬────────────┘
                 │ 查询数据            │ 播放指令 / 播放状态
┌────────────────▼────────┐  ┌────────▼───────────────────┐
│ 媒体库层 library         │  │ 播放控制层 playback          │
│  LibraryRepository      │  │  PlayerController（UI 侧）   │
│  Room 缓存 / 聚合 / 排序  │  │      ⇅ MediaController      │
└────────────────┬────────┘  │  PlaybackService（后台服务）  │
                 │           │   ExoPlayer + MediaSession   │
┌────────────────▼────────┐  └────────┬───────────────────┘
│ 扫描层 scanner           │           │
│  MediaStoreScanner      │           └─→ 通知栏 / 锁屏 / 耳机
│  MediaStoreObserver     │
└────────────────┬────────┘
                 ▼
        Android MediaStore（系统媒体库）
```

**原则：** UI 层只通过 `LibraryRepository` 和 `PlayerController` 这两个入口和下层打交道，不直接访问 MediaStore 或 ExoPlayer。

---

## 4. 模块与职责

工程采用单个 Gradle 模块，按包划分：

```
com.example.music
├── app/            Application、MainActivity、Hilt 配置（AppModule）
├── core/
│   ├── model/      Song、Artist、Folder、PlaybackState 等（纯 Kotlin，不依赖 Android）
│   ├── prefs/      SettingsRepository（用户设置）
│   └── util/       拼音排序键、乱码修复、时长格式化
├── scanner/        MediaStoreScanner、MediaStoreObserver、SystemMediaScanner、ScanFilter
├── library/        LibraryRepository
│   ├── db/         Room（Entity / Dao / Database / 映射）
│   └── artwork/    封面加载（Coil 与通知栏共用）
├── playback/       PlaybackService、PlayerController、PlaybackStateStore、MediaItem 映射
└── ui/
    ├── AppRoot.kt  权限判断 → 主界面
    ├── theme/      颜色、字体、玻璃效果
    ├── components/ 大标题页面、歌曲行、通用列表行、A–Z 索引条、胶囊按钮、空状态
    ├── common/     多个页面共用的歌曲列表模板和 ViewModel 基类
    ├── navigation/ 路由、TopLevelDestination、AppNavHost、GlassTabBar、AppScaffold
    ├── library/    资料库首页
    ├── songs/      歌曲列表
    ├── artists/    艺人列表、艺人详情
    ├── folders/    文件夹列表、文件夹详情
    ├── player/     迷你播放条、全屏播放页、进度条
    ├── settings/   设置页
    └── permission/ 权限引导页
```

### 4.1 scanner（扫描）
- 用 `MediaStore.Audio.Media` 查询所有音频
- 过滤规则（ScanFilter）：
  - `IS_MUSIC = 1`
  - 排除铃声、闹钟、通知音
  - 时长小于 30 秒的不收录（阈值可以在设置里调）
- 文件夹路径：优先取 `DATA` 的父目录（能区分内部存储和 SD 卡），取不到再用 `RELATIVE_PATH`
- 乱码修复：检测到标签是乱码时按 GBK 重新解码；还修不好就用文件名当歌名
- `MediaStoreObserver`：通过 ContentObserver 监听媒体库变化，变化时触发增量扫描（加 1 秒防抖）
- 手动"重新扫描"：先调用 `MediaScannerConnection.scanFile` 让系统重新索引常用目录，再重新查询
- 对外接口：`suspend fun scan(): List<Song>`

### 4.2 library（媒体库）
- 把扫描结果和 Room 中的数据对比，执行新增、更新、删除
- 由 `songs` 表聚合出艺人和文件夹（使用 SQL `GROUP BY`，不单独建表）
- 按拼音排序键排序，生成 A–Z 分组
- 对外接口（都返回 `Flow`）：
  - `songs()`、`recentlyAdded(limit)`
  - `artists()`、`songsOfArtist(name)`
  - `folders()`、`songsOfFolder(path)`
  - `songById(id)`
  - `suspend fun refresh(force: Boolean)`

### 4.3 playback（播放控制）
- `PlaybackService : MediaSessionService`
  - 持有 ExoPlayer 和 MediaSession
  - 开启 `handleAudioFocus = true`（来电或其他 App 播放时暂停或降低音量）
  - 开启 `handleAudioBecomingNoisy = true`（拔耳机或断开蓝牙时暂停）
  - 通知栏和锁屏控制由 Media3 默认通知提供
- `PlayerController`（单例，供 UI 使用）
  - 内部通过 `MediaController` 连接服务
  - 对外方法：`play(queue: List<Song>, startIndex: Int)`、`playShuffled(queue)`、`toggle()`、`next()`、`previous()`、`seekTo(ms)`、`setRepeatMode()`、`setShuffle()`
  - 对外状态：`state: StateFlow<PlaybackState>`；播放进度每 500ms 刷新一次，只在播放中刷新
- `PlaybackStateStore`：用 DataStore 保存队列中各歌曲的 ID、当前位置、进度、播放模式；启动时恢复，恢复后处于暂停状态

### 4.4 ui
见第 6 节。

### 4.5 主要流程
1. **启动**：检查权限 → 读取 Room 缓存并显示界面 → 后台调用 `refresh()` 同步最新数据
2. **播放**：用户点击某首歌 → ViewModel 调用 `PlayerController.play(当前列表, 点击位置)` → 通过 MediaController 传给 ExoPlayer 开始播放
3. **状态同步**：ExoPlayer 状态变化 → MediaSession 同步给通知栏和锁屏 → 同时更新 `PlaybackState`，迷你播放条和全屏播放页自动刷新
4. **后台**：退出 App 后服务继续播放；用户暂停后过一段时间，服务按 Media3 默认行为退出前台

---

## 5. 核心数据结构

```kotlin
data class Song(
    val id: Long,            // MediaStore ID
    val uri: String,         // content:// 播放地址（用 String，保持模型不依赖 Android）
    val title: String,
    val artist: String,      // 缺失时为 "未知艺人"
    val album: String,
    val albumId: Long,       // 用于取封面
    val durationMs: Long,
    val folderPath: String,  // 如 Music/周杰伦/
    val folderName: String,  // 如 周杰伦
    val fileName: String,
    val mimeType: String,
    val size: Long,
    val dateAdded: Long,     // 秒级时间戳，"最近添加"用
    val titleSortKey: String,  // 拼音，排序和 A–Z 索引用
    val artistSortKey: String,
    val folderSortKey: String,
)

data class Artist(val name: String, val songCount: Int, val coverAlbumId: Long?)

data class Folder(val path: String, val name: String, val songCount: Int)

enum class RepeatMode { OFF, ALL, ONE }

data class PlaybackState(
    val current: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<Song> = emptyList(),
    val index: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffle: Boolean = false,
)

// 预留：第一阶段只建表，不做界面
data class Playlist(val id: Long, val name: String, val createdAt: Long)
```

Room 表：
- `songs`：对应 Song，`id` 为主键，在 `artist`、`folderPath`、`titleSortKey`、`dateAdded` 上建索引
- `playlists`、`playlist_songs`（playlistId, songId, position）：预留，第一阶段不使用

---

## 6. 页面与 UI 设计

### 6.1 导航结构（为多个标签页预留）

```kotlin
enum class TopLevelDestination(val route: Any, val label: String, val icon: ImageVector) {
    LIBRARY(LibraryGraph, "资料库", Icons.Rounded.LibraryMusic),
    // 以后在这里加：SEARCH、PLAYLISTS、SETTINGS ...
}
```

- `GlassTabBar` 根据 `TopLevelDestination.entries` 渲染标签。第一阶段只有一项，按要求仍然显示底部标签栏
- 每个标签对应一个独立的嵌套导航图（例如 `LibraryGraph`），各自保留页面栈；切换标签时使用 `saveState` / `restoreState`
- 以后加标签时只需要两步：在枚举里加一项，再注册对应的导航图。`AppScaffold` 和 `GlassTabBar` 都不用改
- `AppScaffold` 统一放三样东西：内容区、底部的迷你播放条和标签栏、全屏播放页（覆盖在最上层）。所以无论进到哪一级页面，迷你播放条都在

### 6.2 页面列表

| 页面 | 内容 |
|---|---|
| **资料库首页** | 大标题"资料库"，右上角有设置入口。下面是 iOS 风格的分组列表：歌曲 / 艺人 / 文件夹（粉红色图标 + 名称 + 右箭头）。再往下是"最近添加"区域：两列封面网格，最多 12 首，点击直接播放 |
| **歌曲列表** | 大标题"歌曲"，顶部有"播放""随机播放"两个胶囊按钮；列表按拼音分组，右侧有 A–Z 快速索引条 |
| **艺人列表** | 圆形头像（取该艺人的第一张专辑封面）+ 名称 + 歌曲数 |
| **艺人详情** | 大标题为艺人名，下面是"播放/随机"按钮和该艺人的歌曲列表 |
| **文件夹列表** | 文件夹图标 + 文件夹名 + 路径（灰色小字）+ 歌曲数 |
| **文件夹详情** | 大标题为文件夹名，下面是"播放/随机"按钮和该文件夹内的歌曲列表 |
| **迷你播放条** | 悬浮在标签栏上方的毛玻璃圆角条：封面、歌名、播放/暂停、下一首；点击展开全屏播放页 |
| **全屏播放页** | 从底部滑出，可以下拉关闭；背景是当前封面放大后重度模糊再加暗化；封面暂停时缩小、播放时弹性放大；细进度条拖动时变粗；上一首/播放暂停/下一首；随机和循环按钮 |
| **设置页** | 重新扫描、最短时长过滤阈值、电池优化白名单引导、关于 |
| **权限引导页** | 说明为什么需要权限、"授予权限"按钮；被永久拒绝时改为"去设置开启" |
| **空状态** | 没有扫描到歌曲时，显示插图、文案和"重新扫描"按钮 |

### 6.3 视觉规范
- **主色**：`#FA2D48`（iOS 音乐的粉红色），用于按钮、图标、选中状态、进度条
- **背景**：浅色模式下分组页用 `#F2F2F7`、列表页用纯白；深色模式用纯黑 `#000000`，分组卡片用 `#1C1C1E`
- **字体**：Inter（SF 字体协议不允许在 Android 上使用）。大标题 34sp 粗体，导航标题 17sp 半粗，正文 17sp，副标题 15sp 灰色
- **毛玻璃 `Modifier.glass()`**：Haze 模糊半径约 24dp，叠加 70% 透明度的白色（深色模式为黑色），加 0.5dp 半透明描边。顶栏、标签栏、迷你播放条都使用这个组件
- **列表**：行高 56–64dp，封面圆角 6dp，分割线从文字左边缘开始（iOS 的缩进式分割线）
- **大标题顶栏**：内容往上滑时，大标题缩成居中的小标题，顶栏同时变成毛玻璃
- **动效**：统一使用弹簧动画；点歌、切歌、拖动进度条时有轻触感反馈
- **克制**：除了迷你播放条和封面，不用卡片和阴影，靠留白和分割线区分内容

---

## 7. 关键问题与处理

| 问题 | 处理 |
|---|---|
| 存储权限 | API 33 及以上申请 `READ_MEDIA_AUDIO`，API 32 及以下申请 `READ_EXTERNAL_STORAGE`。被拒绝时进入权限引导页 |
| 后台播放 | 声明 `FOREGROUND_SERVICE` 和 `FOREGROUND_SERVICE_MEDIA_PLAYBACK` 权限，服务类型设为 `mediaPlayback`。媒体通知不需要 `POST_NOTIFICATIONS` |
| 锁屏、通知栏、线控 | 由 MediaSession 自动提供 |
| 音频焦点、拔耳机 | 在 ExoPlayer 里开启对应选项（见 4.3） |
| 支持格式 | MP3、AAC/M4A、FLAC、WAV、OGG、Opus。ALAC 取决于设备，不保证 |
| 播放失败 | 文件被删除或格式不支持时，提示"无法播放"并自动跳到下一首；连续失败 3 次就停止 |
| 中文乱码 | 按 GBK 重新解码，修不好就用文件名当歌名 |
| 新文件没扫到 | 提供手动"重新扫描"（见 4.1） |
| 曲库很大时的性能 | 扫描放在 IO 线程；列表用 `LazyColumn` 并为每项设置 `key`；封面加载小尺寸缩略图 |
| 国产系统杀后台 | 在设置页引导用户关闭电池优化 |
| 恢复播放状态 | 用 `PlaybackStateStore` 恢复，恢复后处于暂停状态 |
| 模糊效果的兼容性 | API 31 以下自动退回成更不透明的纯色半透明 |

---

## 8. 后续扩展预留

| 功能 | 预留点 |
|---|---|
| 新的底部标签（搜索、歌单等） | `TopLevelDestination` 加一项，再注册对应导航图 |
| 自建歌单、收藏 | `playlists`、`playlist_songs` 表已建好 |
| 资料库首页加新分类（如专辑） | 首页分类入口由一个列表配置生成，加一项即可 |
| 专辑 | `songs` 表已有 `album` 和 `albumId` 字段 |
| 歌词 | 用 `folderPath` + `fileName` 定位同名的 `.lrc` 文件 |
| 均衡器、睡眠定时、倍速 | 在 `PlayerController` 上扩展方法，底层由 ExoPlayer 或系统音效接口实现 |
| Android Auto、桌面小部件 | 把 `PlaybackService` 升级为 `MediaLibraryService` |
| iOS | `core/model` 保持纯 Kotlin，以后可以用 Kotlin Multiplatform 复用 |

---

## 9. 第一阶段的开发顺序

1. 搭项目骨架：Gradle、Hilt、主题、`Modifier.glass()`、`AppScaffold` + 单标签的 `GlassTabBar`
2. 权限申请 + 扫描 + Room，先把歌曲列表显示出来
3. 后台播放服务 + `PlayerController` + 迷你播放条 + 通知栏和锁屏控制
4. 资料库首页、艺人列表和详情、文件夹列表和详情
5. 全屏播放页和动效
6. 设置页、空状态、乱码处理、播放失败处理、恢复播放状态

## 10. 验收标准

- 首次启动授予权限后，能看到手机上的歌曲，并能按艺人和文件夹浏览
- 点击任意歌曲都能播放；退出 App 后继续播放，通知栏和锁屏能控制，拔耳机会暂停
- 杀掉 App 再打开，迷你播放条显示上次播放的歌曲和进度
- 在 1000 首以上的曲库里，列表滑动没有明显卡顿
- 浅色和深色模式下，顶栏、标签栏、迷你播放条都有毛玻璃效果（API 31 及以上）

---

## 11. 第一阶段补充（2026-11-30）

### 11.1 改动清单
| 需求 | 实现 |
|---|---|
| 扫描忽略 90 秒 | "忽略短于"选项改为：不限 / 15 / 30 / 60 / 90 秒 |
| 自建歌单 | 资料库首页新增"歌单"入口（排在第一位）；支持新建、重命名、删除、批量添加歌曲、拖动排序、移除 |
| 长按歌曲 | 操作表：下一首播放、添加到歌单、歌曲信息、多选、删除 |
| 删除的含义 | 歌单里是"从歌单移除"（文件保留）；歌曲、艺人、文件夹、最近添加里是"从手机删除"（Android 11+ 由系统弹窗确认，10 及以下由 App 弹窗确认） |
| 多选 | 长按菜单进入；顶栏"取消 / 已选择 N 首 / 全选"，底部操作栏：下一首播放、添加到歌单、删除 |
| 最近添加 | 改为一排可横向滑动的小卡片（112dp），只占一行 |
| 设置 | 新增"外观"：8 种主题色（粉红、红、橙、绿、青、蓝、靛蓝、紫），深色模式（跟随系统 / 浅色 / 深色） |

### 11.2 数据变更
- 数据库升级到 v2：`playlist_songs` 主键改为 `(playlistId, songId)`，同一首歌在一个歌单里只出现一次，`position` 决定顺序
- 升级时直接重建数据库（歌曲缓存会重新扫描；v1 没有歌单数据，不会丢失用户内容）
- 歌曲文件被删除后，歌单里的记录保留但不显示；文件恢复后自动重新出现

### 11.3 新增模块
- `library/PlaylistRepository`、`library/db/PlaylistDao`：歌单数据
- `library/SongFileDeleter`：按系统版本删除文件
- `ui/common/actions/`：长按菜单、选择歌单、歌曲信息、多选操作栏、删除流程，所有歌曲列表共用
- `ui/playlists/`：歌单列表、歌单详情（含编辑模式）、添加歌曲
- 拖动排序使用 `sh.calvin.reorderable` 库

---

## 12. 搜索（2026-11-30）

- 底部新增"搜索"标签（`TopLevelDestination.SEARCH`）。再次点击当前标签会回到该标签首页；切换标签用淡入淡出，同一标签内的页面仍是左右推入
- 搜索范围：本地歌曲（标题、艺人、专辑）、艺人、歌单、文件夹
- 匹配规则（`library/search/LocalSearch`）：原文包含 / 全拼 / 拼音首字母，不区分大小写；以关键词开头的排在前面；歌曲最多返回 200 首
- 结果页每类先显示几条（歌曲 8 条，其他 4 条），点"显示全部"展开；歌曲支持长按菜单
- 最近搜索保存在 DataStore，最多 10 条，可单条删除或全部清除
- 搜索标签下的艺人、文件夹、歌单详情复用资料库里的页面：两套路由的属性名相同，ViewModel 按名字读取参数（`RouteArgs`）
- 网易云音乐：官方目前不允许个人开发者在自己的 App 里调用接口，暂不接入，详见 `docs/netease-integration.md`

---

## 13. 0.4.0：无损适配、歌词与 Android 交互（2026-12-07）

### 13.1 界面显示修复
- 底部标签栏：内容高度改为 60dp，底部再留 `max(系统导航栏 inset, 8dp)`，解决全面屏手势条遮住"资料库 / 搜索"文字的问题；列表底部留白同步使用同一个值（`ui/common/Insets.kt`）
- 歌曲列表：显示 A–Z 索引条时，歌曲行右侧固定留 22dp，正在播放图标不再和索引字母重叠
- 播放页：封面尺寸按可用高度计算（`maxHeight - 278dp`，再受宽度限制），小屏 / 横屏可以纵向滚动；页面底部额外留 8dp，页码圆点不会被手势条压住
- 播放页背景：封面模糊后再加 52% → 86% 的黑色渐变，浅色封面上的白色标题、状态栏图标也保持可读
- 播放页顶栏、歌词页、迷你播放条统一使用 `statusBarsPadding` / `navigationBarsPadding`

### 13.2 音乐源文件适配（FLAC / MP3）
- `metadata/MediaTagReader`：直接解析 FLAC 的 Vorbis Comment（TITLE / ARTIST / ALBUM / LYRICS / UNSYNCEDLYRICS）和 PICTURE 块；解析 MP3 ID3v2.3 / 2.4 的 TIT2、TPE1、TALB、USLT、APIC
- `metadata/EmbeddedArtwork`：MediaStore 的 `loadThumbnail` 取不到封面时，直接读 FLAC PICTURE / MP3 APIC，再退到专辑封面
- `core/util/FileNameMetadata`：未写标签的文件按文件名拆艺人和歌名；支持"歌手 - 歌名"、"歌名-歌手"、去掉 `(母带)` `(臻品母带)` `(2)` 等后缀、去掉 `01.` 序号；用曲库里已知艺人辅助判断顺序
- 扫描器先读完所有行，再用已知艺人集合解析文件名；MediaStore 的 `<unknown>` / "未知" 视为缺失
- 没有封面时，`ArtworkImage` 用歌曲 ID 生成低饱和度渐变 + 歌名首字占位，替换原来的灰色音符

### 13.3 歌词
- `lyrics/Lyrics` + `lyrics/LrcParser`：支持 `[mm:ss]`、`[mm:ss.xx]`、`[mm:ss:xx]`、`[h:mm:ss.xx]`、一行多个时间标签、`[offset:]`、纯文本歌词；`Lyrics.indexAt` 二分查找当前行，同一时间点的原文 / 翻译一起高亮
- `lyrics/LyricsRepository`：查找顺序为同名 `.lrc`（UTF-8 / UTF-16 / GBK 自动识别）→ 内嵌歌词；按歌曲 ID 做 LRU 缓存，支持强制重新加载
- `ui/player/NowPlayingScreen`：封面页与歌词页放在 `HorizontalPager` 里，封面**向左滑**进入歌词；歌词页向右滑或按返回键回到封面，封面按返回键关闭播放页
- 歌词页：当前行白色加粗、自动滚动到中间；点击任意行 seek 到对应时间；顶部 / 底部渐隐；没有歌词显示 `暂无歌词` 和重新加载按钮
- 封面页点击右上角歌词图标也可以直接切换，不依赖手势

### 13.4 Android 交互统一
- `ui/components/Modifiers.kt`：`pressHighlight` / `bounceClick` 改为 Material 水波纹，去掉整行变灰、按压缩放和每次点击震动（长按仍保留触感）
- 播放页去掉 iOS 的下拉手柄、下拉关闭、封面"呼吸"缩放和弹簧动画；进入 / 退出改为淡入 + 轻微位移
- 进度条改为 Material 3 `Slider`（带可拖动滑块），替换 iOS 的细线拖动变粗
- 上一首 / 下一首图标改用 Material 的 `SkipPrevious` / `SkipNext`；返回键改用 Material 返回箭头，去掉 iOS 的 `ArrowBackIos` 和上一页标题
- 页面切换去掉 iOS 的整页视差，改为 Material 的淡入淡出 + 1/12 宽度平移；标签切换仍是淡入淡出
- 返回：`BackHandler` + `android:enableOnBackInvokedCallback="true"`，全面屏边缘返回可用；播放页内再按一次返回会先回到封面

### 13.5 版本管理
- 开发在独立分支 `feature/android-ui-lyrics-v0.4.0` 上完成，改动前基线为 `main` 的 `7de8150`（标签 `v0.3.0`）
- 提交按“扫描与标签”“歌词”“界面与交互”“文档”拆分，方便单独 revert
- 发布标签 `v0.4.0`；回滚方法见 `README.md` 的"版本管理与回滚"
