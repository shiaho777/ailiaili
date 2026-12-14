package app.ailiaili.feature.player

import app.ailiaili.core.designsystem.CommentBlock
import app.ailiaili.core.designsystem.CommentComposer
import app.ailiaili.core.designsystem.rememberCommentComposerFocus
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.Alignment
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliAutoPaginationFooter
import app.ailiaili.core.designsystem.QuickActions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.rememberExternalLinkOpener
import app.ailiaili.core.designsystem.AvatarPreviewDialog
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.accountViewModel
import app.ailiaili.core.designsystem.rememberCommentDeletion
import app.ailiaili.core.designsystem.visibleComments
import app.ailiaili.core.model.Comment
import app.ailiaili.core.model.toggleReaction
import app.ailiaili.core.model.withReactionFrom
import app.ailiaili.core.model.updateReaction
import app.ailiaili.core.model.VideoItem
import kotlinx.coroutines.launch

/**
 * 评论详情页（楼中楼）：完整回复分页加载，热门/时间排序在页内切换不弹回，
 * 页内直接回复。对齐上游 v1.6.1 的交互修复：切排序停留在原楼中楼里。
 */
class CommentDetailViewModel(
    private val aid: Long,
    private val rootRpid: Long,
    seed: Comment?,
) : ViewModel() {
    var root by mutableStateOf(seed)
    var replies by mutableStateOf<List<Comment>>(seed?.replies.orEmpty())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    /** 3 热门 / 2 时间。楼中楼接口按 like 排序时上层自排。 */
    var sortMode by mutableIntStateOf(3)
    var nextReplyPage by mutableStateOf<Int?>(null)
        private set
    private var retryReset = false
    private var loadGen = 0

    private val drafts = mutableStateMapOf<Long, String>()
    var draft: String
        get() = drafts[replyTarget?.rpid ?: rootRpid].orEmpty()
        set(value) {
            val key = replyTarget?.rpid ?: rootRpid
            if (value.isEmpty()) drafts.remove(key) else drafts[key] = value
        }
    var sending by mutableStateOf(false)
    var replyTarget by mutableStateOf<Comment?>(null)
    var toast by mutableStateOf<String?>(null)

    init {
        loadPage(reset = true)
        if (root == null) {
            // 从导航栈恢复（无种子）时反查根评论：主列表按页找，最多翻 5 页兜底。
            viewModelScope.launch {
                var cursor = 0
                repeat(5) {
                    val page = AppGraph.repo.comments(aid, cursor).getOrNull() ?: return@launch
                    val hit = page.items.firstOrNull { it.rpid == rootRpid }
                    if (hit != null) {
                        root = hit
                        return@launch
                    }
                    cursor = page.next ?: return@launch
                }
            }
        }
    }

    fun switchSort(mode: Int) {
        if (sortMode == mode) return
        sortMode = mode
        // 已有回复立即按新排序重排，不用等网络；分页拉取继续补齐。
        replies = sortReplies(replies)
    }

    private fun sortReplies(list: List<Comment>): List<Comment> = when (sortMode) {
        3 -> list.sortedByDescending { it.like }
        else -> list.sortedByDescending { it.rpid }
    }

    fun loadNextPage(page: Int) {
        if (error == null && nextReplyPage == page) loadPage(reset = false)
    }

    fun retryPage() = loadPage(reset = retryReset)

    fun loadPage(reset: Boolean) {
        if (aid <= 0 || rootRpid <= 0) return
        if (loading && !reset) return
        val next = if (reset) 1 else nextReplyPage ?: return
        val token = if (reset) ++loadGen else loadGen
        loading = true
        error = null
        viewModelScope.launch {
            AppGraph.repo.replies(aid, rootRpid, next)
                .onSuccess { got ->
                    if (token != loadGen) return@onSuccess
                    val loaded = if (reset) got else got.appendTo(replies)
                    replies = sortReplies(loaded.items)
                    nextReplyPage = loaded.next
                }
                .onFailure {
                    if (token != loadGen) return@onFailure
                    retryReset = reset
                    error = it.message ?: "回复加载失败"
                }
            if (token == loadGen) loading = false
        }
    }

    private val reacting = mutableSetOf<Long>()

    private fun applyReaction(source: Comment) {
        if (root?.rpid == source.rpid) root = root?.withReactionFrom(source)
        replies = replies.updateReaction(source)
    }

    private fun patch(target: Comment, like: Boolean) {
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "请先登录"
            return
        }
        if (!reacting.add(target.rpid)) return
        val updated = target.toggleReaction(like)
        val turningOn = if (like) updated.liked else updated.disliked
        applyReaction(updated)
        viewModelScope.launch {
            val result = if (like) {
                AppGraph.repo.commentLike(aid, target.rpid, turningOn)
            } else {
                AppGraph.repo.commentDislike(aid, target.rpid, turningOn)
            }
            result.onFailure {
                applyReaction(target)
                toast = it.message ?: "操作失败"
            }
            reacting.remove(target.rpid)
        }
    }

    fun like(target: Comment) = patch(target, like = true)
    fun dislike(target: Comment) = patch(target, like = false)

    fun send() {
        val sentDraft = draft
        val parent = replyTarget?.rpid ?: rootRpid
        if (sentDraft.isBlank() || sending) return
        if (!AppGraph.repo.session.value.loggedIn) {
            toast = "请先登录后再回复"
            return
        }
        sending = true
        viewModelScope.launch {
            AppGraph.repo.postComment(
                aid, sentDraft.trim(), root = rootRpid, parent = parent,
            ).onSuccess {
                if (drafts[parent] == sentDraft) {
                    drafts.remove(parent)
                    if ((replyTarget?.rpid ?: rootRpid) == parent) replyTarget = null
                }
                toast = "已回复"
                loadPage(reset = true)
            }.onFailure { toast = it.message ?: "回复失败" }
            sending = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentDetailRoute(
    aid: Long,
    rootRpid: Long,
    seed: Comment?,
    onBack: () -> Unit,
    onSpace: (Long) -> Unit,
    onVideo: (VideoItem) -> Unit,
    vm: CommentDetailViewModel = accountViewModel(key = "cd-$aid-$rootRpid") {
        CommentDetailViewModel(aid, rootRpid, seed)
    },
) {
    RegisterPageRefresh { vm.loadPage(reset = true) }
    val commentFocus = rememberCommentComposerFocus()
    val replyTo: (Long, Comment) -> Unit = { _, target ->
        vm.replyTarget = target
        commentFocus.request()
    }
    val deletion = rememberCommentDeletion(aid)
    val deletedIds = deletion?.deletedIds.orEmpty()
    val rootDeleted = rootRpid in deletedIds
    LaunchedEffect(deletedIds, rootRpid) {
        if (rootRpid in deletedIds) onBack()
        if (vm.replyTarget?.rpid in deletedIds) vm.replyTarget = null
    }
    if (rootDeleted) return
    val visibleReplies = deletion.visibleComments(vm.replies)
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
    val openExternal = rememberExternalLinkOpener("评论回复", aid)
    val openLink: (String, String?) -> Unit = { url, bvid ->
        if (bvid != null) onVideo(VideoItem(bvid = bvid)) else openExternal(url)
    }
    Scaffold(topBar = {
        AliStagePageHeader("评论详情", onBack = onBack) {
            AliStageIconButton(
                Icons.Filled.Refresh, "刷新回复", { vm.loadPage(reset = true) }, enabled = !vm.loading,
            )
        }
    }) { padding ->
        AliStageBody(Modifier.padding(padding).imePadding(), maxWidth = 820.dp) {
            val detailState = androidx.compose.foundation.lazy.rememberLazyListState()
            val viewport = remember { LayoutBoundsHolder() }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth()
                    .layoutBounds(viewport)
                    .smoothWheelScroll(detailState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                state = detailState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                vm.root?.let { rootComment ->
                    item(key = "root") {
                        AliStagePanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                            CommentBlock(
                                comment = rootComment,
                                replies = emptyList(),
                                rootRpid = rootRpid,
                                onSpace = onSpace,
                                onLike = vm::like,
                                onDislike = vm::dislike,
                                onReply = replyTo,
                                onExpand = null,
                                onPreviewImage = { urls, index, name -> preview = Triple(urls, index, name) },
                                onOpenLink = openLink,
                                deletion = deletion,
                            )
                        }
                    }
                }
                stickyHeader(key = "sort") {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AliStageTabs(
                            labels = listOf("热门", "最新"),
                            selected = if (vm.sortMode == 3) 0 else 1,
                            onSelect = { index ->
                                val mode = if (index == 0) 3 else 2
                                if (mode != vm.sortMode) {
                                    val headerIndex = if (vm.root == null) 0 else 1
                                    if (detailState.firstVisibleItemIndex > headerIndex) detailState.requestScrollToItem(headerIndex)
                                    vm.switchSort(mode)
                                }
                            },
                            modifier = Modifier.widthIn(max = 220.dp).weight(1f, fill = false),
                            floating = true,
                        )
                        Text(
                            if (vm.nextReplyPage != null || vm.loading || vm.error != null) "已加载 ${visibleReplies.size} 条"
                            else "${visibleReplies.size} 条回复",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
                itemsIndexed(visibleReplies, key = { _, reply -> reply.rpid }) { _, reply ->
                    Column(
                        Modifier.fillMaxWidth().animateItem()
                            .aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.medium)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        CommentBlock(
                            comment = reply,
                            replies = emptyList(),
                            rootRpid = rootRpid,
                            onSpace = onSpace,
                            onLike = vm::like,
                            onDislike = vm::dislike,
                            onReply = replyTo,
                            onExpand = null,
                            onPreviewImage = { urls, index, name -> preview = Triple(urls, index, name) },
                            nested = true,
                            onOpenLink = openLink,
                            deletion = deletion,
                        )
                    }
                }
                when {
                    vm.loading || vm.nextReplyPage != null || vm.error != null -> item(key = "more") {
                        BiliAutoPaginationFooter(
                            viewport = viewport,
                            nextPage = vm.nextReplyPage,
                            loading = vm.loading,
                            error = vm.error,
                            onLoadMore = vm::loadNextPage,
                            onRetry = vm::retryPage,
                        )
                    }
                    visibleReplies.isEmpty() -> item(key = "empty") {
                        BiliEmptyState("暂无回复", icon = Icons.AutoMirrored.Filled.Comment)
                    }
                }
                item(key = "bottom") { Spacer(Modifier.height(8.dp)) }
            }
            CommentComposer(
                draft = vm.draft,
                onDraft = { vm.draft = it },
                replyingTo = vm.replyTarget?.name?.ifBlank { "用户" },
                quote = vm.replyTarget?.message?.ifBlank { "图片" },
                sending = vm.sending,
                focus = commentFocus,
                onCancelReply = { vm.replyTarget = null },
                onSend = vm::send,
            )
        }
    }
}
