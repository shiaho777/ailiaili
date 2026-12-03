package app.ailiaili.feature.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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
import app.ailiaili.core.data.PickedImage
import app.ailiaili.core.designsystem.AliStageBody
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStageNotice
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStageTabs
import app.ailiaili.core.designsystem.BiliBadge
import app.ailiaili.core.designsystem.BiliBadgeStyle
import app.ailiaili.core.designsystem.BiliErrorState
import app.ailiaili.core.designsystem.BiliLoadingState
import app.ailiaili.core.designsystem.BiliPaginationFooter
import app.ailiaili.core.designsystem.LoadBox
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.smoothWheelScroll
import app.ailiaili.core.designsystem.withItemMotion
import app.ailiaili.core.model.MsgItem
import app.ailiaili.core.model.MsgSession
import coil3.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class InboxViewModel : ViewModel() {
    var items by mutableStateOf<List<MsgSession>>(emptyList())
    var loading by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    private var request: Job? = null
    fun reload() {
        val account = AppGraph.repo.session.value
        if (!account.loggedIn) return
        request?.cancel()
        loading = true
        error = null
        request = viewModelScope.launch {
            val result = AppGraph.repo.messages()
            if (!isActive || account.dedeUserId != AppGraph.repo.session.value.dedeUserId) return@launch
            result.onSuccess { items = it }.onFailure { error = it.message ?: "私信加载失败" }
            loading = false
        }
    }
}

internal sealed interface OutgoingMessage {
    data class Text(val value: String) : OutgoingMessage
    data class Image(val file: PickedImage) : OutgoingMessage
}

internal class FailedMessage(val message: OutgoingMessage, val reason: String)

class ChatViewModel(
    private val talkerId: Long,
    private val repo: BiliRepository = AppGraph.repo,
) : ViewModel() {
    internal var failures by mutableStateOf(emptyList<FailedMessage>())
        private set
    private var historyJob: Job? = null
    private val account = repo.session.value.dedeUserId
    private fun activeAccount() = account == repo.session.value.dedeUserId
    var items by mutableStateOf<List<MsgItem>>(emptyList())
    var input by mutableStateOf(TextFieldValue())
    var draft: String
        get() = input.text
        set(value) { input = TextFieldValue(value, TextRange(value.length)) }
    var loading by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    var sending by mutableStateOf(false)
    var emotes by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    var emotesLoading by mutableStateOf(false)
        private set
    var emoteError by mutableStateOf<String?>(null)
        private set
    private var emotesLoaded = false
    var emoteOpen by mutableStateOf(false)
    var uploading by mutableStateOf(false)
    var acknowledgedSeqno by mutableLongStateOf(0L)
        private set
    fun reload() {
        loading = true
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            val result = repo.msgHistory(talkerId)
            if (!isActive) return@launch
            if (!activeAccount()) {
                loading = false
                return@launch
            }
            result
                .onSuccess { got ->
                    items = got
                    error = null
                    // 已读回执：推到最新一条，服务端未读数才会清。尽力而为，失败静默。
                    got.maxOfOrNull { it.seqno }?.takeIf { it > acknowledgedSeqno }?.let { latest ->
                        repo.ackMsg(talkerId, latest).onSuccess { acknowledgedSeqno = latest }
                    }
                }
                .onFailure { error = it.message ?: "聊天记录加载失败" }
            loading = false
        }
    }
    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || sending || uploading || !activeAccount()) return
        draft = ""
        deliver(OutgoingMessage.Text(text))
    }

    internal fun retry(failure: FailedMessage) {
        if (sending || uploading || failure !in failures || !activeAccount()) return
        dismiss(failure)
        deliver(failure.message)
    }

    internal fun dismiss(failure: FailedMessage) {
        failures = failures - failure
    }

    private fun deliver(message: OutgoingMessage) {
        sending = message is OutgoingMessage.Text
        uploading = message is OutgoingMessage.Image
        viewModelScope.launch {
            val result = when (message) {
                is OutgoingMessage.Text -> repo.sendMsg(talkerId, message.value)
                is OutgoingMessage.Image -> repo.sendMsgImage(talkerId, message.file.bytes, message.file.name)
            }
            result.onSuccess { if (activeAccount()) reload() }.onFailure {
                failures = failures + FailedMessage(message, it.message ?: "发送失败")
            }
            sending = false
            uploading = false
        }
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
        uploading = true
        viewModelScope.launch {
            val picked = runCatching { app.ailiaili.core.data.pickImage() }.getOrNull()
            uploading = false
            if (picked != null && activeAccount()) deliver(OutgoingMessage.Image(picked))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesRoute(
    onBack: () -> Unit,
    onOpen: (MsgSession) -> Unit,
    onLogin: () -> Unit,
    vm: InboxViewModel = app.ailiaili.core.designsystem.accountViewModel(key = "inbox") { InboxViewModel() },
) {
    app.ailiaili.core.designsystem.RegisterPageRefresh(vm::reload)
    val session by AppGraph.repo.session.collectAsState()
    LaunchedEffect(vm, session.loggedIn) { if (session.loggedIn) vm.reload() }
    var unreadOnly by rememberSaveable(session.dedeUserId) { mutableStateOf(false) }
    var opened by remember(session.dedeUserId) { mutableStateOf<MsgSession?>(null) }
    val shown = remember(vm.items, unreadOnly) { if (unreadOnly) vm.items.filter { it.unread > 0 } else vm.items }
    Scaffold(
        topBar = {
            AliStagePageHeader("消息", onBack = onBack) {
                if (session.loggedIn) {
                    TextButton(onClick = { app.ailiaili.core.data.openUrl("https://message.bilibili.com/#/reply") }) {
                        Text("站内通知")
                    }
                    AliStageIconButton(Icons.Filled.Refresh, "刷新私信", vm::reload, enabled = !vm.loading)
                }
            }
        },
    ) { padding ->
        if (!session.loggedIn) {
            AliStageNotice(
                "私信", "登录后查看与 UP 主和好友的对话。", Icons.Filled.Email,
                modifier = Modifier.padding(padding),
                actionLabel = "登录哔哩哔哩", onAction = onLogin,
            )
        } else {
            val wide = app.ailiaili.core.designsystem.LocalWindowForm.current.width >= 840.dp
            LaunchedEffect(wide, opened?.talkerId) {
                if (!wide) opened?.let {
                    opened = null
                    onOpen(it)
                }
            }
            val inboxState = rememberLazyListState()
            val inbox: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier.fillMaxSize()) {
                    AliStageTabs(
                        labels = listOf("全部私信", "未读"),
                        selected = if (unreadOnly) 1 else 0,
                        onSelect = {
                            if (unreadOnly != (it == 1)) {
                                unreadOnly = it == 1
                                inboxState.requestScrollToItem(0)
                            }
                        },
                        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 6.dp),
                    )
                    LoadBox(
                        vm.loading, vm.error, shown.isEmpty(),
                        if (unreadOnly) "没有未读私信" else "没有私信",
                        vm::reload,
                    ) {
                        LazyColumn(
                            state = inboxState,
                            modifier = Modifier.fillMaxSize()
                                .smoothWheelScroll(inboxState, app.ailiaili.core.designsystem.LocalWheelSpeed.current),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            items(shown, key = { it.talkerId }) { item ->
                                SessionRow(
                                    item,
                                    onClick = { if (wide) opened = item else onOpen(item) },
                                    modifier = Modifier.withItemMotion { animateItem() },
                                    selected = wide && opened?.talkerId == item.talkerId,
                                )
                            }
                            if (vm.error != null) {
                                item(key = "refresh-error") {
                                    BiliPaginationFooter(false, vm.error, vm::reload, retryLabel = "重新加载会话")
                                }
                            }
                        }
                    }
                }
            }
            if (wide) {
                Row(
                    Modifier.fillMaxSize().padding(padding).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val shape = RoundedCornerShape(16.dp)
                    inbox(Modifier.width(312.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow))
                    Box(
                        Modifier.weight(1f).fillMaxSize().clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    ) {
                        val picked = opened
                        if (picked == null) {
                            AliStageNotice("选择一个会话", null, Icons.Filled.Email)
                        } else {
                            androidx.compose.runtime.key(picked.talkerId) {
                                ChatRoute(
                                    picked.talkerId,
                                    picked.name,
                                    onBack = { opened = null },
                                    face = picked.face,
                                    onRead = {
                                        if (vm.items.any { it.talkerId == picked.talkerId && it.unread > 0 }) vm.reload()
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                AliStageBody(Modifier.padding(padding), maxWidth = 700.dp) {
                    inbox(Modifier)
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
) {
    val interaction = remember { MutableInteractionSource() }
    val unread = session.unread > 0
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val name = session.name.ifBlank { "UID ${session.talkerId}" }
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surfaceContainerLow)
            .aliControlFeedback(interaction, leadingMark = true)
            .semantics {
                if (selected) this.selected = true
                if (unread) stateDescription = "${session.unread} 条未读"
            }
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(session.face, name, 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (session.timeText.isNotBlank()) {
                    Text(
                        session.timeText,
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    session.preview.ifBlank { "[消息]" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unread) {
                    BiliBadge(
                        text = if (session.unread > 99) "99+" else "${session.unread}",
                        modifier = Modifier.padding(start = 8.dp),
                        style = BiliBadgeStyle.Solid,
                    )
                }
            }
        }
    }
}

@Composable
private fun Avatar(face: String, name: String, size: Dp) {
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
                name.take(1),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun ChatRoute(talkerId: Long, name: String, onBack: () -> Unit, face: String = "", onRead: (() -> Unit)? = null) {
    val vm = app.ailiaili.core.designsystem.accountViewModel(key = "chat-$talkerId") { ChatViewModel(talkerId) }
    app.ailiaili.core.designsystem.RegisterPageRefresh(vm::reload)
    LaunchedEffect(vm) { vm.reload() }
    LaunchedEffect(vm, vm.acknowledgedSeqno) { if (vm.acknowledgedSeqno > 0) onRead?.invoke() }
    var preview by remember(vm) { mutableStateOf<String?>(null) }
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
                subtitle = if (name.isBlank()) null else ({ Text("私信") }),
            ) {
                Avatar(face, name, 36.dp)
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
                    androidx.compose.runtime.key(vm) { ConversationHistory(vm.items, emoteMap, onPreview = { preview = it }) }
                }
            }
            if (vm.items.isNotEmpty() && vm.error != null) {
                BiliPaginationFooter(vm.loading, vm.error, vm::reload, retryLabel = "重新加载记录")
            }
            if (vm.failures.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp)) {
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
                            TextButton(onClick = { vm.retry(failure) }, enabled = !vm.sending && !vm.uploading) { Text("重新发送") }
                            TextButton(onClick = { vm.dismiss(failure) }) { Text("移除") }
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
