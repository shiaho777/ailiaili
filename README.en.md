<div align="center">
  <h1><img src="static/branding/sky.svg" width="100%" alt="ailiaili"></h1>
  <p><strong>An unofficial Bilibili client for Android, Windows, macOS and Linux</strong></p>
  <p>Plan a queue, jump to a line of dialogue and take your playlist offline.</p>
  <p>
    <a href="https://github.com/shiaho777/ailiaili/releases/latest"><img src="https://img.shields.io/github/v/release/shiaho777/ailiaili?style=flat-square&amp;label=Release&amp;color=377dac" alt="Latest release"></a>
    <a href="https://github.com/shiaho777/ailiaili/actions/workflows/ci.yml"><img src="https://github.com/shiaho777/ailiaili/actions/workflows/ci.yml/badge.svg?branch=main" alt="Build and test status for main"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-8068a2?style=flat-square" alt="GPL-3.0"></a>
  </p>
  <p>
    <strong><a href="https://github.com/shiaho777/ailiaili/releases/latest">Download</a></strong> · <a href="#download">Install</a> · <a href="#quick-start">Guide</a> · <a href="#faq">FAQ</a> · <a href="README.md">简体中文</a>
  </p>
</div>

## Screenshots

Build 146 · Select an image for the full view.

**macOS · Dark mode**

<p align="center">
  <a href="static/screenshot/home.jpg"><img src="static/screenshot/home.jpg" width="49%" alt="Home with navigation on the left and four columns of recommended videos"></a>
  <a href="static/screenshot/player.jpg"><img src="static/screenshot/player.jpg" width="49%" alt="Desktop player with playback controls and recommendations beside the video"></a>
</p>

**Android · Light mode**

<p align="center">
  <a href="static/screenshot/android-home.png"><img src="static/screenshot/android-home.png" width="31%" alt="Home with a resume card and two columns of videos"></a>
  <a href="static/screenshot/android-search.png"><img src="static/screenshot/android-search.png" width="31%" alt="Search results with tabs for videos, live streams, series and users"></a>
  <a href="static/screenshot/android-player.png"><img src="static/screenshot/android-player.png" width="31%" alt="Portrait player with the description and video actions below the picture"></a>
</p>

## Download

**[Get the latest release](https://github.com/shiaho777/ailiaili/releases/latest)** · [Release notes](static/doc/release-notes.md) · [Build from source](#build-from-source)

### Supported platforms

| Device | File | Installation |
| --- | --- | --- |
| Android 8.0 or later | APK | Open the APK to install or update a release build. If you use a preview, follow the migration steps below first. |
| Windows x64 | MSI | Run the installer for your account, then open ailiaili from the Start menu. |
| Windows x64 without installation | ZIP | Extract the entire ZIP and run `ailiaili.exe`. If you move the app, move the whole folder. |
| Mac with Apple silicon | DMG | Install VLC for Apple silicon. Open the DMG and drag ailiaili into Applications. |
| Linux | DEB | Install VLC for your architecture and [build the package on Linux](#build-from-source). |

<details>
<summary>How do I keep my settings when switching from an Android preview?</summary>

The release cannot replace the preview because the signing keys differ. **Back up your settings before uninstalling. Uninstalling removes offline videos and in-app backups.**

1. Open Settings → Downloads and storage → Settings backup and tap Export settings (导出设置).
2. Use the Android share sheet to save `ailiaili-settings.json` to cloud storage or your Downloads folder. Check that you can find it outside the app before uninstalling the preview.
3. Install the release APK. Return to Settings backup, tap Import settings (导入设置) and select the file you saved.

The backup contains preferences only. Sign in again and download any videos you want to watch offline.

</details>

<details>
<summary>Are the desktop packages signed? How do I check a download?</summary>

Both Windows packages are unsigned. They include Java and LibVLC and share the same data in the `.ailiaili` folder in your home directory. The Mac build has no Apple Developer ID signature or notarization, so macOS may block it on first launch.

Run the command in the download folder, replacing the example filename with yours. Compare the output with the entry for that file in `SHA256SUMS` on the release page. If the values differ, do not install the file.

| System | Command |
| --- | --- |
| Windows PowerShell | `Get-FileHash -Algorithm SHA256 -LiteralPath "ailiaili.msi"` |
| macOS Terminal | `shasum -a 256 "ailiaili.dmg"` |

</details>

## Quick start

| Task | Steps |
| --- | --- |
| Pick videos for a 30-minute break | Open the planner (这次看) in Watch Later. Select 30 minutes and enable auto-fill (自动补齐). Choose 换一组 for a different selection or 播放片单 to play it. |
| Share a scene | On a video with subtitles, open Subtitles → Find dialogue (查找台词). Search for a phrase and select the line to jump to it. Under Share, choose 复制此刻 to copy a link that starts there. |
| Download one part of a video | Open Offline → New download (新建下载). Paste the link or BV ID and select Next. Open the parts list (选择分 P) and select just the part you want. Return to the options, choose quality and subtitles, then select 加入队列. |

[Find videos](#find-videos) · [Playback and interaction](#playback-and-interaction) · [Desktop shortcuts](#desktop-shortcuts) · [Library and downloads](#library-and-downloads) · [Accounts and settings](#accounts-and-settings)

### Find videos

<details>
<summary>Home, previews and content filters</summary>

- On narrow screens, tap a tab or drag across the bottom bar and release on a channel. The bar collapses as you scroll down. Scroll back up or tap the remaining icon to expand it. More opens Watch Later, History, Offline, Favorites and Settings.
- Home opens in Grid. Recommended, Popular, Rankings and Live each keep their content and position during the session. Wide windows remember your choice of large or compact covers. Use the menu beside a title to add it to Watch Later or block content.
- On desktop, move the pointer onto a cover and pause briefly to preview the video. You can pause, mute or seek in place. Moving away or scrolling stops the preview. After scrolling, move the pointer over the cover again to resume previewing. Card and Feed previews start with sound on and share your mute preference.
- Refresh Recommended and use the arrows to revisit the last five batches and their scroll positions. The next batch is also available in the overflow menu on narrow screens. Start Feed from a specific video using its menu. Returning to the grid brings that video into view.
- Pull down at the top of Home, categories, search results, the activity feed, a creator profile or a library list. Refresh starts as soon as the indicator spins. On desktop, press `F5` to refresh the current page.
- On Home, use the left side of the search bar to search Bilibili or Find on the right to search loaded items by title, creator, BV ID or room ID. Select the current channel again to scroll to the top without refreshing. Expand the inclusion or blocking controls to preview how many results would remain. Apply the rules globally to save them. Closing Find clears the local query and scope while keeping saved rules. Filter Popular by duration or jump to a range in Rankings. Filtering keeps the original rank numbers.
- Open content filters from Home. Use inclusion keywords to show matching titles or creators, and block keywords, individual titles, or creators. You can also import your Bilibili blocklist. Select Apply to save both groups. Block rules take precedence.

</details>

<details>
<summary>Feed and queue editing</summary>

- Select Feed for immersive playback. Swipe vertically on mobile or use the scroll wheel or arrow keys on desktop. Desktop controls sit below the video. Select Grid or press Esc on desktop to return.
- Wide windows open Feed with a docked directory. Collapse it to enlarge playback. Filter by length, add all matches to your queue, or locate the current video to reset the filters. Closing comments restores the directory and its search. Previous, play and next sit together below the picture. Feed speed carries over between videos during the session. When space and preview images are available, click a timestamped frame to seek. Escape closes the current panel before returning to the grid. Filter loaded comments and replies by text, creator or images. Feed keeps drafts separate for each video and reply recipient.
- Select videos across Recommended, Popular and Rankings. The grid and Feed share a numbered queue. Batch add unselected results or move a video to the front by selecting it in the wide sidebar. In the queue editor, move individual picks, put short videos first, reverse or shuffle the list. Select a video to start there or undo the last edit. The queue belongs to the current account and session and does not sync to Watch Later.

</details>

<details>
<summary>Search, links and categories</summary>

- In Search on desktop, press ⌘K or Ctrl+K to select the query. Use the arrow keys to select suggestions, Enter to open, Tab to complete a keyword and Esc to dismiss suggestions. Paste a Bilibili link into the search field to see what it opens, including the part and timestamp when available. Open a b23.tv short link or pasted share message from Search.
- Switch between video, live, series, and user search results or change the video sort order. Each view keeps its results and scroll position for the current query.
- Select a recent or trending query to search, or use its diagonal arrow to edit it first. Use Manage to remove selected searches and Undo to restore them. Turning off recording pauses local history for this visit. Submitted searches still go to Bilibili.
- Pin a search from the results page to save its keyword, category and video sort order. Clearing recent searches leaves pins in place.
- Browse categories and videos in independently scrolling panes on wide screens. On phones, swipe through the category strip or open the directory with the grid icon. Find categories by name, common alias or ID. Pins are local to each account. Pin at least two categories to mix their videos in alternating order without duplicates.
- Search loaded category videos by title, creator or BV ID and filter by duration. Sort by upload date or views and optionally keep only the first video per creator in that order. Load more or play the results as a queue. Each category keeps its own filters and scroll position.
- Before opening an external page, review the source, destination site and full address. Copy the link, cancel to stay in the app or confirm to open it with your system.

</details>

<details>
<summary>Activity and creator profiles</summary>

- Activity has separate views for the timeline, videos, posts and live rooms. Pick a creator or star several to follow their updates together. Select the new posts prompt to bring in updates without losing your place while reading.
- Filter loaded activity by title, text or author, hide reposts and queue the matching videos. Opening an item marks it as read. Mark the filtered results as read in one step and select Undo to reverse it. Stars and the last 4,000 read markers stay on this device for each account.
- Activity details show the post and comments side by side on wide screens, with independent scrolling. On smaller screens, tap Comments below the post to jump to the discussion. Switch between popular and recent comments, refresh just the discussion, or expand and collapse replies.
- Use thumbnails to browse photos in Activity details. Closing the image viewer keeps the current photo selected. Open the original post directly from a repost.
- Creator profiles keep each tab’s search, filters and scroll position. Resume a recent video from Home, search all uploads, or find a post, collection or public folder among loaded items. Filter videos by duration and play or shuffle the visible results. In a collection or another creator’s public folder, choose **Load all** to include later pages. Back closes search before returning to the list.

</details>

### Playback and interaction

<details>
<summary>Video, live streams, quality, speed and seeking</summary>

- Watch videos and live streams with danmaku. Select a name in the live chat list to open that user's profile. If you change live quality several times, the last selection takes priority. Reconnecting tries the last quality that played successfully. Use subtitles, quality and speed controls, resume playback, and optionally skip sponsored segments with SponsorBlock.
- Open quality to see the active stream. The speed menu estimates the time left at the selected rate. Pick a preset or use the plus and minus buttons to adjust speed in 0.05× steps.
- Drag the timeline to preview a timestamp and release to seek. Thumbnails keep their original proportions. The track shows the buffered range when available. On desktop, releasing outside the track still commits just one seek.
- On desktop, set A and B under **More playback options → A–B loop**. Drag either handle above the timeline to preview its time. Release to apply or drag away from the row to cancel. Tab to a handle and use Left or Right to adjust it by one second. The two points must be more than a second apart.
- On Android, double-tap the left or right side to rewind or fast-forward. Keep tapping the same side to add more time, even while paused. The default step is 10 seconds and can be changed in Settings. Dragging across chapter starts on the video or timeline gives light feedback when system haptics are enabled.
- Move the mouse or tap the video to reveal the player. Click the elapsed time or press J on desktop to jump to a timestamp, a number of seconds, a relative offset such as +30 or -1:00, or a percentage. The dialog previews the remaining time at the current speed. After a jump of at least ten seconds, select the timestamp above the timeline to return to your previous position. The timestamp clears when the bottom bar hides.
- For videos with separate audio tracks, playback starts with the highest-bitrate standard AAC track available. You can select other available tracks in the player.
- Drag the volume slider beside the speaker on wide desktop players. On touch screens and narrow players, tap the percentage to open the slider. Click the speaker to mute or restore the last audible level. The desktop wheel and Up/Down keys adjust volume in 5% steps.
- Fit, crop, or stretch the picture in the full player, and lock the fullscreen controls to avoid accidental input.
- Open **More playback options → Playback information** for progress, remaining time, codecs and available buffer data. Online videos show the requested and selected quality and any known selection reasons. The copied summary excludes stream URLs, local paths, video IDs and account details.
- To investigate stalls, check the most recent stall and recovery action. The app times the stream URL lookup, the wait for the first media bytes and the time from player start to the first frame. They can overlap during preloading. Missing values mean the player could not collect that measurement.
- At the end of a video, select Replay in the center or use the playback button on the timeline to start over. When another video is queued, the countdown shows its title. You can play it immediately, cancel autoplay or replay the current video.
- During the five-second autoplay countdown, the player can look up the stream URL for the next part or a regular video in your queue. Android only does this on unmetered networks. Media starts loading when the countdown ends or you choose to play now.

</details>

<details>
<summary>Subtitle search, timestamped notes and danmaku</summary>

- Open Subtitles → Find dialogue to search the loaded subtitles. Select a line to jump to it, or save an online video’s line as a note. Downloaded subtitles are searchable offline.
- Select the bookmark beside an online video title or use More playback options to save a timestamp with an optional note. Select a note below the video to jump back. Search by note, video, part or creator in History → Notes. Guests can use notes too. Notes and pinned searches stay on the device, separate for each account.
- Danmaku uses outlined text with the background off by default. Open Danmaku settings in More playback options to add a translucent black background, adjust coverage and opacity, or change timing for on-demand videos. On-demand videos also offer audio-only listening in this menu.
- Temporarily clear on-screen danmaku from the player menu while keeping subtitles.
- Click the square speech bubble in the playback bar to toggle danmaku. A slash means danmaku is off. Right-click or long-press the icon to open settings. Choose a position and color in the danmaku composer. Tap the swatch to reveal the palette in narrow windows. Press Enter to send or Esc to keep a draft for this video. On narrow screens, find additional actions under More playback options.

</details>

<details>
<summary>Episodes, video details and sharing</summary>

- Expand a series description or reverse the episode order. Jump by range in series with more than 30 episodes. The play button shows the local resume time or the next episode.
- For landscape videos in wide windows, the title and actions sit below the picture. Browse recommendations, comments or collections on the right. Open a collection at the current episode and use the position button to find it again. The queue opens beside the video on wide screens or as a bottom sheet on narrow screens.
- Open a creator’s collection to see progress saved on this device for the current account. Select the resume button to return to the last episode you watched. If you finished it, the player suggests the next episode. Opening the list leaves the current video playing.
- The description groups labeled links by destination and keeps the original text available. Copy a single link or the full description, check the destination before opening an external site, or select a chapter or timestamp to seek.
- Sort related videos by views or publication date. Use search to filter by title, creator, BV ID and duration. Open the row menu to visit the creator, copy a link or add a video to Watch Later.
- Select Data under a video title to see views and six interaction counts, both as totals and per 1,000 views. Select a count to copy the raw number or Copy Data for the full summary. Refreshing keeps your current part and playback position.
- Open Share to copy the current part, a timed link or the BV ID. Long-press Like to review the coin cost and favorite folder before confirming the combined action.
- Check your remaining balance before spending coins. Create a private folder without losing your other picks. In Share, set a start time and scan the QR code to open the same part on your phone. In Download, select uncached parts and choose whether to include danmaku and subtitles.

</details>

<details>
<summary>Comments, replies and messages</summary>

- Hot comments, recent comments and reply threads keep separate reading positions. Search or filter the loaded comments and replies, then load more to extend the results. Select a timestamp below a comment to seek. Drafts stay separate for each recipient while the video is open.
- Search loaded comments and replies by author or text, or filter for the creator, images or threads with replies. Open a single thread and return to your reading position. While the detail page stays open, each reply target has a separate draft.
- Scroll to the bottom of comments or replies to load the next page. Select Reply to see an excerpt above the composer. Sign in to delete your own comments and replies on videos and activity posts.
- Select the smiley to find emotes by name. Expand the composer to see the character count or insert the current playback time on the video page. Drafts over 1,000 characters stay intact until you shorten them. On desktop, press Enter for a new line or Ctrl+Enter or Command+Enter to send.
- Open Messages below Activity in the sidebar or from the bottom bar on narrow screens. The badge counts unread notifications and private messages. Read replies, mentions and likes in the app. System notices ask for confirmation before opening in a browser.
- Search conversations by name, UID, latest message or draft. Start a chat with a UID or profile link. Drafts stay in memory for the current account until the app closes. Each image can be up to 10 MiB. Uploading and failed images share a 20 MiB limit per account. Retry or remove failed images to free up space.
- Search loaded chat messages, load earlier history and open shared videos or posts. When reading older messages, use the new message prompt to return to the latest one. On desktop, press Ctrl+Enter or ⌘+Enter to send and Enter for a new line.

</details>

<details>
<summary>Android picture-in-picture and landscape controls</summary>

- On Android devices that allow picture-in-picture, go Home while a video is playing to keep watching in a small window. Paused videos and audio-only playback stay out of picture-in-picture. If Android closes the app in the background, a paused video stays paused when you restore the player from Recents.
- In landscape on Android, tap the video to see the battery level and title. Long titles scroll automatically. On regular online videos, the top right buttons are Like, Comments, Favorites and Share, from left to right. When space is tight, the counts disappear. Swipe across the row to reach any buttons that are out of view. In fullscreen, swipe in from an edge to reveal the system bars.
- On Android, the danmaku editor sits above the keyboard. Tap the swatch to change position and color, or close the editor to keep the draft. Swipe horizontally to reach additional filters and actions in fullscreen comments.

</details>

<details>
<summary>Desktop theater mode, mini-player and mouse controls</summary>

- Press T on desktop to fill the window with video. Use the player controls to open comments or select a part in theater mode or full screen. Longer part lists support search by number or title and show local progress. On wide screens the side panel sits beside the video.
- On desktop, select the mini-player button or press P to keep the current video in a draggable, always-on-top window. Press Escape to restore the player.
- During desktop playback, move the pointer to reveal the bottom bar. Move near the top edge for the corner buttons. You can click Back as soon as you reach it. Theater and fullscreen modes also show the video title at the top when space allows.
- Controls stay visible while you hover over a button or the timeline. Move away and leave the pointer still for about 1.2 seconds to hide them. In the always-on-top mini player, move the pointer to reveal the controls and drag the title to move the window.
- Tap Left or Right to seek. Hold either key to play at 2× by default and release it to restore the regular speed. The player remembers the boost speed you choose.
- Use the player’s previous and next buttons to revisit videos, live streams, and downloads played in the current app session. The default desktop shortcuts are Alt+Left and Alt+Right. Hover over playback controls to see their current key bindings.
- Use mouse side buttons to go back and forward through pages and navigation tabs.

</details>

### Desktop shortcuts

| Action | Default keys |
| --- | --- |
| Play or pause · Mute | `Space` · `M` |
| Seek backward or forward · Jump to time | `←` / `→` · `J` |
| Previous or next video | `Alt + ←` / `Alt + →` |
| Adjust volume | `↑` / `↓` |
| Full screen · Theater mode · Mini-player | `F` · `T` · `P` |
| Danmaku · Subtitles · Clear screen | `D` · `C` · `G` |
| Shift subtitles 0.2 seconds earlier or later | `Z` / `X` |
| Like · Open creator profile · Refresh page | `L` · `U` · `F5` |

In Settings → Shortcuts, search by action or key, change a binding or filter to customized shortcuts. Global media keys are Windows-only. In-app shortcuts also work on macOS and Linux.

### Library and downloads

<details>
<summary>Resume playback, History and My Library</summary>

- Resume up to eight unfinished videos or parts on Home. The shelf shows one part per video, sorted by recency or shortest remaining time. Use the arrows or swipe horizontally to browse the shelf. Select All to see the other parts. Dismissing a card keeps its saved position. Use Undo to restore a dismissed card or a single video removed from Watch Later. In Share, copy a link to the current part and timestamp. Paste it into Search to open it.
- In History, filter by viewing date or progress. Combine title, creator, BV ID and local note keywords with spaces. Calendar marks and counts reflect loaded matches. Each filtered search can fetch up to three more pages automatically. Continue manually to look further back. Video and live history keep separate filters and scroll positions.
- Select a record to resume, or use More to start over, see up to three neighboring records on either side or jump to a note for that part. Guests can resume recent videos on the device. Select all applies to loaded matches. Clearing all cloud history removes both video and live records and keeps local notes and downloads.
- On wide screens, the creator list below your profile and My Library scroll independently. Select a creator to filter videos and notes, or use the arrow to open their profile. On narrow screens, use the creator button in My Library. Followed series are in the page header. Select your UID to copy it.
- My Library combines playback progress, notes and downloads by video and part. Select a note count to expand timestamps or play the offline copy directly. The ten-minute filter sorts unfinished videos by time remaining at normal speed. Search videos, notes and loaded folder names together using space-separated keywords. Pinned folders stay on this device for the current account.
- Under Notes in My Library, select a timestamp to play that part or copy a whole group of notes in chronological order. While searching, only matching notes are copied.

</details>

<details>
<summary>Watch Later, timed playlists and Favorites</summary>

- Search Watch Later by title, creator, or BV ID and play the matching visible videos.
- In Watch Later, paste a link, BV ID or av ID and preview the video before adding it. Filter by progress or sort by date added and remaining length. Pins stay on this device for the current account and appear first in the default sort. Review finished videos before removing them. Cleanup skips pins and only affects the current results.
- In the session panel, choose a preset or enter 1–180 minutes or a finish time such as 22:30. The time is converted to whole minutes when confirmed. Use + to pick videos in order. Refreshing suggestions keeps your picks. Automatic suggestions skip finished, excluded and unknown-length videos. Estimates include part progress, playback speed and autoplay countdowns, excluding buffering. Playback stops at the end of the queue. The time budget does not interrupt playback.
- Select multiple videos to play, remove or append to the local travel playlist in Offline. Existing picks stay in place and duplicate parts are skipped. Confirm in Offline to start downloads.
- Favorites opens directly to videos. Scroll folders and videos independently on wide screens or switch folders with the top tabs on smaller screens. Search folder names or videos within a folder. Each folder keeps its page and scroll position as you switch. Pinned folders also appear first when saving from the player.
- Switch between covers and lists in Favorites and select the page number to jump to a page. The cover grid adjusts the number of videos per page to fit whole rows as the window changes width. Shuffle a folder or search results, or select videos on the current page to see their combined duration and play just those videos. Removing videos or deleting a folder requires confirmation.

</details>

<details>
<summary>Travel playlists, download tasks and storage</summary>

- In **Offline → Travel playlist**, choose saved videos, unfinished videos or Watch Later, or paste one link per line. Set 1–360 minutes and fill the remaining time from the filtered list. Estimates use remaining runtime at normal speed. Manual picks stay in order. The playlist is local to each account and removing an item keeps its files. Confirm downloads to queue only missing parts. Playback uses ready files only and follows your autoplay setting.
- In **Offline**, select **New download** and enter a video link, BV ID or av ID. Choose quality, parts, subtitles and danmaku before queuing. Search the part list when there are more than eight parts. When the library is empty, you can also pick unfinished videos from the current account.
- Downloads save available video chapters for offline playback in the app. You can also save subtitles and danmaku.
- On wide screens the download queue and saved videos scroll independently. Switch between them on smaller screens. Prioritize a waiting task without interrupting the current transfer. Search saved videos by title, part or BV ID, filter by playback progress, and sort by size, time left, download date or title.
- Add individual parts or whole multi-part videos to the download queue. Playback stays open after queuing. Select **View queue** in the confirmation to see the tasks. Pause, resume, or retry tasks in **Offline**.
- Filter download tasks by status and retry failed downloads together.
- Android requests notification access when you first use background downloads or enable live alerts. Allow notifications to view progress and pause tasks from the notification. Downloads still work if you decline. You can also restrict them to unmetered networks.
- Resume unfinished tasks after restarting the app. After a temporary transfer error the app retries up to twice. If the network drops while saving subtitles or danmaku, the queue keeps the video and resumes the missing items when the connection is available again. If the byte range, length, or resource validator no longer matches when resuming, the app requests the file again from the beginning. Existing files are replaced only after the transfer passes validation.
- Select multiple downloads and review the estimated space savings before deleting. Select all applies to the current results and excludes videos with pending tasks. Deletion removes only the selected local copies and associated files. Playback history is retained.
- When a video grid stops scrolling, the app preloads up to eight public thumbnails in the direction you were scrolling. This uses no video data.
- Downloads and Storage shows space used by saved videos and cached covers separately. Public Bilibili thumbnails can be reused for up to 24 hours. The disk cache is limited to 256 MiB. Clearing it keeps offline videos.

</details>

### Accounts and settings

<details>
<summary>First launch, navigation, QR sign-in and account switching</summary>

- On first launch, read the introduction and open the full statement before choosing whether to continue. Revisit both under Settings → About → 首次启动说明.
- The sidebar gives direct access to Watch Later, History, Offline and Favorites. Use the menu button to collapse it on wide screens. On phones, these destinations and Settings are under More in the bottom bar. Settings uses a category sidebar on wide screens and a horizontally scrollable category bar on smaller screens. Each category keeps its scroll position. Select the current category again to scroll to the top.
- Sign in by QR code to access history, favorites, Watch Later, messages, and account interactions.
- Switch accounts to keep them available on this device. Signing out removes the current account from the saved list and leaves the others available. Local playback positions are separate for each account and for guests, including offline playback.
- The app keeps the view state of up to eight recent searches, creator profiles and series pages. Older pages may reopen at the top. Switching accounts or signing out clears this temporary state.

</details>

<details>
<summary>Settings search, themes, fonts, network and backups</summary>

- On desktop, choose a custom cache directory and use the system tray where supported.
- Search Settings for the startup page, forward and backward seek steps, download quality or download folder. Press Enter to open the first result or Esc to return to the previous category.
- In Subtitles and Danmaku, adjust subtitle size and position and preview the style. Under 过滤与同步, drag the timing slider to shift danmaku by up to 30 seconds in either direction. The buttons adjust timing in half-second steps. Select 重置 to restore sync. Edit the HTTP proxy and User-Agent separately under Network. Save changes to the danmaku blocklist, proxy or User-Agent before leaving.
- On desktop at 1080p or higher, both 服务端 (the default) and 自动测速 prepare details and playback URLs once scrolling stops in video grids, region lists and favorites. The app starts with two videos and gradually covers up to six fully visible videos. Hovering over another previewable cover prepares that video separately. Scrolling or switching windows cancels unfinished requests. A click can reuse completed results for up to 30 seconds. Pressing the card starts loading the full video, and releasing the mouse button confirms playback. 服务端 uses only the audio and video routes supplied by the server and can connect to regular CDN hosts ahead of time.
- If videos take a long time to start, try 自动测速 under Settings → Network → 视频线路. The player connects to the CDN ahead of time and uses the latest route measurements when you click. It measures how quickly the first part of each track arrives and chooses audio and video routes separately. It can try a second route when the first is slow. When a single server is slow to send the first bytes of a video with separate audio, the player can ask for a fresh URL at the same quality. If no suitable alternative is available, it tries a separate connection to the original URL. Select 服务端 or 手动 to turn off parallel attempts. With 屏蔽 PCDN enabled, the player prefers a regular CDN and can use another codec at the same quality without increasing the bitrate. It can still use a server-provided peer-to-peer source when no suitable regular CDN is available.
- Channels fade between views. Search, profiles and detail pages reverse their transition when you go back. Returning from a page opened above the player keeps the playback session intact.
- On narrow screens, drag up to expand the category or play queue sheet and down to collapse it. Tap a banner marked Undo to reverse the action, or swipe up to dismiss it.
- Tap a settings row or drag its switch to change it. You can also drag the privacy switch when creating a favorites folder.
- Preview System, Light and Dark in the appearance guide after accepting the notice on first launch. Changes apply immediately. In Settings → Appearance → Guide, reopen the guide now or enable it once for the next launch.
- Android and desktop share a default palette with a charcoal background in Dark mode, a soft white background in Light mode and slate gray for selected navigation items. To switch back, open Settings → Appearance → Theme color and select 玄武黑 · 风雪灰 · 雪浪白. Restore defaults also resets the background tint to Standard.
- Follow the system appearance or select Light or Dark. On supported Android devices, you can enable wallpaper colors. Choosing a swatch turns off wallpaper colors and keeps your light or dark preference. When using wallpaper or custom colors, pick Tonal, Expressive, Vibrant or Neutral. The palette and five surface levels appear below.
- Open the rainbow swatch for a grid, spectrum or sliders. Closing the picker applies changes. Under Hex, enter a six-digit value or tap the swatch beside the field to open the picker. Preview both themes, then choose Apply to save or Cancel to discard changes. Classic colors keeps Ivory, Pale Blue, Pale Green, Pale Pink and Smoky Purple. The optional Nothing palette uses neutral surfaces with red accents and keeps your previous color for later.
- Pure black backgrounds in dark mode and serif headings are independent options. Top bars support no fade, solid fade or translucent fade. On supported Android devices, enable Predictive back to preview the previous page during an edge swipe.
- Display mode offers automatic, phone and tablet layouts. Phone layout uses the bottom bar. Other layouts support automatic navigation, a bottom bar, a narrow rail or a wide sidebar. Narrow or short windows use the bottom bar. Increasing Smallest width shrinks content in this app. The range adapts to the window. Restore automatic sizing to follow the system.
- The in-app ailiaili icon previews the current theme. Saving it updates the desktop window, tray and Mac Dock icons. Android receives the new icon for use in Recents where supported. Finder and the Android launcher keep the default ivory icon. Navigation, search and comments also follow the light or dark theme.
- The interface and danmaku use MiSans by default, with system and imported fonts available in Settings → Appearance.
- Exported JSON settings backups exclude sign-in credentials. Choose a backup to preview the startup page, playback quality, download quality and proxy status before importing. Android also offers the last backup exported on the device.
- Imported fonts can be up to 64 MiB each. Settings backups are limited to 4 MiB for both import and export.

</details>

## FAQ

[Report a problem](#contribute-and-get-help) · [Browse issues](https://github.com/shiaho777/ailiaili/issues)

<details>
<summary>What if desktop playback fails to start or the picture freezes?</summary>

Check the [platform requirements](#supported-platforms). Windows packages include LibVLC. On macOS, Linux or when running from source, install VLC for the same architecture as the app.

If the playback clock advances while the picture stays frozen, the desktop player tries software decoding at the current position. If the player cannot start, check the VLC message on the video and retry.

</details>

<details>
<summary>Why are some quality options or AI subtitles missing?</summary>

Stream quality and subtitles depend on the video, account, and device. Bilibili often limits AI subtitles to signed-in users.

</details>

<details>
<summary>Do I have to download the video again if Android export fails?</summary>

No. Play the cached copy, retry export in the download queue or choose another folder. Android can merge compatible tracks into an MP4. In development builds the custom download folder holds exports, while the app keeps a cached copy. Desktop downloads retain separate tracks.

</details>

<details>
<summary>How does seeking on desktop affect the cache and audio sync?</summary>

The desktop player caches parts of on-demand streams for backward seeks and releases them when you leave the player.
The cache also covers recent sections near the end of long videos. Each audio or video track can use up to 512 MiB. The player keeps the file header and replaces the least recently used sections first. Seeking farther back may download missing data again.

On desktop, resuming after a series of paused seeks realigns separate audio and video tracks at the last selected time. The player can retry a missing or stalled audio track. On macOS, the low end of the volume slider compensates for extra attenuation. At 0% playback is muted.

</details>

<details>
<summary>When do the sleep timer, live alerts and proxy settings apply?</summary>

The sleep timer runs while the player page is open. Live notifications require the app to be running. The in-app proxy covers API, image, download, and live danmaku requests. Media streams use the playback engine's own connection.

</details>

## Build from source

Run Gradle with **JDK 21** to match CI. On the first build, Gradle downloads MiSans Regular from Xiaomi and verifies its SHA-256 digest. On Windows, use `gradlew.bat` in place of `./gradlew`.

| Goal | Additional requirements | Command |
| --- | --- | --- |
| Build the Android debug APK | Configure the SDK path and install SDK Platform 37.0 and Build Tools 37.0.0 | `./gradlew :androidApp:assembleDebug` |
| Run the desktop app | JDK 17 for the Gradle toolchain and VLC for the same architecture | `./gradlew :desktopApp:run` |
| Package the desktop app | JDK 17 on the target operating system | `./gradlew :desktopApp:packageDistributionForCurrentOS` |
| Package a Windows x64 MSI | JDK 17 and WiX 3 on PATH | `gradlew.bat :desktopApp:packageMsi` |

Find the debug APK in `androidApp/build/outputs/apk/debug/` and desktop packages in `desktopApp/build/compose/binaries/`. Windows packaging downloads VideoLAN.LibVLC.Windows from NuGet and verifies its SHA-256 digest.

## Contribute and get help

Check the [issue tracker](https://github.com/shiaho777/ailiaili/issues) for existing reports. Include the app version, platform, and reproduction steps. In **Settings → About** (设置 → 关于), you can copy the version and optionally copy diagnostics for playback or network issues. Review diagnostics, logs, and screenshots for private information before posting.

For changes, use an existing issue when one covers the work, open a pull request against `main`, and include the checks you ran. A PR that fixes an issue can use `Fixes #123` to close it on merge. The [development guide](static/doc/development.md) covers the code layout and shared conventions. [CI](.github/workflows/ci.yml) defines JVM tests, desktop compilation, and the Android debug build.

Use `./gradlew verifyJvm` to run the same JVM tests and desktop compilation as CI.

Open [shiaho’s Bilibili profile](https://space.bilibili.com/2127032909) from **Settings → About → 作者 shiaho**.

## License and credits

Source code is licensed under [GPL-3.0](LICENSE). ailiaili is an unofficial, noncommercial project independent of Bilibili. Bilibili content and trademarks remain with their respective owners.

[MiSans](https://hyperos.mi.com/font/zh/) is provided by Xiaomi under the MiSans Font License Agreement.

The Android and desktop interfaces use Material 3 components and motion from [mochi-compose](https://github.com/feice11/mochi-compose). [Component license and source](core/designsystem/src/commonMain/composeResources/files/mochi-license.txt)

Thanks to [BiliDesk](https://github.com/ABING1111/BiliDesk), Kotlin, Compose Multiplatform, Media3, LibVLC, OkHttp, Coil, and the contributors to these projects.

<p align="center"><a href="#screenshots">Screenshots</a> · <a href="#download">Installation</a> · <a href="#quick-start">User guide</a></p>
