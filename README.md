<div align="center">
  <h1>ailiaili</h1>
  <img src="core/designsystem/src/commonMain/composeResources/drawable/app_icon.png" width="96" height="96" alt="The ailiaili wordmark over a mist-blue television on a cool white background">
  <p><a href="https://github.com/shiaho777/ailiaili/actions/workflows/ci.yml"><img src="https://github.com/shiaho777/ailiaili/actions/workflows/ci.yml/badge.svg?branch=main" alt="Build and test status for main"></a></p>
  <p>An unofficial Bilibili client for Android, Windows, macOS, and Linux.</p>
  <p><a href="#download">Download</a> · <a href="https://github.com/shiaho777/ailiaili/issues">Report a problem</a> · <a href="README.zh-CN.md">简体中文</a></p>
</div>

## Supported platforms

| Platform | Runtime and installation |
| --- | --- |
| Android | Android 8.0 (API 26) or later. Uses Media3. A debug APK is available from CI. |
| Windows | Build an MSI on Windows. |
| macOS | Build a DMG on macOS. |
| Linux | Build a DEB on Linux. |

Desktop builds use LibVLC. Install VLC for the same architecture as the app.

## Screenshots

<p align="center">
  <img src="static/screenshot/home.jpg" width="440" alt="Wide home layout with expanded navigation and a grid of video cards">
  <img src="static/screenshot/player.jpg" width="440" alt="Wide player layout showing video, floating playback controls, and details">
</p>

## Features

- Home opens in the video grid. Switching between Recommended, Popular, Rankings, and Live keeps each feed and its place during the session. Select Feed to open immersive playback. The top-right menu contains Paste link and Offline cache. On narrow screens it also offers Watch history, Refresh, and content filters. Navigation, search, and comments follow the app theme while playback actions overlay the video. On desktop, hover over a video cover to play it in place. Use the controls to pause, mute, or seek. Moving the pointer away stops the preview. Card and feed previews start with sound on and share your mute preference. Swipe on mobile or use the mouse wheel and arrow keys on desktop. Select Grid to return, or press Escape on desktop.
- Search, activity, your profile, and the full player share the feed’s navigation and controls. The bottom navigation and Settings tabs float over the content. Settings remembers each tab’s scroll position. Browse mode gives video covers more room, and reduced motion applies to page transitions. Offline downloads are accessible from your profile while signed out.
- The light theme uses cool white surfaces. The dark theme takes its neutral gray layers and pale blue accent from Chromium’s base palette. Blue marks primary actions, selection, and progress. Choose and preview a custom accent in Appearance settings. New installs follow the system appearance. A compact dock floats on phones, and wide windows use an expanded sidebar. Full-player controls float over the video, with a single-row transport on wide stages and a separate seek bar on narrow stages. Move the mouse on desktop or tap the video on mobile to reveal them.
- Filter the category directory, choose covers or a list in each category, and filter private messages to unread. History and favorites are accessible from your profile. Video history shows watched progress when available. Video and live history show when you watched and remember their own filters and scroll positions.
- Search a creator’s uploads from their profile, or filter loaded activity, collections, and collection videos. Open individual posts and switch between popular and recent comments. Series details show the resume time or the next episode. In the player, open the queue alongside the video on wide screens or as a bottom sheet on narrow screens. Reverse the displayed order or jump by range in series with more than 30 episodes. Switch between video, live, series, and user search results or change the video sort order. Each view keeps its results and scroll position for the current query.
- Filter loaded activity by title, text, or author. Scroll to the bottom of comments or replies to load the next page. Select Reply to focus the composer. Use Ctrl+Enter or Command+Enter to send. Sign in to delete your own comments and replies on videos and activity posts.
- Search suggests matching recent and trending queries as you type, and lets you remove recent searches individually. Paste a Bilibili link into the search field to see what it opens, including the part and timestamp when available. Open a b23.tv short link or pasted share message from Search or the Home paste menu.
- Watch videos and live streams with danmaku. Select a name in the live chat list to open that user's profile. Use subtitles, quality and speed controls, resume playback, and optionally skip sponsored segments with SponsorBlock.
- In More playback options, open Danmaku settings to adjust the text background, coverage, opacity, and on-demand timing. On-demand videos also offer audio-only listening in this menu.
- Temporarily clear on-screen danmaku from the player menu while keeping subtitles. Hover over the desktop volume control to reveal its slider, or use the adjacent expand button on touch and in narrow players. Click the speaker to mute or restore the last audible level. The desktop wheel and Up/Down keys adjust volume in 5% steps.
- Pick up the last unfinished online video from the Home recommendations, or dismiss the card while keeping its saved position. Use Undo to restore a dismissed card or a single video removed from Watch Later. In the player options, copy a link to the current part and timestamp. Paste it into search or use the Home link shortcut to open it.
- Sign in by QR code to access history, favorites, Watch Later, messages, and account interactions. Favorites remember your cover or list view. Select the page number to jump to a page. Search Watch Later by title, creator, or BV ID and play the matching visible videos.
- Add individual parts or whole multi-part videos to the download queue. Playback stays open after queuing. Select **View queue** in the confirmation to see the tasks. Pause, resume, or retry tasks from **Profile → Offline cache → Download tasks**. Android requests notification access when you first use background downloads or enable live alerts. Allow notifications to view progress and pause tasks from the notification. Downloads still work if you decline. You can also restrict them to unmetered networks. Resume unfinished tasks after restarting the app. Find completed videos by title or BV ID.
- Downloads save available video chapters for offline playback in the app. You can also save subtitles and danmaku. Fit, crop, or stretch the picture in the full player, and lock the fullscreen controls to avoid accidental input.
- Tap Left or Right to seek. Hold either key to play at 2× by default and release it to restore the regular speed. The player remembers the boost speed you choose.
- Use the player’s previous and next buttons to revisit videos, live streams, and downloads played in the current app session. The default desktop shortcuts are Alt+Left and Alt+Right. Hover over playback controls to see their current key bindings.
- The desktop player temporarily caches data it has read from on-demand streams so it can reuse those bytes when you seek backward.
- Desktop playback can recover stalled audio on videos with a separate audio track. Use mouse side buttons to go back and forward through pages and navigation tabs.
- Search settings by name or keyword. Choose a startup page, seek step, danmaku timing, and default download quality. Customize the theme. Open content filters from Home. Use inclusion keywords to show matching titles or creators, and block keywords, individual titles, or creators. You can also import your Bilibili blocklist. Select Apply to save both groups. Block rules take precedence. The interface and danmaku use MiSans by default, with system and imported fonts available in General settings. Desktop users can rebind the player and page refresh keys in Settings → Shortcuts, use the system tray where available, and choose a custom cache directory.
- On desktop, select the mini-player button or press P to keep the current video in a draggable, always-on-top window. Press Escape to restore the player.
- Filter download tasks by status and retry failed downloads together. Settings search can jump directly to options such as seek step, subtitle size, and download folder.

<details>
<summary>Playback and platform notes</summary>

- Stream quality and subtitles depend on the video, account, and device. Bilibili often limits AI subtitles to signed-in users.
- Android can merge compatible offline tracks into an MP4. Its custom download directory in development builds is used for export, with a separate copy kept in the app cache. Desktop downloads retain separate audio and video tracks.
- Global media keys are Windows-only in development builds. In-app shortcuts also work on macOS and Linux.
- The sleep timer runs while the player page is open. Live notifications require the app to be running. The in-app proxy covers API, image, download, and live danmaku requests. Media streams use the playback engine's own connection.

</details>

See the [release notes draft](static/doc/release-notes.md) for changes still in development.

## Download

There are currently no release installers on [GitHub Releases](https://github.com/shiaho777/ailiaili/releases).

- **Android preview.** Sign in to GitHub, open a recent successful run for `main` in [GitHub Actions](https://github.com/shiaho777/ailiaili/actions/workflows/ci.yml?query=branch%3Amain), and download `android-debug-apk` under **Artifacts**. After extracting the archive, find the APK in the Android build’s `debug` folder. The archive root includes `SHA256SUMS`. A CI preview may be older than this checkout. CI keeps artifacts for 14 days. This build uses a debug signing key.
- **Desktop or expired artifacts.** Build from source using the commands below. Package desktop installers on the target operating system.

## Build from source

Use JDK 21 to run Gradle, matching CI. Desktop builds also need a JDK 17 available to Gradle's toolchain and a local VLC installation for playback. For Android, configure the SDK path and install SDK Platform 37.0 and Build Tools 37.0.0.

On a fresh build, Gradle fetches MiSans Regular from Xiaomi and verifies its SHA-256 digest.

```sh
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:run
./gradlew :desktopApp:packageDistributionForCurrentOS
```

The debug APK is in the `debug` subfolder of `androidApp/build/outputs/apk/`. Desktop packages are under `desktopApp/build/compose/binaries/`. On Windows, use `gradlew.bat`.

## Contribute and get help

Check the [issue tracker](https://github.com/shiaho777/ailiaili/issues) for existing reports. Include the app version, platform, and reproduction steps. In **Settings → About** (设置 → 关于), you can copy the version and optionally copy diagnostics for playback or network issues. Review diagnostics, logs, and screenshots for private information before posting.

For changes, use an existing issue when one covers the work, open a pull request against `main`, and include the checks you ran. A PR that fixes an issue can use `Fixes #123` to close it on merge. The [development guide](static/doc/development.md) covers the code layout and shared conventions. [CI](.github/workflows/ci.yml) defines JVM tests, desktop compilation, and the Android debug build.

Use `./gradlew verifyJvm` to run the same JVM tests and desktop compilation as CI.

## License and credits

Source code is licensed under [GPL-3.0](LICENSE). ailiaili is an unofficial, noncommercial project independent of Bilibili. Bilibili content and trademarks remain with their respective owners.

MiSans is provided by Xiaomi under the [MiSans Font License Agreement](https://hyperos.mi.com/font/en/download/).

Thanks to [BiliDesk](https://github.com/ABING1111/BiliDesk), Kotlin, Compose Multiplatform, Media3, LibVLC, OkHttp, Coil, and the contributors to these projects.
