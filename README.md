<div align="center">
  <h1>ailiaili</h1>
  <img src="core/designsystem/src/commonMain/composeResources/drawable/app_icon.png" width="96" height="96" alt="A dark ailiaili wordmark over a TV on an ivory background">
  <p><a href="https://github.com/shiaho777/ailiaili/actions/workflows/ci.yml"><img src="https://github.com/shiaho777/ailiaili/actions/workflows/ci.yml/badge.svg?branch=main" alt="Build and test status for main"></a></p>
  <p>An unofficial Bilibili client for Android, Windows, macOS, and Linux.</p>
  <p><a href="#download">Download</a> · <a href="https://github.com/shiaho777/ailiaili/issues">Report a problem</a> · <a href="README.zh-CN.md">简体中文</a></p>
</div>

## Supported platforms

| Platform | Runtime and installation |
| --- | --- |
| Android | Android 8.0 (API 26) or later. Uses Media3. Download the signed APK from GitHub Releases. |
| Windows | Use the x64 MSI or ZIP with bundled Java and LibVLC. |
| macOS | Download the Apple silicon DMG or build on your Mac. |
| Linux | Build a DEB on Linux. |

On macOS and Linux, or when running from source, install VLC for the same architecture as the app.
If the playback clock advances while the picture stays frozen, the desktop player tries software decoding at the current position. If the player cannot start, check the VLC message on the video and retry.

## Screenshots

<p align="center">
  <img src="static/screenshot/home.jpg" width="440" alt="Wide home layout with expanded navigation and a grid of video cards">
  <img src="static/screenshot/player.jpg" width="440" alt="Wide player layout showing video, floating playback controls, and details">
</p>

## Features

- On first launch, read the introduction and open the full statement before choosing whether to continue. Revisit both under Settings → About → 首次启动说明.
- Home opens in the video grid. Switching between Recommended, Popular, Rankings, and Live keeps each feed and its place during the session. Select Feed to open immersive playback. Wide windows offer a choice of large or compact covers. Home remembers the layout. Use the menu beside a video title for Watch Later and filtering. Navigation, search and comments follow the app theme. On desktop, Feed controls sit below the video. On desktop, hover over a video cover to play it in place. Use the controls to pause, mute, or seek. Moving the pointer away stops the preview. Card and feed previews start with sound on and share your mute preference. Swipe on mobile or use the mouse wheel and arrow keys on desktop. Select Grid to return, or press Escape on desktop.
- The sidebar gives direct access to Watch Later, History, Offline and Favorites. Use the menu button to collapse it on wide screens. On phones, these destinations and Settings are under More in the bottom bar. Settings uses a category sidebar on wide screens and a horizontally scrollable category bar on smaller screens. Each category keeps its scroll position.
- Type in the Settings header to search. Enter opens the first result and Esc returns to the previous category. Adjust subtitle size and position and preview danmaku styling in Subtitles and Danmaku. Edit the HTTP proxy and User-Agent separately under Network. Select Save to apply changes to either field or to the danmaku blocklist.
- Downloads and Storage shows space used by saved videos and cached covers separately. Public Bilibili thumbnails can be reused for up to 24 hours. The disk cache is limited to 256 MiB. Clearing it keeps offline videos. Choose a JSON settings backup to preview the startup page, playback quality, download quality and proxy status before importing. Android also offers the last backup exported on the device. On desktop, search shortcuts by action or key and filter to show only customized bindings.
- Before opening an external page, review the source, destination site and full address. Copy the link, cancel to stay in the app or confirm to open it with your system.
- In Settings → Appearance, choose Ivory, Pale Blue, Pale Green, Pale Pink or Smoky Purple and adjust the background tint to Soft, Standard or Rich. Pages, sidebars, cards and dialogs follow the theme in both light and dark modes. Open Custom to adjust hue, saturation and brightness or enter a hex code, preview both modes and select Apply to save. Switching to a preset keeps the last custom color. On supported Android devices, Custom also offers the system palette. New installs use Ivory and follow the system appearance. Restore defaults returns the theme to Ivory with Standard tint.
- The in-app ailiaili icon previews the current theme. Saving it updates the desktop window, tray and Mac Dock icons. Android receives the new icon for use in Recents where supported. Finder and the Android launcher keep the default ivory icon.
- Move the mouse or tap the video to reveal the player. Click the elapsed time or press J on desktop to jump to a timestamp, a number of seconds, a relative offset such as +30 or -1:00, or a percentage. The dialog previews the remaining time at the current speed. After a jump of at least ten seconds, select the timestamp above the timeline to return to your previous position. The timestamp clears when the bottom bar hides.
- At the end of a video, select Replay in the center or use the playback button on the timeline to start over. When another video is queued, the countdown shows its title. You can play it immediately, cancel autoplay or replay the current video.
- Press T on desktop to fill the window with video. Use the player controls to open comments or select a part in theater mode or full screen. Longer part lists support search by number or title and show local progress. On wide screens the side panel sits beside the video.
- During desktop playback, move the pointer to reveal the bottom bar and move near the top edge for the corner buttons. Controls hide after about 1.2 seconds of inactivity. Click 弹 to toggle danmaku, or right-click or long-press it to open settings. Choose a position and color in the danmaku composer. Tap the swatch to reveal the palette in narrow windows. Press Enter to send or Esc to keep a draft for this video. On narrow screens, find additional actions under More playback options.
- For videos with separate audio tracks, playback starts with the highest-bitrate standard AAC track available. You can select other available tracks in the player.
- On Android devices that allow picture-in-picture, go Home while a video is playing to keep watching in a small window. Paused videos and audio-only playback stay out of picture-in-picture. If Android closes the app in the background, a paused video stays paused when you restore the player from Recents.
- In landscape on Android, tap the video to see the battery level and the title. Long titles scroll automatically. On regular online videos you can like, read comments, save to favorites, or share without leaving the player. Swipe in from an edge to reveal the system bars in fullscreen.
- On Android, the danmaku editor sits above the keyboard. Tap the swatch to change position and color, or close the editor to keep the draft. Swipe horizontally to reach additional filters and actions in fullscreen comments.
- Open **More playback options → Playback information** to see progress, remaining time at the current speed, codecs and buffered time when available. The copy button captures a summary without stream URLs or local paths.
- Open quality to see the active stream. The speed menu estimates the time left at the selected rate. Pick a preset or use the plus and minus buttons to adjust speed in 0.05× steps.
- Browse categories and videos in independently scrolling panes on wide screens. On phones, swipe through the category strip or open the directory with the grid icon. Find categories by name, common alias or ID. Pins are local to each account. Pin at least two categories to mix their videos in alternating order without duplicates.
- Search loaded category videos by title, creator or BV ID and filter by duration. Sort by upload date or views and optionally keep only the first video per creator in that order. Load more or play the results as a queue. Each category keeps its own filters and scroll position.
- Open Messages below Activity in the sidebar or from the bottom bar on narrow screens. The badge counts unread notifications and private messages. Read replies, mentions and likes in the app. System notices ask for confirmation before opening in a browser.
- Search conversations by name, UID, latest message or draft. Start a chat with a UID or profile link. Drafts stay in memory for the current account until the app closes. Each image can be up to 10 MiB. Uploading and failed images share a 20 MiB limit per account. Retry or remove failed images to free up space.
- Search loaded chat messages, load earlier history and open shared videos or posts. When reading older messages, use the new message prompt to return to the latest one. On desktop, press Ctrl+Enter or ⌘+Enter to send and Enter for a new line.
- In History, filter by viewing date or progress. Combine title, creator, BV ID and local note keywords with spaces. Calendar marks and counts reflect loaded matches. Each filtered search can fetch up to three more pages automatically. Continue manually to look further back. Video and live history keep separate filters and scroll positions.
- Select a record to resume, or use More to start over, see up to three neighboring records on either side or jump to a note for that part. Guests can resume recent videos on the device. Select all applies to loaded matches. Clearing all cloud history removes both video and live records and keeps local notes and downloads.
- Creator profiles keep each tab’s search, filters and scroll position. Resume a recent video from Home, search all uploads, or find a post, collection or public folder among loaded items. Filter videos by duration and play or shuffle the visible results. In a collection or another creator’s public folder, choose **Load all** to include later pages. Back closes search before returning to the list.
- Open individual posts and switch between popular and recent comments. Series details show the resume time or the next episode. For landscape videos in wide windows, the title and actions sit below the picture. Browse recommendations, comments or collections on the right. Open a collection at the current episode and use the position button to find it again. The queue opens beside the video on wide screens or as a bottom sheet on narrow screens. Reverse the displayed order or jump by range in series with more than 30 episodes. Switch between video, live, series, and user search results or change the video sort order. Each view keeps its results and scroll position for the current query.
- Activity has separate views for the timeline, videos, posts and live rooms. Pick a creator or star several to follow their updates together. Select the new posts prompt to bring in updates without losing your place while reading.
- Filter loaded activity by title, text or author, hide reposts and queue the matching videos. Opening an item marks it as read. Mark the filtered results as read in one step and select Undo to reverse it. Stars and the last 4,000 read markers stay on this device for each account.
- Activity details show the post and comments side by side on wide screens, with independent scrolling. On smaller screens, tap Comments below the post to jump to the discussion. Switch between popular and recent comments, refresh just the discussion, or expand and collapse replies.
- Use thumbnails to browse photos in Activity details. Closing the image viewer keeps the current photo selected. Open the original post directly from a repost.
- Search loaded comments and replies by author or text, or filter for the creator, images or threads with replies. Open a single thread and return to your reading position. While the detail page stays open, each reply target has a separate draft.
- Scroll to the bottom of comments or replies to load the next page. Select Reply to see an excerpt above the composer. Sign in to delete your own comments and replies on videos and activity posts.
- Select the smiley to find emotes by name. Expand the composer to see the character count or insert the current playback time on the video page. Drafts over 1,000 characters stay intact until you shorten them. On desktop, press Enter for a new line or Ctrl+Enter or Command+Enter to send.
- Select a recent or trending query to search, or use its diagonal arrow to edit it first. Pins remember the category and video sort order. Use Manage to remove selected searches and Undo to restore them. Turning off recording pauses local history for this visit. Submitted searches still go to Bilibili.
- In Search on desktop, press ⌘K or Ctrl+K to select the query. Use the arrow keys to select suggestions, Enter to open, Tab to complete a keyword and Esc to dismiss suggestions. Paste a Bilibili link into the search field to see what it opens, including the part and timestamp when available. Open a b23.tv short link or pasted share message from Search.
- Watch videos and live streams with danmaku. Select a name in the live chat list to open that user's profile. If you change live quality several times, the last selection takes priority. Reconnecting tries the last quality that played successfully. Use subtitles, quality and speed controls, resume playback, and optionally skip sponsored segments with SponsorBlock.
- Select Data under a video title to see views and six interaction counts, both as totals and per 1,000 views. Select a count to copy the raw number or Copy Data for the full summary. Refreshing keeps your current part and playback position.
- Open Share to copy the current part, a timed link or the BV ID. Long-press Like to review the coin cost and favorite folder before confirming the combined action.
- Check your remaining balance before spending coins. Create a private folder without losing your other picks. In Share, set a start time and scan the QR code to open the same part on your phone. In Download, select uncached parts and choose whether to include danmaku and subtitles.
- The description groups labeled links by destination and keeps the original text available. Copy a single link or the full description, check the destination before opening an external site, or select a chapter or timestamp to seek.
- Sort related videos by views or publication date. Use search to filter by title, creator, BV ID and duration. Open the row menu to visit the creator, copy a link or add a video to Watch Later.
- Hot comments, recent comments and reply threads keep separate reading positions. Search or filter the loaded comments and replies, then load more to extend the results. Select a timestamp below a comment to seek. Drafts stay separate for each recipient while the video is open.
- Danmaku uses outlined text with the background off by default. Open Danmaku settings in More playback options to add a translucent black background, adjust coverage and opacity, or change timing for on-demand videos. On-demand videos also offer audio-only listening in this menu.
- Temporarily clear on-screen danmaku from the player menu while keeping subtitles. Drag the volume slider beside the speaker on wide desktop players. On touch screens and narrow players, tap the percentage to open the slider. Click the speaker to mute or restore the last audible level. The desktop wheel and Up/Down keys adjust volume in 5% steps.
- On wide screens, the creator list below your profile and My Library scroll independently. Select a creator to filter videos and notes, or use the arrow to open their profile. On narrow screens, use the creator button in My Library. Followed series are in the page header. Select your UID to copy it.
- My Library combines playback progress, notes and downloads by video and part. Select a note count to expand timestamps or play the offline copy directly. The ten-minute filter sorts unfinished videos by time remaining at normal speed. Search videos, notes and loaded folder names together using space-separated keywords. Pinned folders stay on this device for the current account.
- Under Notes in My Library, select a timestamp to play that part or copy a whole group of notes in chronological order. While searching, only matching notes are copied.
- Refresh Recommended and use the arrows to revisit the last five batches and their scroll positions. The next batch is also available in the overflow menu on narrow screens. Start Feed from a specific video using its menu. Returning to the grid brings that video into view.
- On Home, use the left side of the search bar to search Bilibili or Find on the right to search loaded items by title, creator, BV ID or room ID. Select the current channel again to scroll to the top without refreshing. Expand the inclusion or blocking controls to preview how many results would remain. Apply the rules globally to save them. Closing Find clears the local query and scope while keeping saved rules. Filter Popular by duration or jump to a range in Rankings. Filtering keeps the original rank numbers.
- Wide windows open Feed with a docked directory. Collapse it to enlarge playback. Filter by length, add all matches to your queue, or locate the current video to reset the filters. Closing comments restores the directory and its search. Previous, play and next sit together below the picture. Feed speed carries over between videos during the session. When space and preview images are available, click a timestamped frame to seek. Escape closes the current panel before returning to the grid. Filter loaded comments and replies by text, creator or images. Feed keeps drafts separate for each video and reply recipient.
- Select videos across Recommended, Popular and Rankings. The grid and Feed share a numbered queue. Batch add unselected results or move a video to the front by selecting it in the wide sidebar. In the queue editor, move individual picks, put short videos first, reverse or shuffle the list. Select a video to start there or undo the last edit. The queue belongs to the current account and session and does not sync to Watch Later.
- Resume up to eight unfinished videos or parts on Home. The shelf shows one part per video, sorted by recency or shortest remaining time. Use the arrows or swipe horizontally to browse the shelf. Select All to see the other parts. Dismissing a card keeps its saved position. Use Undo to restore a dismissed card or a single video removed from Watch Later. In Share, copy a link to the current part and timestamp. Paste it into Search to open it.
- Select the bookmark beside an online video title or use More playback options to save a timestamp with an optional note. Select a note below the video to jump back. Search by note, video, part or creator in History → Notes. Guests can use notes too. Notes and pinned searches stay on the device, separate for each account.
- Open Subtitles → Find dialogue to search the loaded subtitles. Select a line to jump to it, or save an online video’s line as a note. Downloaded subtitles are searchable offline.
- Pin a search from the results page to save its keyword, category and video sort order. Clearing recent searches leaves pins in place.
- In Watch Later, paste a link, BV ID or av ID and preview the video before adding it. Filter by progress or sort by date added and remaining length. Pins stay on this device for the current account and appear first in the default sort. Review finished videos before removing them. Cleanup skips pins and only affects the current results.
- In the session panel, choose a preset or enter 1–180 minutes or a finish time such as 22:30. The time is converted to whole minutes when confirmed. Use + to pick videos in order. Refreshing suggestions keeps your picks. Automatic suggestions skip finished, excluded and unknown-length videos. Estimates include part progress, playback speed and autoplay countdowns, excluding buffering. Playback stops at the end of the queue. The time budget does not interrupt playback.
- Select multiple videos to play, remove or append to the local travel playlist in Offline. Existing picks stay in place and duplicate parts are skipped. Confirm in Offline to start downloads.
- Favorites opens directly to videos. Scroll folders and videos independently on wide screens or switch folders with the top tabs on smaller screens. Search folder names or videos within a folder. Each folder keeps its page and scroll position as you switch. Pinned folders also appear first when saving from the player.
- Switch between covers and lists in Favorites and select the page number to jump to a page. The cover grid adjusts the number of videos per page to fit whole rows as the window changes width. Shuffle a folder or search results, or select videos on the current page to see their combined duration and play just those videos. Removing videos or deleting a folder requires confirmation.
- Sign in by QR code to access history, favorites, Watch Later, messages, and account interactions. Search Watch Later by title, creator, or BV ID and play the matching visible videos.
- Switch accounts to keep them available on this device. Signing out removes the current account from the saved list and leaves the others available. Local playback positions are separate for each account and for guests, including offline playback.
- The app keeps the view state of up to eight recent searches, creator profiles and series pages. Older pages may reopen at the top. Switching accounts or signing out clears this temporary state.
- In **Offline → Travel playlist**, choose saved videos, unfinished videos or Watch Later, or paste one link per line. Set 1–360 minutes and fill the remaining time from the filtered list. Estimates use remaining runtime at normal speed. Manual picks stay in order. The playlist is local to each account and removing an item keeps its files. Confirm downloads to queue only missing parts. Playback uses ready files only and follows your autoplay setting.
- In **Offline**, select **New download** and enter a video link, BV ID or av ID. Choose quality, parts, subtitles and danmaku before queuing. Search the part list when there are more than eight parts. When the library is empty, you can also pick unfinished videos from the current account.
- On wide screens the download queue and saved videos scroll independently. Switch between them on smaller screens. Prioritize a waiting task without interrupting the current transfer. Search saved videos by title, part or BV ID, filter by playback progress, and sort by size, time left, download date or title.
- Select multiple downloads and review the estimated space savings before deleting. Select all applies to the current results and excludes videos with pending tasks. Deletion removes only the selected local copies and associated files. Playback history is retained.
- Add individual parts or whole multi-part videos to the download queue. Playback stays open after queuing. Select **View queue** in the confirmation to see the tasks. Pause, resume, or retry tasks in **Offline**. Android requests notification access when you first use background downloads or enable live alerts. Allow notifications to view progress and pause tasks from the notification. Downloads still work if you decline. You can also restrict them to unmetered networks. Resume unfinished tasks after restarting the app. After a temporary transfer error the app retries up to twice. If the network drops while saving subtitles or danmaku, the queue keeps the video and resumes the missing items when the connection is available again. If the byte range, length, or resource validator no longer matches when resuming, the app requests the file again from the beginning. Existing files are replaced only after the transfer passes validation.
- Downloads save available video chapters for offline playback in the app. You can also save subtitles and danmaku. Fit, crop, or stretch the picture in the full player, and lock the fullscreen controls to avoid accidental input.
- Tap Left or Right to seek. Hold either key to play at 2× by default and release it to restore the regular speed. The player remembers the boost speed you choose.
- Use the player’s previous and next buttons to revisit videos, live streams, and downloads played in the current app session. The default desktop shortcuts are Alt+Left and Alt+Right. Hover over playback controls to see their current key bindings.
- The desktop player temporarily caches data it has read from on-demand streams so it can reuse those bytes when you seek backward.
- On desktop, resuming after a series of paused seeks realigns separate audio and video tracks at the last selected time. The player can retry a missing or stalled audio track. On macOS, the low end of the volume slider compensates for extra attenuation. At 0% playback is muted. Use mouse side buttons to go back and forward through pages and navigation tabs.
- Imported fonts can be up to 64 MiB each. Settings backups are limited to 4 MiB for both import and export.
- Search settings by name or keyword. Choose a startup page, seek step, danmaku timing, and default download quality. Customize the theme. Open content filters from Home. Use inclusion keywords to show matching titles or creators, and block keywords, individual titles, or creators. You can also import your Bilibili blocklist. Select Apply to save both groups. Block rules take precedence. The interface and danmaku use MiSans by default, with system and imported fonts available in Settings → Appearance. Desktop users can rebind the player and page refresh keys in Settings → Shortcuts, use the system tray where available, and choose a custom cache directory.
- On desktop, select the mini-player button or press P to keep the current video in a draggable, always-on-top window. Press Escape to restore the player.
- Filter download tasks by status and retry failed downloads together. Settings search can jump directly to options such as seek step, subtitle size, and download folder.

<details>
<summary>Playback and platform notes</summary>

- Stream quality and subtitles depend on the video, account, and device. Bilibili often limits AI subtitles to signed-in users.
- Android can merge compatible offline tracks into an MP4. Its custom download directory in development builds is used for export, with a separate copy kept in the app cache. If export fails, play the cached copy, retry export, or choose another folder in the download queue without downloading the video again. Desktop downloads retain separate audio and video tracks.
- Global media keys are Windows-only. In-app shortcuts also work on macOS and Linux.
- The sleep timer runs while the player page is open. Live notifications require the app to be running. The in-app proxy covers API, image, download, and live danmaku requests. Media streams use the playback engine's own connection.

</details>

## Download

[Get the latest release](https://github.com/shiaho777/ailiaili/releases/latest) · [Release notes](static/doc/release-notes.md)

- **Android 8.0 and later.** Download the release APK. CI previews use a different signing key. If you have a preview installed, export your settings and save any local data you need before uninstalling it. Uninstalling removes app data, including offline videos. Subsequent releases signed with the same key can update in place.
- **Windows x64.** Install the MSI for the current user or extract the entire ZIP and run `ailiaili.exe`. Keep the `app` and `runtime` folders alongside the launcher. Both packages include Java and LibVLC, share data in `.ailiaili` in your home directory, and are unsigned.
- **macOS on Apple silicon.** Install the matching version of VLC, open the DMG and drag ailiaili into Applications. This build has no Apple Developer ID signature or notarization. macOS may block it on first launch.
- **Check your download.** Compare the file’s SHA-256 digest with the entry in `SHA256SUMS` on the release page.
- **Other desktop platforms.** Build on the target operating system using the instructions below.

## Build from source

Use JDK 21 to run Gradle, matching CI. Desktop builds also need a JDK 17 available to Gradle's toolchain and a local VLC installation for playback. For Android, configure the SDK path and install SDK Platform 37.0 and Build Tools 37.0.0.

On a fresh build, Gradle fetches MiSans Regular from Xiaomi and verifies its SHA-256 digest.

```sh
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:run
./gradlew :desktopApp:packageDistributionForCurrentOS
```

The debug APK is in the `debug` subfolder of `androidApp/build/outputs/apk/`. Desktop packages are under `desktopApp/build/compose/binaries/`. On Windows x64, add WiX 3 to PATH and run `gradlew.bat :desktopApp:packageMsi`. Packaging downloads VideoLAN.LibVLC.Windows from NuGet and verifies its SHA-256.

## Contribute and get help

Open [shiaho’s Bilibili profile](https://space.bilibili.com/2127032909) from **Settings → About → 作者 shiaho**.

Check the [issue tracker](https://github.com/shiaho777/ailiaili/issues) for existing reports. Include the app version, platform, and reproduction steps. In **Settings → About** (设置 → 关于), you can copy the version and optionally copy diagnostics for playback or network issues. Review diagnostics, logs, and screenshots for private information before posting.

For changes, use an existing issue when one covers the work, open a pull request against `main`, and include the checks you ran. A PR that fixes an issue can use `Fixes #123` to close it on merge. The [development guide](static/doc/development.md) covers the code layout and shared conventions. [CI](.github/workflows/ci.yml) defines JVM tests, desktop compilation, and the Android debug build.

Use `./gradlew verifyJvm` to run the same JVM tests and desktop compilation as CI.

## License and credits

Source code is licensed under [GPL-3.0](LICENSE). ailiaili is an unofficial, noncommercial project independent of Bilibili. Bilibili content and trademarks remain with their respective owners.

[MiSans](https://hyperos.mi.com/font/zh/) is provided by Xiaomi under the MiSans Font License Agreement.

Thanks to [BiliDesk](https://github.com/ABING1111/BiliDesk), Kotlin, Compose Multiplatform, Media3, LibVLC, OkHttp, Coil, and the contributors to these projects.
