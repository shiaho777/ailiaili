# Development guide

[Project home](../../README.md) · [Build from source](../../README.en.md#build-from-source) · [Verification](#verification) · [Contributing](../../README.en.md#contribute-and-get-help)

## Code layout

| Module | Responsibility |
| --- | --- |
| `androidApp`, `desktopApp` | Platform entry points, application setup, and packaging. |
| `app` | Shared application shell, navigation, theme assembly, and update prompts. |
| `feature:*` | Screen state, UI, and interactions. |
| `core:designsystem` | Shared Compose components, theming, page refresh, filters, and input behavior. |
| `core:data` | `AppGraph`, `BiliRepository`, session and settings storage, and offline downloads. |
| `core:network` | Bilibili API calls and decoding, request policy, and CDN selection. |
| `core:model` | Shared data models and pure rules for playback, links, and display. |
| `core:player` | Playback and buffer policy, implemented by Media3 on Android and LibVLC on desktop. |

Put shared JVM UI and behavior in `jvmShared`. Keep platform implementations in `androidMain` and `jvmMain`, and pure JVM tests in `jvmTest`. Add platform capabilities behind the existing `expect`/`actual` contracts. Keep `core:network` independent of `core:data` and keep imports from feature modules out of core.

## Playback and network

### Playback engines and timing

- Keep buffer policy in `BufferPolicy`. Desktop uses the configured duration to prebuffer on-demand HTTP tracks in the local replay cache and gives VLC a short presentation buffer. Live and direct network streams use VLC's `:network-caching`. Android applies buffer changes when Media3 next prepares media and shares the allocator across configurations.
- On desktop, separate audio tracks need a temporary timestamp adjustment during rate changes. Ease the adjustment back to zero once the rate settles. A new rate request takes over from the current adjustment.
- Publish desktop frames from the VLC callback through `FramePump`. The Compose renderer draws published images. Keep images open while the UI can still draw them.
- Preserve seek confirmation before storing progress or advancing the queue. Desktop checks that the timestamp is within 1.5 seconds of the target and waits for a fresh frame during active video playback. It can retry or reopen at the target if playback stalls. Treat a premature end as a recovery case.
- Render Bilibili JSON subtitles and danmaku through the shared Compose overlays. Read their timing from the playback clock. Keep per-frame danmaku movement in drawing so it avoids whole-screen recomposition.

### Requests and playback screens

- Reuse `BiliRepository` in screens and the existing request policies in `BiliClient`. Use request coalescing and short caches for eligible reads. Keep writes out of automatic retry policies and keep playback URLs out of read caches. Keep account-dependent cache entries scoped to the account.
- Home previews share `PlayerEngine` across platforms. Keep one active preview for the settled page, release it when leaving the feed, and let the full player own platform media controls. Keep playback URLs in the existing repository flow.
- Keep playback state and gestures in `Player.kt`, transport controls in `PlayerTransport.kt`, and comment UI in `PlayerComments.kt`. Subtitle and danmaku overlays have their own files.

### Offline downloads

- Run offline work through `DownloadQueue` so leaving a page does not cancel the task. Identify each task by BV ID and CID. Stage tracks before publishing cache metadata, and validate resumed HTTP ranges before appending bytes.
- Route Android network changes and notification actions through the shared queue. Start the download foreground service from the visible activity. Store offline subtitles and danmaku alongside the completed media and read them through the same playback overlays as online content.

## Shared screens and components

| Need | Use |
| --- | --- |
| A row of statistics | `MetricFlow` and `MetricChip`, with compact chips in lists and regular chips in detail headers. |
| A numeric profile counter | `MetricStat`. |
| Secondary information on a card | `MetaRow`. |
| A short status such as Live, quality, or unread count | `BiliBadge`. Use `Dark` and `Solid` over thumbnails. |
| A filter or suggested action | `BiliFilterChip` or `BiliAssistChip`. |
| A media interaction | `BiliActionPill` or `BiliActionItem`, depending on the screen. |
| A grouped surface or section title | `AliStagePanel` or `BiliSectionHeader`. |
| A segmented tab group with a linked pill | `AliLinkedTabs`. Never draw a second pill or segment layout. |
| Content that changes with the selected tab | `AliTabContent` around the part of the screen that depends on the tab target. |
| Loading, empty, and error states | `LoadBox` or the shared state components. |

Use `BiliPaginationFooter` for list pagination that can fail after content is visible. Retain the loaded items and retry the same page. Keep the search field draft separate from the submitted query used for pagination and refresh.

### Interaction and navigation

- For custom clickable, selectable and toggleable controls, pass the same interaction source to the control and `aliControlFeedback`. Use the leading focus mark on rows. Over video, keep pointer feedback on the glyph and use the playback accent for keyboard focus. Use `AliStageMenuOption` for mutually exclusive choices.
- Give `BiliSearchField` an `onSearch` callback when submitting a query performs an action. Pass `null` for live filters. In a batch-edit list, pass the row’s `checked` value to `VideoListRow` so the row owns the checkbox action.
- Use the shared Ali stage header, tabs, and seek bar for the feed, search, activity, profile, and player. Keep playback state outside the shared controls.
- Build every segmented tab group on `AliLinkedTabs` in `LinkedTabs.kt`. It measures its own items, springs the pill between them, blurs the pill by its travel, and owns selection, press scale, haptics, and keyboard focus. Pass `item` for the row content, `itemWeight` when the active item should grow, `underline` and `indicatorCorner` for text tabs, and `selected = -1` when nothing is selected. Choose the drag mode with `drag`: `Immediate` when the group owns the gesture, `Hold` when a long press must not steal scrolling, and `None` when the group sits inside a horizontal scroller. The bottom channel ruler and `AliStageTabs` are both thin configurations of it.
- Wrap the part of a screen that changes with the tab in `AliTabContent(target)`. It keeps a single instance of the content and only re-targets it, so switching never composes the outgoing and incoming page together, and it replays a blur and spring settle on each target change. Pages that load on first composition stay correct because nothing is duplicated. Give it the space the content needs, such as `Modifier.weight(1f)` in a column, and keep per-tab scroll state in a `SaveableStateProvider` inside it.
- Use `AliMaterial` for panels, navigation, popups, and playback controls. Reserve shadows for floating elements and use the ambient background on page canvases. Use `BiliHeaderAction` for discovery controls. Use solid fills for surfaces, overlays and vector assets. Cache size-dependent markers in the draw phase. The `verifyFlatUi` check runs with `verifyJvm`. Keep scrolling lists and video chrome free of backdrop blur and frame snapshots.
- Use `aliScreenTransition` for tab and route changes and give each animated page an opaque background. Keep tab scroll state in a saveable state holder. Use shared press feedback on navigation and preserve keyboard focus indicators.

### Layout, images and links

- Use `MetricTone` for semantic colors and `LocalWindowForm` for window-width behavior. Let `MetricFlow` wrap on narrow screens.
- Use `cdnThumb` for thumbnails and avatars. Use the original image for full-size previews. Keep filtering in shared derived state where available.
- Route browser destinations through `ExternalLinkDialog` or `rememberExternalLinkOpener`. Preserve internal navigation for supported app destinations.
- Register F5 with `RegisterPageRefresh` from the composed screen. Navigation can retain the screen's ViewModel after the screen has left composition.
- Reserve press animation for interactive elements. Keep loading animations scoped to loading states. Check list scrolling on the affected platform when changing shared layout or input code.

## Verification

See the [build requirements](../../README.en.md#build-from-source) and [CI workflow](../../.github/workflows/ci.yml).

| Check | Command |
| --- | --- |
| Local documentation links and headings | `python3 .github/scripts/check_docs.py` |
| Shared JVM tests, desktop compilation and solid UI fills | `./gradlew verifyJvm` |
| Android debug APK | `./gradlew :androidApp:assembleDebug` |
| Android lint | `./gradlew :androidApp:lintDebug` |
| Run the desktop app | `./gradlew :desktopApp:run` |

For changes to playback, platform APIs or interactions, run the affected app and exercise the changed behavior. In the [pull request](../../.github/pull_request_template.md), list the commands you ran and the platforms or devices you checked.
