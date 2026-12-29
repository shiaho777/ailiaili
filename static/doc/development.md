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

桌面启动时，如果用户已接受使用说明、无需展示外观引导且默认页是首页，[StartupRecommendations.kt](../../feature/home/src/jvmShared/kotlin/app/ailiaili/feature/home/StartupRecommendations.kt) 会提前请求第一页。首页只接收当前账号、当前推荐来源在 30 秒内的这一次请求。刷新和翻页沿用原流程。

首页预览和完整播放器共用 `PlayerEngine` 接口，播放地址都由仓库层获取。片流翻页停稳后只保留当前页的预览，离开片流时释放。系统媒体控制权交给完整播放器。

桌面端选择服务端线路或自动测速，且默认画质优先使用 DASH 时，`OpeningHints` 为已知 CID 的普通视频并行请求详情和播放地址。窗口有焦点、页面转场结束且列表停稳 180 毫秒后，视频网格、分区列表和收藏夹按顺序准备最多六条完整可见的视频。最多同时准备两条，空闲时可立即启动两条，之后每 500 毫秒恢复一个名额。滚动、切出窗口、进入选择模式或超过 15 秒就取消未完成的任务。已完成的结果仅在当前播放入口的内存中保留，最多六条，从发起请求起 30 秒内可复用。两种模式都可以通过 HEAD 提前连接普通 CDN 节点，禁用重定向，每 30 秒最多 4 个主机、同一主机一次。服务端模式只连接返回的音视频主线路，自动测速模式还可预连接备用线路。跳过 PCDN。此时不下载正片，也不记录观看进度。

鼠标在其他允许预览的封面停留 140 毫秒后，单独准备当前封面，两次请求至少间隔 700 毫秒。悬停和可见卡片共用同一组连接预热限额。移开、滚动或超过 4 秒就丢弃悬停任务。按下时核对账号、目标和设置，接手匹配的请求，取消其余未完成的任务。自动模式下根据最新的音视频测速结果重新选择同一清晰度和编码的线路，再预读正片。预览播放器仍自行加载预览流。桌面端在播放器开始播放后才安排后台线路测速，准备下一条视频时取消上一条的测速。

桌面端通过 [PlaybackLaunch.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/PlaybackLaunch.kt) 同时准备播放器和视频详情。视频卡片和支持直接播放的列表行在鼠标主键按下时开始准备，点击确认后沿用同一任务。550 毫秒内没有确认就取消，其他入口在打开播放页时启动准备。页面进场时接手已确认的任务。若 5 秒内没有对应页面接手，会取消任务并释放播放器。普通视频已有 CID 且没有指定分 P 时，`prepareOpening` 同时请求播放地址。只在本次打开时使用，正式起播前核对账号、视频、分 P 和画质。缺少 CID 或指定分 P 时，先用详情确定目标，再立即请求播放地址。播放页复用同一份详情和分 P 选择规则。切换播放列表中的普通视频时，已有 CID 的条目也并行请求详情和播放地址。番剧仍先确定剧集。悬停和片流预取复用仓库的详情缓存，播放地址不写入通用接口缓存或磁盘。

普通合集按 BV 号和 CID 定位当前集，只有 BV 号唯一时才用它兜底。进入视频时保留当前分 P 的旧进度，展开合集时再读取其他条目的本机记录。续看建议仅响应点击，沿用原有的选集与续播规则。

连播目标由播放结束事件生成。倒计时期间，`CountdownOpening` 只为 CID 已知的普通分 P 和队列视频提前请求地址，队列视频同时请求详情。Android 根据默认网络的非计费标志决定是否准备，与下载偏好无关。取消、切换目标或账号、线路、画质变化时取消未接手的请求。倒计时结束与立即播放共用同一份请求，准备失败时按正常路径重试。准备期间不调用播放器预读，也不写播放进度。

桌面播放页接手已确认的请求并注册播放监听后立即启动点播。已知 BV 号、稿件号、CID 和标题的普通视频，如果取流先成功并提供时长，可以用卡片信息和单集时长先起播。分 P 由链接指定、缺少 CID 或打开番剧时，仍先确定播放目标。详情返回后，核对账号、稿件和正在播放的分 P，只补齐信息，不重新起播。视频绘制节点执行首帧绘制后，通过 `onFirstFrame` 通知播放页。播放页等两个帧回调，给窗口留出合成时间后显示底部控制栏，同时加载章节、进度条预览图和互动状态，随后加载简介、标签、在线人数和相关推荐。字幕和弹幕保留原来的加载时机。慢请求最多延后控制栏 450 毫秒，出错时立即显示。性能测试分别记录按下、松开、取流、解码、绘制和窗口合成时间，比较同一组视频、点击间隔和焦点状态，同时区分窗口是否被遮挡。

macOS 的 Metal 渲染器在窗口被遮挡时可能延后重绘。点击确认后，如果播放页在 16 毫秒后仍未接手同一请求，`OpeningRedraw` 请求窗口立即重绘一次。点播首帧就绪后也检查一次，如果 16 毫秒后同一次播放仍未绘制，就请求重绘。窗口隐藏、最小化或任务取消时跳过。后续帧仍使用正常的渲染调度。

桌面端的「返回」按钮独立于顶部栏的显示动画。普通播放时保留按钮的点击区域，鼠标移入后立即按下也能命中。隐藏时不接受键盘焦点，锁定控件和画中画时移除点击区域。鼠标离开画面要清除上次坐标，再次进入时即使坐标相同也要显示控件。

[PlayerTransport.kt](../../feature/player/src/jvmShared/kotlin/app/ailiaili/feature/player/PlayerTransport.kt) 通过 `PlayerChromeEdge` 让同一侧的按钮、文字和边缘阴影一起淡入淡出。`AliVideoEdgeShadow` 缩放一小块裁剪后的阴影，不读取视频像素。悬停范围只覆盖操作区，阴影和预览图不参与命中测试。主播放器和置顶小窗分别由 `PlayerMouse` 记录鼠标移动时间，鼠标停在控件上时暂停自动隐藏。

B 站 JSON 字幕和弹幕由两端共用的 Compose 浮层绘制，时间取自播放时钟。弹幕每帧的位置变化放在绘制阶段，避免整页随之重组。

<a id="playback-engines-and-timing"></a>

### 缓冲、倍速和画面

缓冲时长统一由 [BufferPolicy.kt](../../core/player/src/jvmShared/kotlin/app/ailiaili/core/player/BufferPolicy.kt) 决定。不同播放路径应用配置的位置不同。

| 播放路径 | 配置如何生效 |
| --- | --- |
| Android · Media3 | 下次准备媒体时应用新的缓冲配置。不同配置共用内存分配器。 |
| 桌面 · HTTP 点播 | [ReplayCache.kt](../../core/player/src/jvmMain/kotlin/app/ailiaili/core/player/ReplayCache.kt) 按配置时长预读音视频轨道，LibVLC 只保留较短的播放缓冲。 |
| 桌面 · 直播或直连网络流 | 通过 VLC 的 `:network-caching` 设置网络缓冲。 |

[DesktopPlayback.kt](../../core/player/src/jvmMain/kotlin/app/ailiaili/core/player/DesktopPlayback.kt) 在后台预热 VLC。macOS 使用内置的 10 帧无声黑色视频预热 HEVC 解码和画面输出，遵循硬件解码开关。样片只在临时目录使用，收到首帧或等待 1.5 秒后在后台释放播放器并删除样片。桌面播放器共享同一配置的工厂，播放实例、帧、音量和临时缓存各自独立。退出播放页时释放实例，应用关闭时清理工厂。

桌面点播由 [MediaRequest.kt](../../core/network/src/jvmMain/kotlin/app/ailiaili/core/network/MediaRequest.kt) 发出范围请求。媒体客户端复用 OkHttp 的连接池和 TLS 配置，保留播放引擎独立的代理策略。自动模式在同一主机上分别记录视频和音频的加载耗时，只有同类轨道缺少样本时才参考另一轨。后台读取视频前 128 KiB、音频前 32 KiB 时计时，文件较小或预读队列已满时提前结束计时。播放器无需等待计时结束。复用 HTTP/2 连接的机会较大时，选线评分在 30 秒内扣除四分之三的首次建连耗时。备用线路的触发时机仍按完整耗时计算。可替换地址的备用线路评分相同时，优先尝试内置的通用镜像，若服务端已提供同主机的地址则保留原签名。存在备用线路时，首次等待 15 毫秒。历史耗时小于 90 毫秒时等待 50–70 毫秒，达到 90 毫秒时等待 40 毫秒，达到 180 毫秒或上次被备用线路抢先时等待 25 毫秒。主线路明确失败时立即尝试备用线路。只采用先通过范围、长度和前 8 KiB 数据检查的响应，文件较小时检查到末尾。取消另一条连接。后续跳转仍请求获选的来源。服务端和手动模式不并行请求备用线路。

桌面端的播放器准备、视频详情、播放地址和起播操作使用独立的 IO 并发额度。详情和自动模式下的普通视频 DASH 首次取流使用独立的 OkHttp 调度队列，沿用已有连接。正常响应直接返回。调度后 260 毫秒仍无响应或发生临时传输错误时，另用独立队列和连接池补发一次。任一请求遇到临时传输错误时，继续等待另一条已发出的请求。两次都遇到传输错误时，只有详情请求保留退避后的第三次机会。重复打开同一目标时，共用同一组请求。服务端明确返回业务错误时不会触发补发。

某一轨只有一个地址时，`ReplayCache` 最多给这条轨道补开一次连接。开头 8 KiB 在 180–290 毫秒内还未收齐或服务端返回 5xx 时，普通分轨点播会尝试重新取流。两轨共用一次取流，最多等 320 毫秒。只接收同账号、同分 P、同画质、同分辨率、同时长和编码匹配的返回值，音频按原音质匹配。收到的新地址要通过媒体域名校验，保留服务端签名。没有新地址则用独立连接池重连原地址。主请求一直保留到有可用响应，选中一条连接后取消另一条，不混用不同来源的字节。切换媒体或退出时取消未完成的补救请求。

桌面分轨点播通过 `ReplayCache` 同时打开音视频连接。每轨起播时为预读队列提供至少 128 KiB 容量，收到首批字节就交给 VLC，无需等队列填满。若一轨已读到 512 KiB 而另一轨还未通过首包校验，快轨的后台预读最多让出 250 毫秒。VLC 接手后按缓冲设置管理队列，每条连接最多使用 4 MiB 预读空间。跳转时先检查缓存。若文件头提供可用的 MP4 分段索引，按轨道提前请求目标位置。只有 VLC 请求的范围与预读连接一致时才沿用连接。缺少索引或预读失败时沿用常规范围请求。直播和本地视频不走这条路径。

桌面临时缓存按轨道限制磁盘占用，正式播放为 512 MiB，预览为 8 MiB。短轨直接按文件偏移写入。长轨保留开头 256 KiB，余下空间按 256 KiB 分块，按需分配并循环利用最久未访问的槽位。读写槽位和更新有效字节区间共用轨道锁，网络传输在锁外进行。

- 桌面端使用独立音轨时，变速期间临时调整音频时间戳。速度稳定后逐步将偏移降到零。连续变速时，从当前偏移接着调整。
- 桌面端每帧将 VLC 像素复制到一块独立的 Skia `Data`，渲染和截图通过各自的 `Image` 共用这块只读数据。VLC 回调通过 [FramePump.kt](../../core/player/src/jvmMain/kotlin/app/ailiaili/core/player/FramePump.kt) 发布画面，Compose 收到新帧后请求重绘，暂停时不再逐帧轮询。切换尺寸或关闭播放器时，等界面完成最后一次绘制再释放图像。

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

`SingleFlight` 按请求键统计仍在等待的调用者。单个页面退出只取消自己的等待，最后一个调用者退出时才取消底层请求。公开缩略图在预取位置和可见位置之间移动时沿用同一加载任务。离开两个范围后取消预取，128 KiB 以内的缩略图在读取响应体时也能取消。

自动测速在最近一次 DASH 选线后延迟 2 秒开始，重新选线会取消上轮测速，每次最多并发两条线路，每条最多取 96 KiB 样本。测速只统计范围和长度匹配的媒体响应。[RouteTimings.kt](../../core/network/src/jvmShared/kotlin/app/ailiaili/core/network/RouteTimings.kt) 按节点域名记录实际起播耗时，保留 3 分钟，失败记录保留 1 分钟。记录只放在内存中，最多 64 条。切换配置会取消旧测速并清空记录。只有绑定节点的地址时跳过换域名测速。屏蔽 PCDN 时，优先检查首选编码的普通 CDN 地址。若只有点对点线路，再查找同档、码率不更高且设备可解码的普通 CDN 视频流。

<a id="offline-downloads"></a>

### 离线任务

1. 页面把任务交给 [DownloadQueue.kt](../../core/data/src/jvmShared/kotlin/app/ailiaili/core/data/DownloadQueue.kt)，用 BV 号和 CID 共同标识一个分 P。离开页面后任务继续运行。
2. [OfflineCache.kt](../../core/data/src/jvmShared/kotlin/app/ailiaili/core/data/OfflineCache.kt) 先暂存音视频轨道。续传前检查 HTTP 响应的字节范围、长度和文件版本，确认匹配后才追加数据。轨道就绪后再写入缓存元数据。
3. 字幕和弹幕随已完成的媒体保存。离线播放复用在线播放的字幕与弹幕浮层。
4. Android 由可见的 Activity 启动[下载前台服务](../../androidApp/src/main/java/app/ailiaili/DownloadService.kt)。网络变化和通知按钮操作都交给共享队列处理。

<a id="shared-screens-and-components"></a>

## 界面与交互

### Material 3 主题和动效

[Theme.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/Theme.kt) 通过 `MochiMaterialTheme` 共享颜色、字阶和连续圆角。[Appearance.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/Appearance.kt) 在没有自选颜色和壁纸取色时使用固定三色。玄武黑（`#1F2226`）和雪浪白（`#E6E8E5`）随明暗互换，导航选中项使用风雪灰（`#919AA4`）配玄武黑。带次要文字的选中行用 `selectionSurface` 和 `onSelectionSurface` 保持对比度。自选颜色或壁纸取色通过 Mochi 的 `ThemeController` 生成色板，开启 Nothing 时优先使用 `mochi-nothing` 的固定色板。用 `animateMochiColorScheme` 处理配色过渡，明暗切换时通过外层 `MochiThemeRevealHost` 揭开新主题。保持单一内容树，避免切换主题时重建页面。颜色预览只更新组合中的草稿，系统图标读取已保存颜色。

[外观引导](../../feature/settings/src/jvmShared/kotlin/app/ailiaili/feature/settings/AppearanceGuide.kt) 和外观设置共用 AppSettings。明暗与壁纸取色独立保存，Nothing 配色暂时覆盖种子色。首次引导由 AppRoot 在用户接受说明后显示。最小宽度在主题根节点按当前窗口短边换算 LocalDensity，保留系统字体缩放。WindowForm 继续检查实际可用空间。预测性返回只预览普通路由，手势完成后才出栈，播放层独立处理返回。

设置分类在窄屏使用 `MochiTabRow`，宽屏使用 `MochiSidebarItem`。由 [SettingsWorkspace](../../feature/settings/src/jvmShared/kotlin/app/ailiaili/feature/settings/Settings.kt) 保存各分类的滚动位置和处理重复点按回顶。分组内的行直接交给 `MochiListSection` 或 `MochiListCard` 排版，让组件根据可见子项绘制分隔线并过渡高度。整行触发的选项使用 `MochiListRow` 和 `MochiDropdown`，带说明的选项也可以点标题打开。滑杆行使用 `MochiListSliderRow`，拖动时更新预览，松手、点按轨道、使用左右键或加减按钮时提交值。弹幕时间偏移在设置与播放器中共用以零为中心的 `MochiSlider`。

[MochiControls.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/MochiControls.kt) 封装按钮、滑块、计数和任务进度。按钮、工具提示和分隔线直接使用 Mochi 组件。色号编辑器的 HSV 滑杆通过 `MochiSlider` 的 Material 3 适配按指针的绝对位置取值。播放器进度条通过同一适配接入 `MochiSlider`，在滑块下绘制播放和缓冲区间。鼠标预览、章节和回跳标记共用 `StageTimelineInset`，拖动仅更新预览，松手提交一次跳转。设置开关和复选框取自 [Mochi 的 Material 3 模块](https://github.com/feice11/mochi-compose/tree/b3dd732df88efa3c50ee420a329669eb7a5c3c9f/mochi-material3)，上游来源和适配说明见[许可文件](../../core/designsystem/src/commonMain/composeResources/files/mochi-license.txt)。升级到包含这些控件的正式版时，核对拖动、读屏与禁用状态，避免同时保留两套实现。

Android 和桌面端共用 Mochi 的 Lucide 图标。`BiliTheme` 为组件提供 `MochiLucide.Provider`。在导航、分区和设置等数据中保存图标名，渲染时用 `stageIcon("star", filled = selected)` 获取矢量图。Android 系统通知需要原生资源，下载和开播提醒分别使用 [ic_mochi_download.xml](../../androidApp/src/main/res/drawable/ic_mochi_download.xml) 和 [ic_mochi_bell.xml](../../core/data/src/androidMain/res/drawable/ic_mochi_bell.xml)。升级 `mochi-icons` 时对照 Android 包中 `assets/mochi-icons/lucide.txt` 的 `download` 和 `bell` 路径核对这两个资源。

[PlaybackControls.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/PlaybackControls.kt) 封装视频上的按钮、状态图标、分段选择、列表行和容器。桌面顶栏直接用图标矢量生成阴影，避免手动描边。Android 横屏互动按钮通过 `MochiLucideIcon` 显示图标，空间不足时把计数放入读屏状态。上下栏共用横向安全区和边距，电量图标按全屏键的中心定位。播放键和静音键用 `MochiMorphIcon`，分集与合集切换用 `MochiSegmentedControl`。需要长按三连、右键菜单或悬停暂停过期计时的控件保留手势处理，使用 `mochiPressIndication` 和 `mochiFocusRing`。弹幕输入使用 `MochiTextField`，字数显示与输入框分开排版，避免窄屏单行编辑器变高。

[MochiFields.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/MochiFields.kt) 区分普通输入、带校验的表单和需要保留光标、选区及输入法组合文本的编辑器。页内查找用 `MochiSearchBar`，需要控制选区和输入法组合文本的全站搜索继续使用 `TextFieldValue`。标准页面顶栏使用 `MochiTitleBar`，左右操作区保留返回和全站搜索。视频卡片和列表行使用 `MochiSurface`，需要长按或右键菜单时让同一个交互源驱动按压、悬停和键盘焦点。

[BrowseLists.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/BrowseLists.kt) 让列表和网格共用 Mochi 的滚动和下拉刷新。用 `BiliRefreshBox` 包住当前列表，或给 `LoadBox` 传入 `onRefresh`。触摸下拉达到阈值时 `rememberMochiRefreshState` 发起刷新，`mochiRefreshHold` 在请求完成前留出指示器空间。列表与指示器共用同一个越界回弹效果。内容不足一屏时只转发未消费的垂直拖动。用 `refreshEnabled` 在多选、提交和分页请求期间禁用刷新。

### 组件速查

| 场景 | 组件与用法 |
| --- | --- |
| 主操作、次操作、文字操作 | `BiliPrimaryButton`、`BiliTonalButton`、`BiliTextButton` |
| 设置与传输状态 | `SettingsGroup`、`BiliSwitchRow`、`SettingsPicker`、`SettingsSlider`、`BiliTaskProgress`、`BiliBusyIndicator` |
| 表单与发送 | 设置编辑用 `BiliInput` 接入 `MochiTextField` 的清空、前缀和错误反馈。需要浮动标签或外部管理选区时用 `BiliFormField`，搜索用 `BiliSearchField`，紧凑发送操作用 `BiliSendButton`。 |
| 确认和表单 | 用 `AliStageDialog` 调用 `MochiDialog`。可空数据或布尔条件控制的弹层用 `StageOverlay` 或 `StageOverlayWhen` 保留内容，等组件完成退场后再移除。常规按钮用 `StageAction`，回调管理关闭时机。异步提交期间禁用重复操作。内容较多时用 `spacious` 和自定义操作区。 |
| 选择与操作菜单 | 菜单使用 `MochiMotions.ExpressiveDefault`。单选和简单操作用 `StageDropdown` 调用 `MochiDropdown` 或 `MochiIconDropdown`。有头像、分组或禁用项时，把 `AliStageMenu` 和触发按钮放在同一个 Box，使用 `MochiPopoverBox` 定位和 `MochiListRow` 渲染选项。 |
| 面板与图片 | `AliStageSheet` 使用自适应的 `MochiSheet`。用 `expanded` 控制开合，保留退出动画。面板会按键盘的实际遮挡高度缩小内容区，内部不要重复添加 `imePadding()`。全屏图片用窗口承载 `MochiLightbox`，图像层处理翻页和缩放。 |
| 菜单与提示 | `BiliMenuItem` 支持图标、选中和禁用状态。`BiliSnackbarHost` 用 `MochiToastHost` 显示提示，保留撤销操作与读屏提示。 |
| 刷新和进度 | `BiliRefreshBox` 用于下拉刷新。`BiliMeter` 显示观看比例等静态进度，传输任务用 `BiliTaskProgress`。 |
| 一组播放量、点赞数等指标 | `MetricFlow` 搭配 `MetricChip`。列表用紧凑尺寸，详情页头用常规尺寸，窄屏允许换行。 |
| 个人资料中的数字、卡片辅助信息 | 数字用 `MetricStat`，辅助信息用 `MetaRow`。 |
| 直播状态、画质、未读数 | `BiliBadge`。覆盖在缩略图上时使用 `Dark` 和 `Solid`。 |
| 筛选、建议操作 | `BiliFilterChip`、`BiliAssistChip` |
| 视频互动、发现页操作 | 按布局选 `BiliActionPill` 或 `BiliActionItem`。发现页头部用 `BiliHeaderAction`。 |
| 分组面板、分区标题、互斥选项 | `AliStagePanel`、`BiliSectionHeader`、`AliStageMenuOption` |
| 分段标签与内容区 | 文字标签用 `AliStageTabs`，自定义内容用 `AliLinkedTabs`，随选中项变化的区域用 `AliTabContent`。 |
| 首次加载、空内容、错误 | `LoadBox` 或对应的共享状态组件 |
| 已显示内容，下一页加载失败 | 用 `BiliPaginationFooter` 保留已有内容，重试失败的那一页。 |

<a id="interaction-and-navigation"></a>

### 标签切换与页面恢复

[Chrome.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/Chrome.kt) 在窄屏用 `MochiTabBar`，显式传入 `material = null`，颜色取自 Material 3 的表面和次色容器。把 `rememberMochiTabBarScrollBehavior` 的嵌套滚动连接挂在正文上。点击、拖动松手和重复点击当前项都要经由同一份频道索引映射，「更多」打开菜单，不直接跳转。紧凑侧栏使用 `MochiNavigationRail`，展开的侧栏保留分组标题与横排图文。

`AliStageTabs` 的下划线模式使用 `MochiTabRow`，并按可用宽度区分拖动切换和横向滚动。[LinkedTabs.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/LinkedTabs.kt) 中的 `AliLinkedTabs` 用于自定义内容、权重或无选中项的分段控件。

| 参数 | 使用场景 |
| --- | --- |
| `item`、`itemWeight` | 前者提供每项内容，后者控制权重，可让选中项变宽。 |
| `indicatorCorner` | 调整分段控件的指示条圆角。 |
| `selected = -1` | 当前没有选中项。 |
| `drag` | 标签组直接处理拖动时用 `Immediate`，需先保留滚动手势、长按后再拖动时用 `Hold`，位于横向滚动容器内时用 `None`。 |

- 用 `AliTabContent(target)` 只包住随标签变化的内容。它只保留一个内容实例。页面转场期间由外层导航负责入场，`rememberMochiNavSettled()` 确认转场结束后，切换标签才用 `mochiBlurReveal` 和 `MochiMotionTokens.Page` 播放内容动画。
- 在列布局中可用 `Modifier.weight(1f)` 留出内容空间。用可保存的状态容器管理各标签的滚动位置，在内容区内按标签设置 `SaveableStateProvider`。
- 独立内容切换用 `StageSwap`，显隐用 `StageReveal`，分别调用 `MochiBlurCrossfade` 和 `MochiBlurVisibility`。`StageLazyColumn` 与 `StageLazyRow` 用 `withMochiItemAnimation()` 绑定条目动画。多段内容先放进同一个行或列容器。网格项用 `stageGridItem()` 复用 `MochiLazyItemDefaults`，行内避免叠加 `animateItem`。
- `StageNavigation` 将页面栈交给 `MochiNavDisplay`。频道使用 Material 淡入穿透，普通详情、搜索和个人空间分别使用 X、Y 和 Z 轴转场。播放器在导航层外单独保活，只有前台播放器处理返回。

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
- 视频封面用 `BiliCoverSkeleton`。页面转场期间照常加载图片，转场结束时仍在加载的封面才显示骨架屏。图片加载成功或失败后保留原来的图片实例，淡出结束后停止请求动画帧。
- `VideoGrid` 按可用宽度、间距和内边距统一计算列宽。卡片按所在列的实际像素宽度切换头像和统计信息。单独使用 `VideoCard` 时由卡片测量自身宽度。
- [VideoThumbnails.kt](../../core/designsystem/src/jvmShared/kotlin/app/ailiaili/core/designsystem/VideoThumbnails.kt) 让可见卡片和预取任务使用相同的封面地址和解码尺寸。页面转场结束后沿滚动方向预取网格前方的 6–16 张公开缩略图，列表最多预取 6 张。全局最多同时预取 3 张。滚动时保留重叠的请求，取消已移出范围的排队任务。
- macOS 在首帧之后通过 [prepareDesktopControls](../../feature/settings/src/jvmMain/kotlin/app/ailiaili/feature/settings/DesktopControls.kt) 在后台预热设置页和弹层。离屏场景使用默认设置和空回调。新增控件时避免在该场景读写账号、请求网络或操作系统窗口。
- macOS 的 [DesktopOverlayLayers](../../core/designsystem/src/jvmMain/kotlin/app/ailiaili/core/designsystem/DesktopOverlayLayers.kt) 为每个窗口保留一个空绘制层，嵌套弹层独立创建。它依赖 Compose Desktop 的内部场景接口，升级 Compose 时需核对 `LocalComposeSceneContext` 和图层销毁顺序，并运行 `DesktopOverlayLayersTest`。Mac 启动参数中的 `SoftMaxHeapSize` 是 ZGC 控制堆占用的目标，播放或缓存需要更多内存时仍可扩容。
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
