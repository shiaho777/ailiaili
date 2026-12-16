# Release notes

[正式发行包 / Published builds](https://github.com/shiaho777/ailiaili/releases) · [中文说明](../../README.zh-CN.md) · [English](../../README.md)

[构建 146](#2026-12-16--构建-146) · [构建 145](#2026-12-15--构建-145) · [首次发布](#首次发布) · [早期开发记录](#早期开发记录)

## [v0.1.0](https://github.com/shiaho777/ailiaili/releases/tag/v0.1.0) · 2026-12-14

### 2026-12-16 · 构建 146

#### 播放、画质与直播

- 修复部分视频因单条地址失效或单个编码不受支持而丢失整个画质档位的问题。直播会尝试同一视频流的备用地址，并显示实际选中线路的画质。
- 点播优先使用标准 AAC 音轨，切换音轨时同步更新编码信息。分 P 失效时不再将原进度用于其他分 P。
- 修复直播快速切换画质时旧结果覆盖新选择的问题。断流后优先按上一次播放的画质重连。切集时取消旧的取流与画质列表请求。
- 切画质和重新取流保留同一分 P 的弹幕，关闭弹幕后暂停分段请求。直播连续断流最多自动重试三次，首帧出现并稳定播放十秒后恢复重试次数。
- 同一分 P 切换画质或重新取流时复用字幕、章节和预览图。直播弹幕分批刷新，减少高频消息引发的界面更新。
- 暂停、拖动进度条或没有弹幕时停止逐帧刷新弹幕。暂停时更改过滤条件会立即更新画面。
- 修复直播弹幕列表滚动后屏幕上的弹幕提前消失或重新出现的问题。后台定期保存播放位置，减少分 P 和历史列表的刷新次数。
- 播放进度和缓冲更新时减少控制栏重组，直播不再轮询点播进度。限制拖动预览图缓存，降低连续浏览长视频时的内存占用。

#### Android 与桌面播放

- Android 画中画跟随系统状态切换，小窗隐藏播放控件和详情。暂停或使用「听视频」时不会自动进入小窗。
- 恢复 Android 播放服务和系统媒体控制，换片时同步更新标题与作者。
- 桌面播放器减少高清视频帧的内存占用，修复多个解码器同时复制画面时可能出现的错行，丢弃数据不完整的帧。macOS 增加 VLC 硬件解码的播放缓冲，减少切换视频时的解码缓冲警告。
- 桌面回放复用分散的缓存片段，减少拖动进度条时的重复下载，并拒绝起始位置错误的分段响应。
- 播放期间切换频道后，可以连续返回播放器和原频道。桌面端切换画面尺寸或关闭播放器时，正在绘制的帧会在绘制结束后释放。

#### 下载、续传与导出

- 下载遇到临时网络错误时最多自动重试两次，暂停任务会中止重试。断网后可继续补齐缺失的字幕或弹幕，避免重复下载视频。
- 校验暂存轨道的文件长度和续传响应的版本标识，避免拼接不同版本的文件。离线缓存操作完成后释放对应的文件锁。
- 批量暂停下载只更新一次队列。续传前校验响应范围和长度，异常响应不会覆盖原文件。下载完成或失败后释放不用的文件锁。
- Android 导出未完成时保留应用内缓存，可在下载任务中重试导出或另选目录。
- 修复 Android 8–13 离线缓存路径处理及旧版系统的链接解码兼容问题。

#### 账号、观看进度与私信

- 退出登录时移除本机保存的当前账号，保留其他账号。保存、移除或切换失败时会提示重试。
- 在线、离线和番剧播放进度按账号和访客分别保存。升级时优先使用各账号续看卡片的进度，没有卡片的旧进度只归入首次升级时的当前账号或访客。切换账号后停止补报原账号的观看历史。
- 切换账号或退出登录时释放旧账号的页面和任务。搜索、个人空间和番剧详情合计保留最近 8 个页面的界面状态。
- 连续打开搜索、空间、私信等页面时，只保留最近离开的 8 个页面实例。私信草稿、发送中和发送失败的消息按账号保留，不随页面回收而丢失。
- 上传私信图片期间切换账号或退出登录会中止后续发送。表单、JSON 和文件上传请求使用一次性请求体，避免网络库自动重复提交。

#### 界面与导航

- 页面和标签切换时减少重复重组。首页、搜索、分区和关注列表接近末尾时减少重复加载。视频网格可同时展示同一视频的多个分 P 和重复条目。
- 修复导航恢复时标题中的换行、制表符等字符可能打乱页面和播放队列的问题，兼容旧版记录。Android 从下载通知打开后，恢复应用时不再重复打开下载页。系统回收进程后恢复播放页时，原先暂停的视频会保持暂停。
- 调整极窄窗口下的首次启动说明，减少标题和按钮换行。
- 复用公开封面和头像缩略图，减少重复下载。启动和统计存储用量时不再逐个扫描当前封面缓存目录。

#### 网络、存储与构建

- 取消页面数据请求时同步中止网络读取。退出播放和预览时及时解除监听，修复桌面端旧播放器退出后新播放器可能失去媒体键控制的问题。
- 启动时按需加载搜索历史、动态已读记录和网络客户端。切换代理时，普通请求与下载使用同一份代理配置。
- 命中短期缓存时跳过签名密钥请求。不同参数、来源页及账号的读取结果分开保存，实时请求不再等待其他请求的重试。
- 强制刷新会单独请求新数据。取消等待的请求不会再触发额外加载。设置备份写入失败时保留原偏好。
- 图片、字体和设置备份改为后台读取，单文件上限分别为 10、64 和 4 MiB。每个账号正在上传和发送失败的私信图片合计最多保留 20 MiB。
- 修复只指定文件名时写入配置可能失败的问题。桌面导出设置先写临时文件，写入成功后再替换目标文件。
- Android 共享模块迁移至 Kotlin 多平台 Android 插件，应用启用内置 Kotlin。升级 Coil 以匹配桌面渲染依赖，完善通知权限、下载前台服务与系统备份的版本兼容处理。

### 2026-12-15 · 构建 145

- Android 横竖屏播放控件的底部遮罩向画面中央淡出。横屏新增滚动标题和电量显示，可在播放器内点赞、查看评论、收藏和转发。
- Android 横屏时，弹幕输入条贴合键盘，可直接展开位置和颜色选项。全屏评论侧栏避开系统栏和屏幕挖孔，关闭按钮更容易点按。
- 窄屏或大字体下，左右滑动可查看放不下的标签、评论筛选项和互动按钮。
- 播放信息显示实时进度、按倍速估算的剩余时间、可用的缓冲数据和编码详情，支持复制摘要。

### 首次发布

首次提供 Android 正式签名 APK、Apple 芯片 Mac 的 DMG，以及 Windows x64 的 MSI 和 ZIP。Windows 包内置 Java 和 LibVLC，Mac 播放需安装相同架构的 VLC。

- 首次启动时显示简短的欢迎页，完整使用声明可按需打开。可在「设置 → 关于」重看，也可以在设置中搜索「首次启动说明」或「免责声明」。
- 首页支持继续观看、选片和片流目录，切换浏览方式时可以保留位置。
- 播放器新增时间笔记、字幕检索和描边弹幕，改进桌面端卡帧及连续跳转后的音频恢复。
- 收藏、历史、稍后再看和离线内容支持更细的查找与播放安排。动态、评论、消息和创作者空间也更新了导航和互动。
- 默认使用米白主题，设置可搜索，打开外部链接前可查看目标网站。
- 在设置中搜索「作者」或「shiaho」，可从「关于」打开 [shiaho 的哔哩哔哩主页](https://space.bilibili.com/2127032909)。

## 早期开发记录

以下保留开发期间的原始编号和变更说明。查找可下载的版本时，请以 [GitHub Releases](https://github.com/shiaho777/ailiaili/releases) 为准。

Earlier development milestones retain their original numbering. See [GitHub Releases](https://github.com/shiaho777/ailiaili/releases) for published builds.

### Changes during development

- Review the destination site and copy a link before opening it outside the app. If the browser cannot open it, the dialog stays available for retry.
- Use solid colors across dialogs, menus, loading covers, playback controls and preview artwork. Adjust custom theme colors with three labeled sliders or a hex value.

- Compare six interaction counts per 1,000 views in the video data panel. Refresh the figures without restarting playback and copy individual counts, the BV ID or the full summary.

- The comment composer blends into the discussion panel. Find emotes by name, preview the comment you’re replying to and expand the editor to insert the current playback time on the video page. Overlong comments now show a warning and keep the full draft.

- Browse the docked Feed directory alongside playback. Filter by duration, queue matches and return from comments without losing your search. Switch videos beside the play button, adjust Feed speed and seek using preview frames when space allows. The comment button shows the total alongside likes and updates when the discussion loads.
- Search and jump within the Feed directory, read comments alongside the video, and filter loaded discussions. Select videos from Feed or the grid into one queue. Review the order in a separate scrolling pane, batch add picks, undo edits and play from any row.

- Search Bilibili or find items on the current page from the Home search bar. Select the active channel again to return to the top without refreshing. Browse Continue Watching with arrows or a horizontal swipe and compare remaining time on aligned cards.

- Edit recent or trending searches before submitting, pin a query with its category and sort order, pause local search history for one visit or undo a batch deletion. The two lists scroll independently on wide screens. Refreshing the ranking keeps the previous list visible if the request fails.

- Review the balance after a coin contribution, create folders while saving a video, share a QR code with a custom start time, and choose download parts, danmaku and subtitles from the player.

- Compact the creator and action row, show exact video counts and per-part download status, and preview coin costs before confirming. Copy timed links and browse resources and chapter shortcuts from the description.

- Browse all returned recommendations with sorting, duration filters and search. Open reply threads inside the player, search loaded comments and replies, jump to timestamps and keep separate drafts for each recipient.

- Outline danmaku text in the player and settings preview. The translucent black background is off by default. Saved background preferences are preserved.

- Keep the upper player icons readable on bright scenes with a fine outline on each icon. A uniform shade behind the bottom controls fades with them.

- Keep separate search and scroll positions across creator profile tabs. Resume videos from the profile, preview posts and collections, search public folders and play filtered results in order or on shuffle. Refresh the current view and retry failed pages without losing earlier results.

- Dismiss the previous timestamp with the playback bar. Show danmaku placement and color choices directly in the editor when space allows.

- Keep playback controls in place while adjusting volume. Add a two-column tools menu, speed presets with fine adjustment and remaining time, and a shortcut to danmaku settings. Keep drafts when the composer closes, skip redundant stream reloads and preserve pause when changing video or audio quality.

- Replace the boxed replay and error prompts with direct controls on the video. Show the next title and a countdown ring during autoplay, and place short playback notices above the controls.

- Show the volume percentage beside the speaker on wide desktop players. Limit large scroll events to one 5% volume step and filter rapid trackpad events.
- Fix silent playback at low volume on macOS. Realign split tracks on resume after paused seeks and retry missing audio even when the first audio buffer never arrived.

- Show brief play and pause symbols without a backdrop. After a large seek, select the previous timestamp above the timeline to return. Keep the buffering indicator separate from playback feedback and reopen desktop video if the clock stalls after seeking while paused.

- Load VLC dependencies in order on macOS and show initialization failures with a retry action. Recover stalled desktop video at the current position when the clock advances without new frames.

- Combine local search and content rules in Home’s Find panel. Preview the number of matches before applying global rules. Remove the paste-link shortcut from Home and Feed.
- Open Messages directly from the sidebar or bottom bar. The unread badge stays visible when the sidebar is collapsed. The inbox switches to two panes when there is space for a conversation.
- Browse replies, mentions and likes in Messages. Start conversations by UID or profile link, filter drafts, search chat history and open shared videos. Read receipts wait for the conversation to be focused at the newest message.
- Use theater mode on desktop and open comments or searchable video parts alongside playback. Jump by timestamp, offset or percentage, preview the remaining time at the current speed and return after a large seek. The timeline follows the pointer and marks saved notes.
- Move danmaku, quality, speed and subtitle controls to the bottom bar. Keep the upper center clear, reveal corner controls near the top edge and shorten the idle delay on desktop.

- Revisit recent Home recommendation batches, build a temporary queue across channels and switch between grid and Feed at the current video. Group unfinished parts by video and sort by time remaining. Find loaded videos and rooms, filter Popular by duration and jump to original rank ranges.
- Switch categories without leaving the feed. Mix pinned categories, keep the source labels and retry only failed categories. Search and sort loaded videos, filter by length or limit to one video per creator, then queue the results.
- Browse photos inline and open original posts from reposts. Search loaded comments and replies, isolate a thread, keep separate drafts for each recipient and resume reading when switching comment order.
- Fix missing comments on image posts and misdirected replies on reposts. Keep the original post visible while reading comments on wide screens, and retry failed pages without losing earlier replies.
- Browse Activity by creator, media type, local stars or unread status. Queue matching videos, undo bulk read changes and open new updates when ready.

- Browse History by viewing date, remaining time and notes. Search several terms together, inspect adjacent records without losing the search, resume the selected part or start over. Confirm cloud deletions and keep older pages accessible after removing records.
- Build a local travel playlist from saved videos, unfinished videos, Watch Later or pasted links. Fill a time budget using remaining runtime, queue only missing parts and play saved files in order with optional autoplay.
- Start downloads in Offline from video links or unfinished videos. Search long part lists, prioritize waiting tasks, browse saved videos alongside the queue, and use playback progress and file sizes to review a cleanup selection before deleting.
- Open Favorites directly with independently scrolling folder and video panes on wide screens and folder tabs on phones. Fill whole rows across request boundaries as the Favorites grid changes width. Keep per-folder positions, shuffle search results, play timed selections in either view and confirm removals. Show pinned folders first in the player and add search for longer folder lists.
- Mine now has independent scrolling panes on wide screens and a creator picker on narrow screens. Replace the shortcut grid with creator filtering. Group progress, notes and offline copies by video part, find videos with up to ten minutes remaining, and keep list positions when switching tabs or closing search. Keep pinned folders, download controls, timestamped note review and local access during account loading.
- Resume up to eight unfinished videos or parts on Home. Show time remaining and keep dismissed items out of the list until reopened.
- Save timestamped notes from online videos, jump back from the player and search saved notes in History. Search subtitle lines online and offline, with jumps adjusted for subtitle delay.
- Pin searches with their category and video order. Keep pins and notes local to each account.
- Plan Watch Later sessions around remaining runtime, playback speed and autoplay countdowns. Keep manual picks while refreshing suggestions and resume each selected part. Add videos by link after preview, pin locally, sort, review finished items for removal and send selections to the travel playlist.

- Show the destination and ask for confirmation before opening external links in Settings. The MiSans link opens Xiaomi’s font homepage.

- Organize Settings by task with a sidebar on wide screens, a scrolling tab bar on narrow screens and inline search. Jump directly to a control, including nested danmaku settings.
- Preview appearance modes, fonts and danmaku styling. Adjust subtitle size and position. Adjust seek steps and hold speed in Playback. Search shortcuts by action or key and filter to customized bindings.
- Validate the proxy and danmaku patterns before saving. Save each text setting independently so edits no longer cancel other pending changes.
- Show video and cover storage separately. Ask before clearing covers, signing out, importing settings or resetting shortcuts. Preview diagnostics before copying. Check backup settings before importing and select JSON backups with the Android file picker.

- Theme colors now tint pages, sidebars, cards and dialogs in light and dark modes. Choose Soft, Standard or Rich to adjust the background tint independently of selected controls.
- Choose Ivory, Pale Blue, Pale Green, Pale Pink or Smoky Purple from icon previews. Custom supports dragging, hex entry and Android system colors where available. Switching to a preset keeps the last custom color.
- Match the in-app icon to the theme and update the desktop window, tray, Mac Dock and supported Android Recents icons on save. Use the ivory icon for desktop packages and the Android launcher.
- Remove the in-app reduced-motion toggle.
- New installs and Restore defaults now use Ivory. Existing settings with an empty accent also use Ivory. Choose Pale Blue in Appearance to keep the previous look. Dark mode reverses the selection colors. The former mist-blue preset now falls back to the default palette.
- Collapse the sidebar, reach Favorites directly, and choose large or compact covers on wide Home screens. Narrow windows group library destinations and Settings under More.
- Open the menu beside a video title for quick actions. Search Watch Later directly and use Find settings to jump to a control.
- Keep the video, creator and actions together in wide landscape playback. Switch between recommendations, comments and collections without losing the reading position. Long collections open at the current episode.

- Hold either seek key for 2× playback by default and release to restore the previous speed. Use a short desktop presentation buffer while retaining network read-ahead for on-demand media.

- Preview videos by hovering over desktop grid covers. The preview includes pause, mute and a seek bar, and stops when the pointer leaves. Card and feed previews start with sound on and remember explicit mute changes.

- Filter lists by title and creator using inclusion keywords alongside existing block rules. Each field accepts alternatives. When both inclusion fields are filled, a video must match both.
- Align Home search and channels with the grid. Show the search shortcut on wide desktop windows and put secondary actions in the menu on narrow screens.

- Keep the playback queue beside the video on wide screens and open it in a bottom sheet on narrow screens. Selecting from the sidebar keeps it open.
- Use the same resume range for Home, series, and the player. Show the saved time on the episode button and start the next episode or replay from the beginning.
- Undo a dismissed Home resume card or a single Watch Later removal. Keep the original list order when undoing.
- Show the configured desktop key in playback tooltips and the clear-screen menu. Hide key hints for unbound actions.

- Resume a series from local viewing progress, open the next episode near the end, and jump within long seasons. Display episode titles and keep the playback queue chronological when the list is reversed.
- Keep followed series and film catalogs, pagination and scroll positions separate. Retain results on refresh failure and update the shelf after following or unfollowing a season.
- Search Watch Later by title, creator or BV ID. Use the filtered list for playback and synchronize its membership across the player and cards. Show available progress and use it to resume a known part when local progress is unavailable.
- Jump to a page in a favorite folder, retry a failed page in place, and keep blocked videos out of Play All queues.

- Keep search results, loaded pages, and scroll positions when revisiting a category or video sort order for the current keyword.
- Edit content filters from Home or a fully blocked list. Apply keyword changes, individual removals, or a blocklist import together. Match blocked creators by UID when both profiles supply one.
- Focus the comment composer when replying on videos, activity posts, and reply threads. Keep the next draft while sending, and restore the previous reaction if a like or dislike fails. Changing the order of loaded replies retains their pages.

- Open private conversations at the latest message and keep the reading position during refresh. Select and copy text, insert emoji at the cursor, and retry a failed emoji panel. The compact composer groups emoji and image actions.
- Keep download batch actions relevant to the selected filter. Show transferred bytes even when the total is unknown, and play the saved video directly while retrying missing subtitles or danmaku.
- Start the player transition immediately. Improve success and warning badge contrast in light and dark themes.

- Use the same keyboard focus marks on navigation, cards, settings rows and player controls. Remove redundant rings on feed actions and keep the long-press progress cue.
- Keep typing after clearing a search field. Live filters update as you type without a submit button. Following and follower lists show matching profiles with avatars and keep partial results visible while loading or retrying.
- Select videos once per row in history, favorites and Watch Later. Batch actions count visible selections, and history disables swipe-to-delete while editing.
- Keep account switching and removal on separate targets, identify the current account and confirm local removal. Clear the previous account’s profile details when switching.
- Remove the lingering focus ring after clicking player overlay buttons. Keyboard focus remains visible on buttons and sliders, and keeps the controls on screen.
- Show the actual volume while hovering and mark the current playback speed in its menu. Focused controls receive keyboard input first, and Space can pause or resume live playback.
- Switch to audio-only playback using the current queue item and part. Keep the video view until an audio stream starts.

- Keep activity feeds and unread markers separate for each account, and retry a failed activity page in place.
- Keep the next chat draft while sending. Retry failed text and image messages from the conversation.
- Restart completed offline videos from the beginning and share the video currently selected in the playback queue.
- Keep successful Watch Later removals when another removal fails, and clear both video and live history tabs together.
- Continue season searches while either catalog has more results. Retry missing offline subtitles and danmaku without downloading the video again.

- Open b23.tv share links from Home and Search. Show a retry option if resolution fails.
- Keep playback open after adding downloads and offer a View queue action in the confirmation.

- Label the Home view switch, keep channel names readable at larger font sizes, and group narrow-screen shortcuts beside search.
- Group danmaku appearance and timing controls in the player. Move audio-only listening into playback options and put expandable video tags below the introduction. On narrow screens, show elapsed and total time at the ends of the seek bar.
- Audio-only playback uses a static indicator when paused or buffering.

- Keep the loaded Home feeds and their scroll positions when switching channels.
- Fix desktop Settings search results for keyboard shortcuts.
- Expose the action name, count, and current state of player like, coin, and favorite controls to screen readers.
- Ask for Android notification access when using background downloads or enabling live alerts. A denied request leaves downloads available.

- Show each video's cover in the player's collection list.
- Keep desktop controls responsive when seeking or changing speed during buffering.
- Smooth the desktop playback speed transition to reduce audio dropouts when holding or releasing the fast-forward key.
- Open a user's profile from their name in the live chat list.
- Reveal the player volume slider on hover on desktop, and provide a separate expand button on touch and in narrow layouts. Use 5% steps for wheel and keyboard adjustments, and restore the selected volume when the desktop audio output is recreated.
- Load the next page of comments and replies automatically when you scroll to the bottom.
- Keep the desktop mini-player's play/pause icon and label in sync with playback.
- Restore the desktop player from its mini-player button or Escape even while the main window is hidden.
- Keep arrow-key seeks inside the playable range and recover desktop video when the seek lands before the picture resumes.
- Recover stalled desktop audio by reselecting the current track and, if needed, reopening the stream at the current position.
- Use desktop mouse side buttons to revisit pages and navigation tabs. Going back from a detail page returns to its parent first.
- Navigate backward and forward through the current app session’s videos, live streams, and downloads from the player.
- Reuse a bounded temporary desktop playback cache when seeking backward through previously loaded on-demand streams.
- Save available video chapters with downloads and reuse the same chapter controls during offline playback.
- Remember the last selected hold-to-boost rate across videos and app restarts, separately from regular playback speed.
- Open desktop playback in a draggable, resizable always-on-top window and restore the main player without restarting playback.
- Rebind, clear, or reset desktop player and page refresh shortcuts in Settings. Detect conflicts before saving a binding.
- Show watched progress and elapsed time on video history cards when available, and show viewing time in video and live history.
- Search uploads from a creator’s profile, or filter loaded posts, collections, series, and collection videos by keyword.
- Retry a failed desktop single-stream seek with separate audio and video streams at the requested position.
- Search loaded activity by title, text, or author, including the original content of reposts. Delete your own video and activity comments and replies after confirmation.

- Add temporary clear-screen mode and restore the last audible volume when unmuting. Filter download tasks by status, retry failed tasks in bulk, and jump from Settings search to individual controls.
- Keep Android downloads waiting when the device loses its default network, and resume queued tasks after connectivity returns.
- Show matching recent and trending queries as you type, allow deleting a single recent query, and preview the destination of pasted links. Give titles in Continue Watching more room on narrow screens by placing the play button over the cover.
- Add a dismissible Continue Watching card to Home and let the player copy links to the current part and timestamp. Open those links from Home or search.
- Let immersive feed navigation, search, and comments follow the app theme.
- Open Home in the grid by default. Give the optional immersive feed a single wide video stage with floating actions and separate previous and next controls.
- Keep video grid cards aligned by moving recommendation labels onto the cover and giving the author line a consistent height.
- Fix desktop videos resuming after repeated pause requests when switching windows.
- Expand navigation on wide windows and use the same selection treatment in the floating dock and section tabs. Simplify video cards and float the full-player controls directly over the video, with a single-row transport on wide stages.
- Default to the system appearance on new installs. Simplify navigation, tabs, and overlays with compact selection indicators.
- Redesign the full player with neutral dark overlays, a slim timeline, and fullscreen beside playback and volume controls. Move screenshots to the playback options menu.
- Add a persistent download queue with multi-part selection, pause, resume, retry, and separate video and audio progress. Keep previous offline files available until their replacement has been saved, and validate range responses before resuming.
- Show download speed and estimated time, and pause or resume all tasks from the queue. Keep active downloads running in the Android foreground service and optionally wait for an unmetered connection. Offer offline subtitles and danmaku per download.
- Name Android exports by video, part, and track. Keep existing files in the export folder when names collide. Open the original video from offline playback using the current part and position.
- Add searchable settings, a startup page preference, a default download quality, configurable seek steps, and a remembered cover or list view for favorites.
- Add playback information, a buffer indicator where the engine reports a buffered position, and an independent danmaku time offset for recorded video.
- Add fit, crop, and stretch modes and let users lock fullscreen controls against accidental taps, gestures, and shortcuts. Keep playback controls visible while a menu or playback dialog is open.

- Remove the press ripple from navigation, keep page backgrounds opaque during transitions, and use a short fade for tab switches.
- Keep search results visible when refreshing and retry the failed request in place. Dismiss the mobile keyboard when scrolling results.
- Preserve separate filters and scroll positions for video and live history. Search offline videos by title or BV ID, see their size and date, and confirm before deleting a download.
- Keep desktop double-click fullscreen independent of play and pause. Cancel an interactive seek when the drag ends outside the video and restore normal speed if a press-and-hold is interrupted.
- Open downloaded videos and separate audio tracks on desktop using file URLs accepted by VLC, including names with spaces or non-ASCII characters.

- Use Xiaomi's MiSans Regular for the interface and danmaku. Appearance settings offer the system font and imported fonts.

- Simplify surfaces and navigation, make the browsing grid cover-first, and use series artwork in the detail header. Give tab switches a short fade and detail routes a directional transition. Restore scroll position when returning to a Settings tab.

- Float the bottom navigation over the page and extend the portrait feed behind the dock. Keep the last item and playback controls reachable.

- Add rounded layered surfaces, sliding tab indicators, floating navigation, and focus and press feedback across the feed, player, search, detail pages, and dialogs. Match these surfaces to the current theme.

- Use the feed’s shared styling for creator spaces, activity and comment details, series, QR sign-in, dialogs, menus, and image previews. Open posts directly from creator spaces and jump to the comment composer from a post or reply.
- Extend the feed’s visual style to categories, settings, private messages, favorites, history, and their detail screens. Add category and folder search, unread filtering, and a list view for categories. Restore section tabs and filters after returning from detail pages.
- Unify the search, activity, profile, and full player with the feed’s navigation and controls. Reorganize search discovery, make followed creators easier to scan, and expose offline downloads while signed out. Keep the player’s introduction, comments, and collection tabs within reach while scrolling.
- Let video fill the portrait feed viewport with floating channel tabs, video actions, and a full-width seek bar. Add direct link copying and comment sorting, and compact the desktop feed header.
- Introduce an immersive home feed with vertical paging, muted autoplay, inline comments, and playback handoff. Keep grid browsing accessible from the feed header.
- Include the Java module required by VLC video rendering in packaged desktop builds.
- Add home shortcuts for links, history, and offline videos.
- Fix Android offline playback by opening local tracks with a file data source and reading playback state on the playback thread during cache cleanup.
- Keep searches scoped to the submitted keyword, wrap sorting controls on narrow screens, and retry failed pagination without discarding results. Keep the current home feed visible if a refresh fails.
- Use the ailiaili wordmark as the Android themed icon.
- Improve quality switching, seek recovery, and live danmaku connection fallback. Fix Android player initialization with the current Media3 load-control API.
- Add cancelable autoplay, in-player episode selection, chapter navigation, and adjustable hold-to-speed controls.
- Add full-folder favorites search and playback, paginated history search, series follows, and follow-list search.
- Add comment emoji, comment counts, an unread message badge, a video-only activity view, and blacklist import.

## 1.6.0（未发布）

### 播放

- 番剧/影视独立取流：选集携带 ep_id/aid 进入播放器，优先走 pgc/player/web/playurl（大会员/付费内容只有这条链路给源），失败自动回退 UGC bvid 取流；DASH 解析/CDN 选择/不可播档过滤与 UGC 同一套。
- 列表「播放全部」：收藏夹内容、稍后再看顶栏与空间合集页新增入口，整列表作为连播队列从第一条起播；播放器顶栏「队列 n/m」面板可跳选任意条目。
- 自动连播升级为三级：列表队列 > 同稿件分P > UGC 合集下一集（此前只覆盖分P）；番剧跨集连播随 PGC 链路生效。
- A-B 循环：顶栏「循环」菜单设 A/B 锚点，播到 B 自动回 A（400ms 判定粒度，seek 宽限防重复触发）；进度条上方琥珀色区间标记；换片自动清除；判定纯函数有单测。
- 弹幕不透明度（30–100%）与同屏上限（10–80 条）：设置页滑杆调节，文字与底衬整层一致变淡；密度在过滤后计数，调小即时生效不清屏。

### 桌面

- Windows 全局媒体键：播放/暂停、上一曲、下一曲、停止（RegisterHotKey + 专用消息泵线程，JNA 复用 vlcj 依赖树零新构件）；上一曲/下一曲按队列 > 分P > 合集导航；离开播放页注销不误触。macOS/Linux 不做（需 objc 桥接/D-Bus，窗口内快捷键仍可用）。

### 内容

- 历史页搜索与按日分组：本地关键词过滤（标题/UP 名，忽略大小写），列表按观看日分组（今天/昨天/日期，sticky 组头）；分组与搜索纯函数有单测。
- 评论区「只看UP」：本地过滤已加载页（接口 up 标记），与热门/时间排序并存，整页无 UP 评论时提示继续翻页。
- 关注直播看板补未开播主播：解析保留全部直播状态（此前丢弃未开播），直播中在前、未开播灰态芯片垫后。
- 开播提醒：应用运行期间每 90 秒轮询关注列表，已知未开播→直播中跳变发系统通知（桌面托盘气泡/安卓通知渠道）；首次快照不通知防启动轰炸；设置可关。官方预约场次接口无验证线索，不做服务端预约（诚实边界）。

### 工程

- 路由序列化升级 play3：携带 epId 与紧凑队列编码，旧 play/play2 格式兼容读取。
- 新增单测：A-B 回跳判定、历史分组/搜索、开播跳变判定、关注直播全状态解析；设置全字段往返测试补齐新字段。

## 1.5.0（未发布）

### 互动闭环

- 弹幕发送：播放器顶栏「发弹幕」输入条，滚动/顶部/底部类型与七色可选，最长 100 字；发送成功本地即时回显（并入弹幕列表，不被分段轮询冲掉）；错误码中文映射（等级不足/禁发/频繁等）。表单校验为模型层纯函数，有单测。
- 直播间发言：聊天列表下方发言框（最长 30 字），登录态校验，发送后聊天列表与滚动弹幕本地回显；csrf/csrf_token 双字段。
- 推荐「不感兴趣」：推荐卡长按/右键菜单新增，本地立即移除（带动画）；登录态下上报服务端负反馈（x/feed/dislike），网页与 App 推荐源均保留 goto/id 反馈字段。与本地关键词屏蔽互补。

### 播放

- 睡眠定时器：顶栏「定时」菜单，15/30/60/90 分钟与「播完当前」档；到点自动暂停，菜单显示剩余倒计时，可随时取消；页面级状态，离开播放页即失效。到点判定为纯函数，有单测。
- Android 画中画：播放中按 Home 自动进小窗继续播（登记播放状态钩子，非播放页不进 PiP）；小窗内收起全部控制栏，返回键不弹页；manifest 开启 supportsPictureInPicture。

### 数据与账号

- 多账号切换：我的页账号卡片新增切换菜单，最多保存 8 个账号（accounts.json，与 session.json 同规格原子落盘）；登录成功自动归档，昵称/头像随资料加载补齐；切换保留设备指纹（buvid/bNut），GET 缓存键含 uid 不串号；可删除槽位（删当前账号即退出登录）。
- Android 下载目录解锁：设置「下载保存位置」双端可点；安卓走系统 SAF 目录选择（持久授权），下载/断点/合流仍在应用缓存完成，成品自动复制到所选目录（DocumentFile 流式写入，失败不影响应用内缓存）。桌面行为不变。
- HTTP 代理设置：播放设置高级区新增代理地址输入（host:port 或 http://host:port，实时格式校验）；API/图片/下载/直播弹幕长连接统一生效，设置变化下一次请求即热切换（共享连接池不重建）；非法地址按直连兜底。视频流走系统播放器不受此代理影响（文案已注明）。地址解析为纯函数，有单测。

### 工程

- 新增单测：弹幕发送表单、直播发言表单、睡眠定时判定、代理地址解析、推荐负反馈字段解析、多账号存储（去重/上限/持久化/资料补齐）。
- 设置备份自动包含代理字段（编解码复用，全字段往返测试已补）。

## 1.4.1（未发布）

### 修复（对齐 BiliDesk v1.7.5）

- 修复播放器快捷键吞掉 Ctrl/Alt/Meta 组合键：Ctrl+C 复制恢复正常，不再误触字幕开关/全屏/弹幕开关。
- 收藏夹与稍后再看列表行右键菜单补「移出收藏 / 移出稍后再看」，失败自动回滚。
- 关闭「显示相关视频」后简介整段展开、不再显示折叠按钮；设置切换立即生效。

### 界面

- 置顶评论标记加图钉图标（主题色胶囊）。
- 动态页左栏 UP 列表接入全局平滑滚轮，与卡片墙手感一致。

## 1.4.0（未发布）

### 播放

- 安卓自适应缓冲：与桌面同一套 BufferPolicy 决策，弱网深预读抗抖动、快线浅预读省内存；直播单独收紧延迟档位。换片时生效，不影响播放中途。
- 播放/暂停中央图标浮现反馈（单击、双击、空格、控制栏按钮统一）；移动端双击左右区 ±10 秒改为侧边胶囊动画反馈。
- 播放器顶栏与控制栏淡入淡出，不再瞬间弹跳。
- 修复长视频片尾最后 1~2 秒无声：LibVLC 统一 `:demux=avformat`，完整读到 fMP4 最后一个分片。
- 修复播完后点进度条黑屏：已结束的媒体改为 `:start-time` 重建定位，重播按钮同路径。
- 清晰度菜单不再列出播不了的档位：桌面剔除杜比视界/HDR/8K；Android 按 MediaCodec 实测解码能力过滤，支持的机型不误杀。偏好不可播档自动降到最高可播档。
- 字幕（CC/AI）全链路：浮层渲染、默认关闭、语言记忆、C 键开关、Z/X ±0.2s 延迟微调；Android 与桌面同一套渲染。

### 下载与直播

- 离线缓存自动合流为单个 MP4：安卓用系统 MediaExtractor+MediaMuxer 无损合流（不重编码、零第三方依赖），可导出到任意播放器；合流失败保留双流回退；合流件正常播放 5 秒后自动清原始双流省一半空间。桌面保留双流（VLC 原生支持外挂音轨）。
- 直播主播卡完善：粉丝数、官方认证文案、页内关注/取关按钮（进直播间自动同步关注状态）。

### 内容

- 评论区独立详情页：点「查看 N 条回复」进楼中楼，完整回复分页、热门/时间页内切换不弹回、页内直接回复；导航栈恢复时自动反查根评论。
- 视频搜索排序：综合 / 最多播放 / 最新发布 / 最多弹幕，切换即重搜。
- 播放器截图：桌面从帧泵取现成帧存 PNG；安卓 PixelCopy 只抓视频表面（不带弹幕/控制栏叠层）存相册；控制栏相机按钮。
- 动态页升级为综合动态：图文（OPUS/专栏/绘画/纯文字/转发）+ 视频统一卡片流；新增动态详情页与完整评论区（热门/时间、楼中楼、发评回复、点赞）。
- 图片预览支持多图左右切换：触屏横滑、桌面箭头与 ←/→ 键；放大态先平移，缩回 1x 才翻页。
- 评论/简介/动态正文自动识别链接：URL 高亮可点走系统浏览器，BV 号直接进应用内播放器。
- 私信支持表情面板与本地图片发送；宽屏双栏微信式布局；收到的表情内联渲染、图片点开预览。
- 自定义界面字体：桌面可选系统字体，双端可导入 ttf/otf；全应用与弹幕跟随，坏字体自动拦截。

### 交互

- 长按点赞一键三连：两段式确认 + 进度环，松手即取消；点赞/投币/收藏逐项独立执行。
- 长按 → 方向键 3 倍速快进，松开恢复；短按仍快进 5 秒。触屏长按画面同步对齐 3 倍速。
- F5 刷新当前列表页（首页/动态/搜索/分区/历史/收藏/稍后再看/消息/空间/番剧）。
- 视频卡悬浮「稍后再看」按钮（桌面悬停显示），移动端长按/右键菜单同入口；列表行右键菜单覆盖全站。
- 设置新增「显示相关视频」开关，关闭后不请求也不展示。

### 性能与体验

- 滚轮平滑重写为临界阻尼两级滤波：S 形起步、无过冲、反向保留动量；嵌套滚动到边界自动放行外层，不再吞滚轮。
- 封面磁盘缓存 256MB 硬上限（LRU 自动淘汰）+ 内存缓存 64MB；启动自动修剪遗留缓存；手动清理同时清运行中句柄。
- 封面加载占位改为微光骨架扫过动画，替代死灰块；仅加载中绘制，完成即零开销，不加布局层。
- 深浅色/主题色切换改为 240ms 纯颜色渐变，零快照零额外内存。
- 去掉最小化到托盘的气泡通知。

### 接口层

- GET 瞬时失败（网络异常/408/429/5xx）指数退避自动重试；业务错误与写操作绝不重试。
- 同 URL 并发请求单飞合并；WBI 密钥并发去重 + 20 小时主动刷新；buvid 就绪零开销。
- 三个网络引擎共享连接池与调度器，同域 TLS 握手复用。
- 低频只读接口短缓存（热搜/排行/章节+字幕轨/截图索引/表情包/字幕体），章节与字幕共用端点合并为一次请求；播放地址、动态、评论等实时接口不缓存。
- 私信设备号进程内稳定，降低风控特征漂移。

### 性能与架构

- 列表屏蔽过滤全面记忆化：滚动等无关重组不再对整页视频逐条重算；关键词分词改派生状态；空间页过滤属性一处计算多处共享。
- 标题清洗加快速路径（无标签/实体直接返回），正则提升为常量；图文动态解析正则不再逐条编译。
- 桌面帧泵行拷贝缓冲复用，非紧凑行距路径不再每帧分配数 MB 数组。
- 图片全面接 B 站 CDN 缩图：卡片/列表行/合集/收藏夹封面、全站头像（视频卡/评论/动态/空间/我的/消息/搜索用户/UP 筛选芯片）、动态九宫格、评论缩略图、直播看板封面、私信图片气泡，均按显示尺寸 2x 取服务端裁好的小图，流量与解码内存降一个量级；点开预览仍加载原图；GIF 与已带参数的 URL 不动。
- 弹幕关键词正则按原文缓存：长视频每 6 分钟追加弹幕段不再重复编译全部正则。
- 字幕轮询暂停降频：位置未变不做二分查找，暂停时 100ms→500ms，长暂停几乎零开销。
- 播放器巨型文件按职责拆分：评论区组件独立成 PlayerComments.kt（纯移动零逻辑改动，逐行比对校验）。
- 记录模块分层、依赖方向、源集约定与关键机制决策。

### 工程

- 新增单测：画质可播性收敛、滚轮滤波收敛/无过冲/反向、链接扫描、图文动态解析、字幕定位、接口重试/单飞/缓存策略。

## 1.3.0

### 播放

- 720P 及以下优先走 durl 合流单流，改善桌面 VLC 拖动进度条跳回开头 / 卡死的问题；1080P 及以上仍走 DASH。
- 新增自动 / 手动网络缓冲策略：自动档按 CDN 实测带宽挑选预读深度，弱网更深、快线更省内存。
- 同一条 CDN 线路短时间内反复卡顿时，后续视频自动加深预读。
- 桌面端新增长视频 seek 看门狗：超时重发 seek，必要时用 `:start-time` 重建 Media。
- 播放中途卡顿会显示「正在缓冲…」，不再对着冻住的画面干等。

### 网络与登录态

- 游客 UA 从 Chrome/126 升到 Chrome/131，修复未登录时打不开视频详情的问题。
- 游客搜索增加风控降级链：签名端点 → 裸端点 → 换 buvid 重试，修复搜索直接提示风控拦截。
- 免登录 1080P 的设备指纹改为进程内固定，避免长驻进程被判定为设备特征不稳定。

### 评论

- 评论支持图片，点击可看大图。
- 评论支持 B 站自定义表情内联显示。
- 评论正文里的 `@昵称` 高亮显示。
- 评论正文支持拖选复制。
- 评论输入框可展开写长评。

### 动态

- 动态页新增「关注直播」看板：关注的主播正在直播时直接列出，点一下进直播间。

### 界面

- 图片预览升级：双指 / 滚轮缩放、拖动平移、双击在 1x / 2x 之间切换。
- 视频卡封面支持长按（移动端）或右键（桌面端）预览大图。

### 工程

- 版本号 1.3.0。
- 新增评论、durl、关注直播、缓冲策略、seek 看门狗、@ 提及等单元测试。
