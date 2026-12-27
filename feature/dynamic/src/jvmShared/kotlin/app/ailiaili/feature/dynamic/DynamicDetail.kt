package app.ailiaili.feature.dynamic

import androidx.compose.foundation.layout.Box
import app.ailiaili.core.designsystem.StageLazyColumn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.ailiaili.core.designsystem.rememberExternalLinkOpener
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.AliTabContent
import app.ailiaili.core.designsystem.AvatarPreviewDialog
import app.ailiaili.core.designsystem.BiliAssistChip
import app.ailiaili.core.designsystem.BiliAutoPaginationFooter
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliErrorState
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.BiliLoadingState
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.CommentBlock
import app.ailiaili.core.designsystem.CommentComposer
import app.ailiaili.core.designsystem.CommentDeletion
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.LocalWindowForm
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.pageViewModel
import app.ailiaili.core.designsystem.rememberCommentComposerFocus
import app.ailiaili.core.designsystem.rememberCommentDeletion
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.designsystem.visibleComments
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.DynamicEntry
import app.ailiaili.core.model.UrlHit
import app.ailiaili.core.model.UrlParser
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.launch

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Suppress("DEPRECATION")
@Composable
fun DynamicDetailRoute(
    id: String,
    seed: DynamicEntry?,
    onBack: () -> Unit,
    onAuthor: (Long) -> Unit,
    onVideo: (VideoItem) -> Unit,
    onNavigate: (UrlHit) -> Unit,
    vm: DynamicDetailViewModel = pageViewModel(key = "dyn-$id") { DynamicDetailViewModel(id, seed) },
) {
    RegisterPageRefresh(vm::reload)
    val clipboard = LocalClipboardManager.current
    val hasInnerPage = vm.searching || vm.focusedId != null
    BackHandler(enabled = hasInnerPage) { vm.leaveDiscussion() }
    val currentPost = vm.entry?.post
    val deletion = rememberCommentDeletion(currentPost?.oid ?: 0L, currentPost?.commentType ?: 0)
    val deletedIds = deletion?.deletedIds.orEmpty()
    LaunchedEffect(deletedIds) {
        if (vm.focusedId in deletedIds) vm.leaveDiscussion()
        if (vm.replyRoot in deletedIds || vm.replyTarget?.rpid in deletedIds) {
            vm.selectReply()
        }
    }
    var preview by remember { mutableStateOf<Triple<List<String>, Int, String>?>(null) }
    LaunchedEffect(vm.toast) {
        val message = vm.toast ?: return@LaunchedEffect
        QuickActions.showToast(message)
        if (vm.toast == message) vm.toast = null
    }
    preview?.let { (urls, index, name) ->
        AvatarPreviewDialog(
            url = urls.getOrElse(index) { urls.first() },
            name = name,
            onDismiss = { preview = null },
            onSaved = { vm.toast = it },
            urls = urls,
        )
    }
    Scaffold(topBar = {
        AliStagePageHeader("动态详情", onBack = if (hasInnerPage) vm::leaveDiscussion else onBack) {
            BiliHeaderAction(Icons.Filled.Link, "复制链接", {
                clipboard.setText(AnnotatedString("https://t.bilibili.com/$id"))
                QuickActions.showToast("已复制动态链接")
            }, showLabel = LocalWindowForm.current.useRail, tonal = false)
            AliStageIconButton(Icons.Filled.Refresh, "刷新动态", vm::reload, enabled = !vm.loading)
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding).imePadding(), maxWidth = 1250.dp) {
            LoadBox(
                loading = vm.loading,
                error = vm.error,
                empty = vm.entry == null,
                emptyText = "动态不存在",
                onRetry = vm::reload, onRefresh = vm::reload,
            ) {
                val entry = vm.entry ?: return@LoadBox
                DynamicDetailContent(vm, entry, onAuthor, onVideo, deletion, onNavigate) { urls, index, name ->
                    preview = Triple(urls, index, name)
                }
            }
        }
    }
}

@Composable
internal fun DynamicDetailContent(
    vm: DynamicDetailViewModel,
    entry: DynamicEntry,
    onAuthor: (Long) -> Unit,
    onVideo: (VideoItem) -> Unit,
    deletion: CommentDeletion?,
    onNavigate: ((UrlHit) -> Unit)? = null,
    onPreview: (List<String>, Int, String) -> Unit,
) {
    val post = entry.post
    val canComment = post?.canComment == true
    val comments = deletion.visibleComments(vm.comments)
    val reported = if (vm.hasCommentTotal) vm.commentTotal.toLong() else post?.commentCount ?: 0L
    val total = (reported - (vm.comments.size - comments.size)).coerceAtLeast(0)
    val focus = rememberCommentComposerFocus()
    val hot = rememberLazyListState()
    val recent = rememberLazyListState()
    val article = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val wheel = LocalWheelSpeed.current
    val openExternal = rememberExternalLinkOpener("动态详情", entry.id)
    val openLink: (String, String?) -> Unit = { url, bvid ->
        val hit = UrlParser.parse(url)
        when {
            hit is UrlHit.Post && hit.id == entry.id -> QuickActions.showToast("已在这条动态中")
            onNavigate != null && hit !is UrlHit.Keyword -> onNavigate(hit)
            bvid != null -> onVideo(VideoItem(bvid = bvid))
            else -> openExternal(url)
        }
    }
    val hidden = deletion?.deletedIds.orEmpty()
    val focused = vm.focusedId?.let { id -> comments.firstOrNull { it.rpid == id } }
    val groups = remember(vm.comments, vm.replyExtra, hidden, entry.authorMid, vm.filter, focused) {
        filterDiscussion(vm.comments, vm.replyExtra, hidden, entry.authorMid, vm.filter, focused?.rpid)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 880.dp && canComment
        val start = if (wide) 0 else 1
        val searchList = if (vm.searching) rememberLazyListState(start) else null
        val list = when {
            focused != null -> rememberLazyListState()
            searchList != null -> searchList
            vm.commentMode == 3 -> hot
            else -> recent
        }
        val viewport = remember(list) { LayoutBoundsHolder() }
        fun showComments() {
            scope.launch { list.animateScrollToItem(if (focused != null) 0 else start) }
        }
        val body: @Composable () -> Unit = {
            DynamicArticle(entry, vm, total, onAuthor, onVideo, openLink, ::showComments)
        }
        Row(
            Modifier.fillMaxSize().padding(horizontal = if (wide) 16.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (wide) {
                Box(Modifier.weight(1.08f)) {
                    StageLazyColumn(
                        state = article,
                        modifier = Modifier.fillMaxSize().testTag("dynamic-article").smoothWheelScroll(article, wheel),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        item(key = "post") { body() }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                AliTabContent(vm.commentMode, Modifier.weight(1f)) {
                    StageLazyColumn(
                        state = list,
                        modifier = Modifier.fillMaxSize().testTag("dynamic-comments")
                            .layoutBounds(viewport).smoothWheelScroll(list, wheel),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!wide && focused == null) item(key = "post") { body() }
                        if (canComment) {
                            stickyHeader(key = "comment-head") {
                                DiscussionBar(
                                    vm, total, focused, groups.size,
                                    onResetPosition = { list.requestScrollToItem(if (focused != null) 0 else start) },
                                    onSort = { mode ->
                                        val target = if (mode == 3) hot else recent
                                        if (mode == vm.commentMode || target.firstVisibleItemIndex < start) {
                                            target.requestScrollToItem(start)
                                        }
                                        vm.switchSort(mode)
                                    },
                                )
                            }
                            if (vm.refreshFailed && comments.isNotEmpty()) {
                                item(key = "refresh-failed") {
                                    BiliPaginationFooter(false, vm.commentError, vm::retryComments, retryLabel = "重新加载评论")
                                }
                            }
                            groups.forEach { group ->
                                val root = group.root
                                val page = vm.replyPagination[root.rpid]
                                val filtering = vm.filter.active && focused == null
                                val collapsed = !filtering && focused == null && root.rpid in vm.collapsed
                                val replies = group.replies
                                val expandable = page == null && root.replyCount > group.loadedCount
                                val row: @Composable (Comment, Boolean) -> Unit = { comment, nested ->
                                    CommentBlock(
                                        comment = comment,
                                        replies = emptyList(),
                                        rootRpid = root.rpid,
                                        onSpace = onAuthor,
                                        onLike = { vm.react(it, true) },
                                        onDislike = { vm.react(it, false) },
                                        onReply = { rootId, target ->
                                            vm.selectReply(rootId, target)
                                            focus.request()
                                        },
                                        onExpand = null,
                                        onPreviewImage = onPreview,
                                        nested = nested,
                                        onOpenLink = openLink,
                                        deletion = deletion,
                                    )
                                }
                                item(key = root.rpid) {
                                    AliStagePanel(
                                        Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        row(root, false)
                                        if (focused == null && (expandable || group.loadedCount > 0 || page != null)) {
                                            FlowRow(
                                                Modifier.padding(start = 42.dp, bottom = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (!filtering && (collapsed || expandable)) {
                                                    val count = maxOf(root.replyCount, replies.size)
                                                    BiliAssistChip("查看 $count 条回复", { vm.expandReplies(root) })
                                                }
                                                if (!filtering && !collapsed && !expandable && replies.isNotEmpty()) {
                                                    BiliAssistChip("收起回复", { vm.collapseReplies(root) })
                                                }
                                                BiliAssistChip("只看此楼", { vm.focusThread(root) })
                                            }
                                        }
                                    }
                                }
                                if (!collapsed) {
                                    items(replies, key = { "reply-${root.rpid}-${it.rpid}" }) { reply ->
                                        AliStagePanel(
                                            Modifier.padding(start = 24.dp).fillMaxWidth(),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                        ) { row(reply, true) }
                                    }
                                    if (!filtering && page?.nextPage != null) {
                                        item(key = "more-${root.rpid}") {
                                            BiliAutoPaginationFooter(
                                                viewport, page.nextPage, page.loading, page.error,
                                                { vm.loadNextReplyPage(root, it) }, { vm.retryReplies(root) },
                                            )
                                        }
                                    }
                                }
                            }
                            if (focused == null && groups.isEmpty() && vm.filter.active && comments.isNotEmpty()) {
                                item(key = "no-matches") {
                                    BiliEmptyState("已加载的评论中没有匹配项", Modifier.fillMaxWidth(),
                                        action = { BiliAssistChip("清除筛选", { vm.filter = DiscussionFilter() }) })
                                }
                            }
                            when {
                                focused != null -> Unit
                                comments.isEmpty() && vm.commentLoading -> item(key = "loading") {
                                    BiliLoadingState(Modifier.fillMaxWidth().padding(vertical = 24.dp), "正在加载评论…")
                                }
                                comments.isEmpty() && vm.commentError != null -> item(key = "failure") {
                                    BiliErrorState(vm.commentError.orEmpty(), vm::retryComments, Modifier.fillMaxWidth())
                                }
                                !vm.refreshingComments && !vm.refreshFailed && (vm.nextCommentCursor != null || vm.commentError != null) ->
                                    item(key = "more") {
                                        if (vm.filter.active) {
                                            BiliPaginationFooter(vm.commentLoading, vm.commentError, {
                                                if (vm.commentError != null) vm.retryComments()
                                                else vm.nextCommentCursor?.let(vm::loadNextCommentPage)
                                            })
                                        } else {
                                            BiliAutoPaginationFooter(
                                                viewport, vm.nextCommentCursor, vm.commentLoading, vm.commentError,
                                                vm::loadNextCommentPage, vm::retryComments,
                                            )
                                        }
                                    }
                                comments.isEmpty() -> item(key = "empty") {
                                    BiliEmptyState("暂无可见评论", Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.Comment)
                                }
                            }
                        } else if (post != null) {
                            item(key = "unavailable") {
                                BiliEmptyState(
                                    if (post.commentsClosed) "评论区已关闭" else "暂时无法获取评论区",
                                    Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.Comment,
                                )
                            }
                        }
                    }
                }
                if (canComment) {
                    CommentComposer(
                        draft = vm.draft,
                        onDraft = { vm.draft = it },
                        replyingTo = vm.replyTarget?.name?.ifBlank { "用户" },
                        sending = vm.sending,
                        focus = focus,
                        onCancelReply = { vm.selectReply() },
                        quote = vm.replyTarget?.let { it.message.ifBlank { "图片" } },
                        onSend = vm::send,
                    )
                }
            }
        }
    }
}
