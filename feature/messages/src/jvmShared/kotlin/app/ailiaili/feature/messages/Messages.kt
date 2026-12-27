package app.ailiaili.feature.messages

import app.ailiaili.core.designsystem.BrowseRow
import app.ailiaili.core.designsystem.StageLazyColumn
import app.ailiaili.core.designsystem.StageOverlay
import app.ailiaili.core.designsystem.StageAction
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.data.BiliRepository
import app.ailiaili.core.data.ImportTooLarge
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.BiliTextButton
import app.ailiaili.core.designsystem.QuickActions
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageDialog
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.AliTabContent
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliBadgeTone
import app.ailiaili.core.designsystem.BiliEmptyState
import app.ailiaili.core.designsystem.BiliErrorState
import app.ailiaili.core.designsystem.BiliHeaderAction
import app.ailiaili.core.designsystem.BiliLoadingState
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.BiliSearchField
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.LocalAliChannelPage
import app.ailiaili.core.designsystem.LocalShellDockClearance
import app.ailiaili.core.designsystem.LocalWheelSpeed
import app.ailiaili.core.designsystem.LocalWindowForm
import app.ailiaili.core.designsystem.RegisterPageRefresh
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.model.MessageCounts
import app.ailiaili.core.model.MsgItem
import app.ailiaili.core.model.MsgSession
import app.ailiaili.core.model.Session
import app.ailiaili.core.model.NoticeKind
import app.ailiaili.core.model.UrlHit
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ChatViewModel(
    private val talkerId: Long,
    private val repo: BiliRepository = AppGraph.repo,
    private val inbox: InboxViewModel? = null,
) : ViewModel() {
    private val outbox = inbox?.outbox ?: MessageOutbox(repo, viewModelScope)
    internal val failures get() = outbox.failures(talkerId)
    private val account = repo.session.value.accountKey
    private fun currentSender() = repo.session.value.takeIf { account != null && account == it.accountKey }
    private fun activeAccount() = currentSender() != null
    internal val history = MessagePager(viewModelScope, MsgItem::seqno, true, ::activeAccount) { cursor ->
        repo.msgHistory(talkerId, cursor)
    }
    val items get() = history.items
    private var fieldValue by mutableStateOf(inbox?.drafts?.get(talkerId).orEmpty().let {
        TextFieldValue(it, TextRange(it.length))
    })
    var input: TextFieldValue
        get() = fieldValue
        set(value) {
            fieldValue = value
            inbox?.updateDraft(talkerId, value.text)
        }
    var draft: String
        get() = input.text
        set(value) { input = TextFieldValue(value, TextRange(value.length)) }
    val loading get() = history.loading
    val error get() = history.error
    val sending get() = outbox.sending(talkerId)
    var emotes by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    var emotesLoading by mutableStateOf(false)
        private set
    var emoteError by mutableStateOf<String?>(null)
        private set
    private var emotesLoaded = false
    var emoteOpen by mutableStateOf(false)
    private var picking by mutableStateOf(false)
    val uploading get() = picking || outbox.uploading(talkerId)
    internal var acknowledgedSeqno by mutableLongStateOf(0L)
        private set
    fun reload() = history.refresh()

    internal suspend fun acknowledge(latest: Long): Boolean {
        if (!activeAccount() || latest <= acknowledgedSeqno || latest != items.firstOrNull()?.seqno) return false
        if (repo.ackMsg(talkerId, latest).isFailure || !activeAccount()) return false
        acknowledgedSeqno = maxOf(acknowledgedSeqno, latest)
        return true
    }

    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || sending || uploading) return
        val sender = currentSender() ?: return
        draft = ""
        deliver(OutgoingMessage.Text(text), sender)
    }

    internal fun retry(failure: FailedMessage) {
        if (sending || uploading || failure !in failures) return
        val sender = currentSender() ?: return
        dismiss(failure)
        deliver(failure.message, sender)
    }

    internal fun dismiss(failure: FailedMessage) {
        outbox.dismiss(talkerId, failure)
    }

    private fun deliver(message: OutgoingMessage, sender: Session) {
        val accepted = outbox.deliver(talkerId, message, sender) { if (activeAccount()) reload() }
        if (!accepted) QuickActions.showToast("待发送图片已达上限，请先重试或移除未发送的图片")
    }

    fun toggleEmotes() {
        emoteOpen = !emoteOpen
        if (emoteOpen) loadEmotes()
    }

    fun loadEmotes() {
        if (emotesLoaded || emotesLoading || !activeAccount()) return
        emotesLoading = true
        emoteError = null
        viewModelScope.launch {
            repo.msgEmotes().onSuccess { result ->
                emotes = result.distinctBy { it.first }.filter { it.first.isNotBlank() && it.second.isNotBlank() }
                emotesLoaded = true
            }.onFailure { emoteError = it.message ?: "表情加载失败" }
            emotesLoading = false
        }
    }

    fun insertEmote(code: String) {
        val selection = input.selection
        val text = input.text.replaceRange(selection.min, selection.max, code)
        input = TextFieldValue(text, TextRange(selection.min + code.length))
    }

    fun sendImage() {
        if (sending || uploading) return
        val sender = currentSender() ?: return
        picking = true
        viewModelScope.launch {
            val picked = try {
                app.ailiaili.core.data.pickImage()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ImportTooLarge) {
                QuickActions.showToast(e.message.orEmpty())
                null
            } catch (_: Exception) {
                QuickActions.showToast("无法读取图片，请重新选择")
                null
            } finally {
                picking = false
            }
            if (picked != null && activeAccount()) deliver(OutgoingMessage.Image(picked), sender)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MessagesRoute(
    onBack: () -> Unit,
    onOpen: (MsgSession) -> Unit,
    onLogin: () -> Unit,
    counts: MessageCounts?,
    visible: Boolean,
    onOpenLink: (UrlHit) -> Unit,
    onRead: () -> Unit,
    vm: InboxViewModel = rememberInbox(),
) {
    val session by vm.session.collectAsState()
    val focused = LocalWindowInfo.current.isWindowFocused
    val inbox = vm.inbox
    var opened by remember(vm) { mutableStateOf<MsgSession?>(null) }
    var notice by rememberSaveable(session.accountKey) { mutableStateOf<NoticeKind?>(null) }
    var external by remember(vm) { mutableStateOf<BrowserNotice?>(null) }
    var composing by remember(vm) { mutableStateOf(false) }
    val kind = notice
    val picked = opened
    val currentRead by rememberUpdatedState(onRead)
    val refresh = {
        inbox.refresh()
        if (kind == null) currentRead() else vm.notices.getValue(kind).refresh { currentRead() }
    }
    if (visible && session.loggedIn) RegisterPageRefresh(refresh)
    LaunchedEffect(vm, session.loggedIn, visible, focused) {
        if (!visible || !session.loggedIn) return@LaunchedEffect
        if (focused) currentRead()
        inbox.refresh(quiet = inbox.items.isNotEmpty())
        while (focused) {
            delay(30_000)
            inbox.refresh(quiet = true)
        }
    }
    LaunchedEffect(vm, kind, visible, session.loggedIn) {
        if (visible && session.loggedIn && kind != null) vm.notices.getValue(kind).refresh { currentRead() }
    }
    BackHandler(enabled = visible && external == null && (picked != null || kind != null)) {
        opened = null
        notice = null
    }
    StageOverlay(external) { destination -> ConfirmNoticeLink(destination) { external = null } }
    AliStageDialog(visible = composing,
        onDismissRequest = { composing = false },
        heading = "发起私信",
        text = { NewConversation(vm) { composing = false; onOpen(it) } },
        primary = StageAction("取消") { composing = false },
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = LocalWindowForm.current.useRail && maxWidth >= 740.dp
        val inboxWidth = (maxWidth * .38f).coerceIn(308.dp, 408.dp)
        Scaffold(
            topBar = {
                AliStagePageHeader("消息", onBack = onBack, globalSearch = false) {
                    if (session.loggedIn) {
                        if (!wide && kind == null) {
                            BiliHeaderAction(Icons.Filled.Edit, "发起私信", { composing = true }, showLabel = true)
                        }
                        AliStageIconButton(Icons.Filled.Refresh, "刷新消息", refresh, enabled = !inbox.loading)
                    }
                }
            },
        ) { padding ->
            if (!session.loggedIn) {
                AliStageNotice(
                    "登录后查看消息", "与 UP 主和好友私聊，查看回复、提及和点赞。", Icons.Filled.Email,
                    modifier = Modifier.padding(padding),
                    actionLabel = "登录哔哩哔哩", onAction = onLogin,
                )
            } else Box(Modifier.fillMaxSize().padding(padding)) {
                val dock = LocalShellDockClearance.current ?: 0.dp
                val state = rememberLazyListState()
                val overviewState = rememberLazyListState()
                var filter by rememberSaveable(session.accountKey) { mutableStateOf(InboxFilter.All) }
                var query by remember(vm) { mutableStateOf("") }
                val openSession: (MsgSession) -> Unit = {
                    notice = null
                    if (wide) opened = it else onOpen(it)
                }
                val categories: @Composable () -> Unit = {
                    NoticeCategories(counts, compact = !wide, onNotice = { notice = it; opened = null }, onSystem = { external = BrowserNotice.System })
                }
                val conversations: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier) {
                        if (!wide) categories()
                        InboxList(
                            vm, state, filter, query, picked?.talkerId, dock, openSession,
                            onFilter = { filter = it; state.requestScrollToItem(0) },
                            onQuery = { query = it; state.requestScrollToItem(0) },
                        )
                    }
                }
                val details: @Composable () -> Unit = {
                    when {
                        picked != null -> key(picked.talkerId) {
                            CompositionLocalProvider(LocalAliChannelPage provides false) {
                                ChatRoute(
                                    picked.talkerId, picked.name, onBack = { opened = null },
                                    face = picked.face, visible = visible && wide,
                                    onOpenLink = onOpenLink,
                                    onRead = { inbox.refresh(); currentRead() },
                                    inbox = vm,
                                )
                            }
                        }
                        kind != null -> key(kind) {
                            NoticeList(
                                kind, vm.notices.getValue(kind), dock,
                                onBack = { notice = null }, onOpenLink = onOpenLink,
                                onWeb = { external = BrowserNotice.forKind(kind) },
                                onRefresh = { vm.notices.getValue(kind).refresh { currentRead() } },
                            )
                        }
                        else -> MessageOverview(vm, overviewState, categories, openSession, onOpenLink)
                    }
                }
                LaunchedEffect(wide, picked?.talkerId) {
                    if (!wide && picked != null) {
                        opened = null
                        onOpen(picked)
                    }
                }
                if (wide) {
                    Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        conversations(Modifier.width(inboxWidth).fillMaxHeight().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large))
                        Box(Modifier.weight(1f).fillMaxHeight().aliMaterial(AliMaterial.Panel, MaterialTheme.shapes.large)) { details() }
                    }
                } else {
                    AliStageBody(maxWidth = 700.dp) {
                        if (kind == null) conversations(Modifier.fillMaxSize()) else details()
                    }
                }
            }
        }
    }
}

@Composable
internal fun rememberInbox() = app.ailiaili.core.designsystem.accountViewModel(key = "inbox") { InboxViewModel() }

@Composable
private fun InboxList(
    vm: InboxViewModel,
    state: LazyListState,
    filter: InboxFilter,
    query: String,
    selected: Long?,
    dock: Dp,
    onOpen: (MsgSession) -> Unit,
    onFilter: (InboxFilter) -> Unit,
    onQuery: (String) -> Unit,
) {
    val inbox = vm.inbox
    val drafts = vm.drafts.toMap()
    val sessions = vm.conversations
    val shown = remember(sessions, filter, query, drafts) { sessions.matching(filter, query, drafts) }
    val unread = inbox.items.count { it.unread > 0 }
    Column(Modifier.fillMaxSize().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BiliSearchField(
            query, onQuery, null, "搜昵称、UID 或最近消息", Modifier.padding(horizontal = 12.dp),
            accessibilityLabel = "搜索私信",
        )
        AliStageTabs(
            labels = InboxFilter.entries.map { tab ->
                val count = when (tab) {
                    InboxFilter.All -> 0
                    InboxFilter.Unread -> unread
                    InboxFilter.Drafts -> drafts.size
                }
                if (count == 0) tab.label else "${tab.label} $count"
            },
            selected = filter.ordinal, onSelect = { onFilter(InboxFilter.entries[it]) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        AliTabContent(filter, Modifier.weight(1f)) {
            LoadBox(inbox.loading, inbox.error, sessions.isEmpty() && inbox.next == null, "暂无私信", { inbox.refresh() },
                onRefresh = { inbox.refresh() }, refreshEnabled = !inbox.paging) {
                StageLazyColumn(
                    state = state,
                    modifier = Modifier.fillMaxSize().smoothWheelScroll(state, LocalWheelSpeed.current),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 10.dp + dock),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (shown.isEmpty()) item {
                        val label = when {
                            query.isNotBlank() -> "已加载的会话中没有匹配项"
                            filter == InboxFilter.Drafts -> "暂无草稿"
                            else -> "没有未读私信"
                        }
                        BiliEmptyState(label, Modifier.fillParentMaxWidth(), action = {
                            if (query.isNotEmpty()) BiliTextButton({ onQuery("") }) { Text("清空搜索") }
                            else BiliTextButton({ onFilter(InboxFilter.All) }) { Text("查看全部私信") }
                        })
                    }
                    items(shown, key = { it.talkerId }) { item ->
                        SessionRow(item, { onOpen(item) }, Modifier, selected == item.talkerId, drafts[item.talkerId])
                    }
                    if (inbox.error != null) item { BiliPaginationFooter(inbox.loading, inbox.error, { inbox.refresh() }, retryLabel = "刷新私信") }
                    if (inbox.next != null && filter != InboxFilter.Drafts) item {
                        BiliPaginationFooter(inbox.paging, inbox.pageError, inbox::more, retryLabel = "重试加载会话")
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: MsgSession,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    draft: String? = null,
) {
    val unread = session.unread > 0
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (selected) colors.secondaryContainer else colors.surface, aliSpring(AliSpring.Snappy))
    val name = session.name.ifBlank { "UID ${session.talkerId}" }
    BrowseRow(
        modifier.fillMaxWidth().semantics {
            if (selected) this.selected = true
            if (unread) stateDescription = "${session.unread} 条未读"
        },
        onClick = onClick, color = fill, shape = MaterialTheme.shapes.large,
        padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(session.face, name, 42.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (session.timeText.isNotBlank()) {
                    Text(
                        session.timeText,
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    draft?.let { "[草稿] $it" } ?: session.preview.ifBlank { "[消息]" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        draft != null -> colors.primary
                        unread -> colors.onSurface
                        else -> colors.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unread) {
                    BiliBadge(
                        text = if (session.unread > 99) "99+" else "${session.unread}",
                        modifier = Modifier.padding(start = 8.dp),
                        tone = BiliBadgeTone.Accent,
                        style = BiliBadgeStyle.Solid,
                    )
                }
            }
        }
    }
}

@Composable
internal fun Avatar(face: String, name: String, size: Dp) {
    if (face.isNotBlank()) {
        AsyncImage(
            model = app.ailiaili.core.model.cdnThumb(face, (size.value * 2).toInt()),
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            Modifier
                .size(size)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.take(1).ifBlank { "私" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun ChatRoute(
    talkerId: Long,
    name: String,
    onBack: () -> Unit,
    visible: Boolean,
    onOpenLink: (UrlHit) -> Unit,
    face: String = "",
    onRead: () -> Unit = {},
    inbox: InboxViewModel = rememberInbox(),
) {
    val vm = app.ailiaili.core.designsystem.pageViewModel(key = "chat-$talkerId") {
        ChatViewModel(talkerId, inbox = inbox)
    }
    var preview by remember(vm) { mutableStateOf<String?>(null) }
    var searching by remember(vm) { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    val active = visible && focused && preview == null
    if (visible) RegisterPageRefresh(vm::reload)
    LaunchedEffect(vm, active) {
        if (!active) return@LaunchedEffect
        vm.history.refresh(quiet = vm.items.isNotEmpty())
        while (true) {
            delay(18_000)
            vm.history.refresh(quiet = true)
        }
    }
    BackHandler(enabled = visible && searching) { searching = false }
    val emoteMap = remember(vm.emotes) { vm.emotes.toMap() }
    val needsEmotes = remember(vm.items) { vm.items.any { '[' in it.text } }
    LaunchedEffect(vm, needsEmotes) { if (needsEmotes) vm.loadEmotes() }
    BackHandler(enabled = vm.emoteOpen) { vm.toggleEmotes() }
    preview?.let { url ->
        app.ailiaili.core.designsystem.AvatarPreviewDialog(
            url = url,
            name = name.ifBlank { "图片消息" },
            onDismiss = { preview = null },
            onSaved = { preview = null },
        )
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            AliStagePageHeader(
                name.ifBlank { "私信" }, onBack = onBack,
                subtitle = "UID $talkerId",
            ) {
                if (vm.items.isNotEmpty()) AliStageIconButton(
                    if (searching) Icons.Filled.Close else Icons.Filled.Search,
                    if (searching) "关闭查找" else "查找聊天记录",
                    { searching = !searching }, selected = searching,
                )
                AliStageIconButton(Icons.Filled.Refresh, "刷新聊天", vm::reload, enabled = !vm.loading)
                val avatar = face.ifBlank { inbox.conversations.find { it.talkerId == talkerId }?.face.orEmpty() }
                val interaction = remember { MutableInteractionSource() }
                Box(Modifier.clip(CircleShape).aliControlFeedback(interaction)
                    .clickable(interaction, indication = null, role = Role.Button, onClickLabel = "查看个人空间") { onOpenLink(UrlHit.Space(talkerId)) }) {
                    Avatar(avatar, name, 36.dp)
                }
            }
        },
    ) { padding ->
        AliStageBody(Modifier.padding(padding).imePadding(), maxWidth = 760.dp) {
            Box(Modifier.weight(1f)) {
                if (vm.loading && vm.items.isEmpty()) {
                    BiliLoadingState(
                        modifier = Modifier.align(Alignment.Center),
                        label = "正在加载聊天记录…",
                    )
                } else if (vm.items.isEmpty() && vm.error != null) {
                    BiliErrorState(
                        message = vm.error.orEmpty(),
                        onRetry = vm::reload,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else if (vm.items.isEmpty()) {
                    AliStageNotice(
                        title = "还没有聊天记录",
                        message = "发条消息打个招呼。",
                        icon = Icons.Filled.Email,
                    )
                } else {
                    key(vm) {
                        ConversationHistory(
                            vm, emoteMap, searching, active, onRead, onOpenLink, onPreview = { preview = it },
                        )
                    }
                }
            }
            if (vm.items.isNotEmpty() && vm.error != null) {
                BiliPaginationFooter(vm.loading, vm.error, vm::reload, retryLabel = "重新加载记录")
            }
            if (vm.failures.isNotEmpty()) {
                StageLazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp)) {
                    items(vm.failures) { failure ->
                        val label = when (val message = failure.message) {
                            is OutgoingMessage.Text -> message.value
                            is OutgoingMessage.Image -> message.file.name
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "发送失败 · $label\n${failure.reason}", Modifier.weight(1f), maxLines = 2,
                                overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.error,
                            )
                            BiliTextButton(onClick = { vm.retry(failure) }, enabled = !vm.sending && !vm.uploading) { Text("重新发送") }
                            BiliTextButton(onClick = { vm.dismiss(failure) }) { Text("移除") }
                        }
                    }
                }
            }
            ChatInputBar(
                draft = vm.input,
                onDraft = { vm.input = it },
                sending = vm.sending,
                onSend = vm::send,
                emotes = vm.emotes,
                emoteOpen = vm.emoteOpen,
                emotesLoading = vm.emotesLoading,
                emoteError = vm.emoteError,
                onRetryEmotes = vm::loadEmotes,
                onToggleEmotes = vm::toggleEmotes,
                onPickEmote = vm::insertEmote,
                uploading = vm.uploading,
                onSendImage = vm::sendImage,
            )
        }
    }
}
