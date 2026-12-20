# 开发指南

[项目首页](../../README.md) · [构建环境](../../README.md#从源码构建) · [贡献与反馈](../../README.md#贡献与反馈) · [发行说明](release-notes.md)

[代码入口](#代码入口) · [播放](#播放) · [网络与下载](#网络与下载) · [界面与交互](#界面与交互) · [验证与提交](#验证与提交)

<a id="code-layout"></a>

## 代码入口

Android 和桌面端各自启动，随后进入同一个 [AppRoot.kt](../../app/src/jvmShared/kotlin/app/ailiaili/AppRoot.kt)。排查页面问题时，先看路由把哪些参数传给了功能模块，再沿页面状态、数据仓库和网络请求往下查。

| 要改的内容 | 模块与入口 |
| --- | --- |
| Android 启动、系统交互、打包 | [androidApp](../../androidApp) 中的 [MainActivity.kt](../../androidApp/src/main/java/app/ailiaili/MainActivity.kt) 和模块构建脚本 |
| 桌面启动、窗口、托盘、打包 | [desktopApp](../../desktopApp) 中的 [Main.kt](../../desktopApp/src/main/kotlin/app/ailiaili/Main.kt) 和模块构建脚本 |
| 导航、页面恢复、主题和更新提示 | [app](../../app)，从 [ShellViewModel.kt](../../app/src/jvmShared/kotlin/app/ailiaili/ShellViewModel.kt) 查看导航栈 |
| 各页面的状态、界面和操作 | [feature](../../feature) 下对应的 `feature:*` 模块 |
| 通用 Compose 组件、主题、刷新、筛选和输入 | [core:designsystem](../../core/designsystem) |
| 依赖初始化、账号、设置、离线数据 | [core:data](../../core/data) 中的 [AppGraph.kt](../../core/data/src/jvmShared/kotlin/app/ailiaili/core/data/AppGraph.kt) 和 [BiliRepository.kt](../../core/data/src/jvmShared/kotlin/app/ailiaili/core/data/BiliRepository.kt) |
| B 站接口、响应解析、请求策略和 CDN 选择 | [core:network](../../core/network) 中的 [BiliClient.kt](../../core/network/src/jvmShared/kotlin/app/ailiaili/core/network/BiliClient.kt) |
| 数据模型、播放规则、链接解析和展示规则 | [core:model](../../core/model) |
| 播放引擎和缓冲策略 | [core:player](../../core/player) 中的 [PlayerEngine.kt](../../core/player/src/jvmShared/kotlin/app/ailiaili/core/player/PlayerEngine.kt) |

### 源集与依赖方向

- 两端共用的界面和行为放在 `jvmShared`。新增平台能力沿用 `expect` 和 `actual`，Android 实现在 `androidMain`，桌面实现在 `jvmMain`。纯 JVM 测试放在 `jvmTest`。
- 页面通过 `BiliRepository` 访问数据。由 `core:data` 组装网络客户端和本地存储，`core:network` 不依赖 `core:data`。所有 `core` 模块都不导入 `feature` 模块的代码。
- 模块清单见 [settings.gradle.kts](../../settings.gradle.kts)，依赖版本见 [libs.versions.toml](../../gradle/libs.versions.toml)。

<a id="playback-and-network"></a>

## 播放

<a id="requests-and-playback-screens"></a>

### 页面职责

| 行为 | 修改位置 |
| --- | --- |
| 播放状态、生命周期和手势 | [Player.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/Player.kt) |
| 确定分 P、CID 和起播位置 | [PlaybackResolver.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/PlaybackResolver.kt) |
| 播放、暂停、进度条等控制项 | [PlayerTransport.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/PlayerTransport.kt) |
| 评论和回复界面 | [PlayerComments.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/PlayerComments.kt) |
| 字幕和弹幕绘制 | [SubtitleOverlay.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/SubtitleOverlay.kt) 和 [DanmakuOverlay.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/DanmakuOverlay.kt) |

首页预览和完整播放器共用 `PlayerEngine` 接口，播放地址都由仓库层获取。片流翻页停稳后只保留当前页的预览，离开片流时释放。系统媒体控制权交给完整播放器。

B 站 JSON 字幕和弹幕由两端共用的 Compose 浮层绘制，时间取自播放时钟。弹幕每帧的位置变化放在绘制阶段，避免整页随之重组。

<a id="playback-engines-and-timing"></a>

### 缓冲、倍速和画面

缓冲时长统一由 [BufferPolicy.kt](../../core/player/src/jvmShared/kotlin/app/ailiaili/core/player/BufferPolicy.kt) 决定。不同播放路径应用配置的位置不同。

| 播放路径 | 配置如何生效 |
| --- | --- |
| Android · Media3 | 下次准备媒体时应用新的缓冲配置。不同配置共用内存分配器。 |
| 桌面 · HTTP 点播 | [ReplayCache.kt](../../core/player/src/jvmMain/kotlin/app/ailiaili/core/player/ReplayCache.kt) 按配置时长预读音视频轨道，LibVLC 只保留较短的播放缓冲。 |
| 桌面 · 直播或直连网络流 | 通过 VLC 的 `:network-caching` 设置网络缓冲。 |

- 桌面端使用独立音轨时，变速期间临时调整音频时间戳。速度稳定后逐步将偏移降到零。连续变速时，从当前偏移接着调整。
- VLC 回调通过 [FramePump.kt](../../core/player/src/jvmMain/kotlin/app/ailiaili/core/player/FramePump.kt) 发布画面，Compose 绘制已发布的图像。切换尺寸或关闭播放器时，等界面完成最后一次绘制再释放图像。

### 跳转后何时保存进度

1. 发出跳转请求后，等待引擎确认。确认前不要写入进度或推进播放队列。
2. 桌面端检查实际时间与目标的差值是否在 1.5 秒内。视频正在播放时，还要等一帧新画面。
3. 如果位置或画面停滞，按 [SeekWatchdog.kt](../../core/player/src/jvmMain/kotlin/app/ailiaili/core/player/SeekWatchdog.kt) 的策略重试，必要时在目标位置重新打开媒体。提前收到结束事件时先尝试恢复，避免误播下一条。

## 网络与下载

### 请求策略

| 请求类型 | 处理方式 |
| --- | --- |
| 可复用的读取请求 | 沿用 `BiliClient` 的请求合并与短期缓存策略。涉及账号的数据按账号隔离。 |
| 获取播放地址 | 走现有仓库流程，播放地址不进入读取缓存。 |
| 点赞、投币、发送消息等写操作 | 不自动重试，避免重复提交。 |

<a id="offline-downloads"></a>

### 离线任务

1. 页面把任务交给 [DownloadQueue.kt](../../core/data/src/jvmShared/kotlin/app/ailiaili/core/data/DownloadQueue.kt)，用 BV 号和 CID 共同标识一个分 P。离开页面后任务继续运行。
2. [OfflineCache.kt](../../core/data/src/jvmShared/kotlin/app/ailiaili/core/data/OfflineCache.kt) 先暂存音视频轨道。续传前检查 HTTP 响应的字节范围、长度和文件版本，确认匹配后才追加数据。轨道就绪后再写入缓存元数据。
3. 字幕和弹幕随已完成的媒体保存。离线播放复用在线播放的字幕与弹幕浮层。
4. Android 由可见的 Activity 启动[下载前台服务](../../androidApp/src/main/java/app/ailiaili/DownloadService.kt)。网络变化和通知按钮操作都交给共享队列处理。

<a id="shared-screens-and-components"></a>

## 界面与交互

### 组件速查

| 场景 | 组件与用法 |
| --- | --- |
| 一组播放量、点赞数等指标 | `MetricFlow` 搭配 `MetricChip`。列表用紧凑尺寸，详情页头用常规尺寸，窄屏允许换行。 |
| 个人资料中的数字、卡片辅助信息 | 数字用 `MetricStat`，辅助信息用 `MetaRow`。 |
| 直播状态、画质、未读数 | `BiliBadge`。覆盖在缩略图上时使用 `Dark` 和 `Solid`。 |
| 筛选、建议操作 | `BiliFilterChip`、`BiliAssistChip` |
| 视频互动、发现页操作 | 按布局选 `BiliActionPill` 或 `BiliActionItem`。发现页头部用 `BiliHeaderAction`。 |
| 分组面板、分区标题、互斥选项 | `AliStagePanel`、`BiliSectionHeader`、`AliStageMenuOption` |
| 分段标签与内容区 | 标签用 `AliLinkedTabs`，随选中项变化的区域用 `AliTabContent`。 |
| 首次加载、空内容、错误 | `LoadBox` 或对应的共享状态组件 |
| 已显示内容，下一页加载失败 | 用 `BiliPaginationFooter` 保留已有内容，重试失败的那一页。 |

<a id="interaction-and-navigation"></a>

### 标签切换与页面恢复

所有分段标签都基于 [LinkedTabs.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/LinkedTabs.kt) 中的 `AliLinkedTabs`。底部频道刻度条和 `AliStageTabs` 只配置这一个组件。组件负责测量、选择、按压缩放、触觉反馈和键盘焦点，并让选中指示条随移动距离调整模糊程度、以弹簧动画归位。不要再画第二个指示条或另做分段布局。

| 参数 | 使用场景 |
| --- | --- |
| `item`、`itemWeight` | 前者提供每项内容，后者控制权重，可让选中项变宽。 |
| `underline`、`indicatorCorner` | 调整文字标签的下划线与指示条圆角。 |
| `selected = -1` | 当前没有选中项。 |
| `drag` | 标签组直接处理拖动时用 `Immediate`，需先保留滚动手势、长按后再拖动时用 `Hold`，位于横向滚动容器内时用 `None`。 |

- 用 `AliTabContent(target)` 只包住随标签变化的内容。它只保留一个内容实例，每次目标变化时重放模糊和回弹动画，避免新旧页面同时组合、重复触发首次加载。
- 在列布局中可用 `Modifier.weight(1f)` 留出内容空间。用可保存的状态容器管理各标签的滚动位置，在内容区内按标签设置 `SaveableStateProvider`。
- 标签和路由切换沿用 `aliScreenTransition`。参与动画的页面使用不透明背景。导航复用按压反馈，保留键盘焦点标识。

### 搜索、输入和焦点

- `BiliSearchField` 在提交后执行操作时传入 `onSearch`，实时筛选时传入 `null`。输入草稿与已提交的搜索词分开保存，翻页和刷新沿用已提交的词。
- 批量编辑时把每行的 `checked` 传给 `VideoListRow`，让行组件统一处理勾选，避免点击一次切换两次。
- 自定义点击、选择和开关控件与 `aliControlFeedback` 共用同一个交互源。列表行在起始侧显示焦点标记。视频上方的指针反馈只作用于图标，键盘焦点使用播放强调色。
- 在当前页面的组合函数中调用 `RegisterPageRefresh` 注册 F5。离开页面后，导航栈可能仍保留该页的 ViewModel。

<a id="layout-images-and-links"></a>

### 样式、图片和外链

- 片流、搜索、动态、个人资料和播放器共用页头、标签与进度条。播放状态由页面持有。语义颜色用 `MetricTone`，窗口宽度适配用 `LocalWindowForm`。
- 面板、导航、弹窗和播放控件用 `AliMaterial`。页面使用主题背景，阴影仅用于悬浮元素。表面、遮罩和矢量资源使用纯色填充。滚动列表和播放控件不做背景模糊或逐帧截图。
- 与尺寸有关的标记在绘制阶段缓存。只有可操作元素显示按压动画，加载结束就停止加载动画。能复用的筛选结果放在共享派生状态中。
- 缩略图和头像用 `cdnThumb`，查看大图时加载原图。应用支持的目标走内部导航，外部网址通过 `ExternalLinkDialog` 或 `rememberExternalLinkOpener` 打开。

<a id="verification"></a>

## 验证与提交

先按[构建环境说明](../../README.md#从源码构建)配置工具链。在仓库根目录按改动范围选择命令。Windows 下把 `./gradlew` 换成 `gradlew.bat`。

| 验证内容 | 命令 |
| --- | --- |
| 文档的本地链接与标题锚点 | `python3 .github/scripts/check_docs.py` |
| 共享 JVM 测试、桌面编译和纯色填充检查 `verifyFlatUi` | `./gradlew verifyJvm` |
| Android 调试包 | `./gradlew :androidApp:assembleDebug` |
| Android 静态检查 | `./gradlew :androidApp:lintDebug` |
| 启动桌面应用 | `./gradlew :desktopApp:run` |

修改播放、平台接口或交互后，运行受影响的应用，走一遍改动涉及的操作。修改共享布局或输入时，还要在对应平台检查列表滚动。提交说明中列出实际执行的命令和验证过的平台或设备。可对照 [CI 配置](../../.github/workflows/ci.yml)和 [PR 模板](../../.github/pull_request_template.md)。

版本号以 [gradle.properties](../../gradle.properties) 中的 `appVersion` 和 `appVersionCode` 为准。长期使用说明同步更新[中文首页](../../README.md)和[英文首页](../../README.en.md)。待发布的变更写入[发行说明](release-notes.md)草稿，临时计划和评审记录留在任务、Issue 或 PR 中。提交前排除本地凭据、签名密钥、原始会话及诊断数据。
