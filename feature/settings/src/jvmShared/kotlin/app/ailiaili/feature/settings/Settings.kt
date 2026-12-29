package app.ailiaili.feature.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ailiaili.core.data.*
import app.ailiaili.core.designsystem.*
import app.ailiaili.core.model.AppSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal typealias UpdateSettings = ((AppSettings) -> AppSettings) -> Unit

internal class SettingsPane(
    val prefs: AppSettings,
    val update: UpdateSettings,
    val desktop: Boolean,
    val target: SettingTarget?,
    private val requester: BringIntoViewRequester,
) {
    @Composable
    fun anchor(item: SettingTarget): Modifier {
        val focused = item == target
        val intensity by animateFloatAsState(
            if (focused) 1f else 0f,
            animationSpec = if (reduceAppearanceMotion()) snap() else aliSpring(AliSpring.Gentle),
            label = "settings-highlight",
        )
        val anchor = if (focused) Modifier.bringIntoViewRequester(requester) else Modifier
        return if (intensity <= 0f) anchor else anchor.border(
            1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = intensity.coerceIn(0f, 1f)), MaterialTheme.shapes.medium,
        )
    }
}

@Composable
fun SettingsRoute(
    onLogout: () -> Unit,
    onOpenCache: () -> Unit,
    onOpenAuthor: (Long) -> Unit = {},
    onOpenGuide: () -> Unit = {},
) {
    val repo = AppGraph.repo
    val prefs by repo.settings.collectAsState()
    val session by repo.session.collectAsState()
    val scope = rememberCoroutineScope()
    val desktop = isDesktopHost()
    val tray = remember { desktop && traySupported() }
    val windows = remember { desktop && System.getProperty("os.name").orEmpty().startsWith("Windows", true) }
    var canNotify by remember { mutableStateOf(notificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        canNotify = notificationsEnabled()
        onPauseOrDispose {}
    }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Result<AppRelease?>?>(null) }
    var section by rememberSaveable { mutableStateOf(SettingsSection.Look) }
    var target by remember { mutableStateOf<SettingTarget?>(null) }
    SettingsSearchLayout(prefs, session.loggedIn, desktop, tray, windows, choose = {
        if (it == SettingTarget.Guide) onOpenGuide()
        else {
            section = it.section
            target = it
        }
    }) {
        SettingsWorkspace(
            section, desktop, target,
            phoneLayout = prefs.appearance.layout == app.ailiaili.core.model.LayoutMode.Phone,
            select = { target = null; section = it }, clear = { if (it == target) target = null },
        ) { page, requester ->
            val pane = SettingsPane(prefs, repo::updateSettings, desktop, target, requester)
            when (page) {
                SettingsSection.Look -> pane.AppearanceSettings()
                SettingsSection.General -> pane.GeneralSettings(tray, session.loggedIn, canNotify, { canNotify = it }) {
                    scope.launch {
                        repo.logout().onSuccess { onLogout() }.onFailure {
                            QuickActions.showToast("退出未完成，请检查当前账号和存储空间后重试")
                        }
                    }
                }
                SettingsSection.Video -> pane.PlaybackSettings(windows)
                SettingsSection.Captions -> pane.CaptionSettings()
                SettingsSection.Connection -> pane.NetworkSettings()
                SettingsSection.Storage -> pane.StorageSettings(onOpenCache) { canNotify = it }
                SettingsSection.Shortcuts -> ShortcutSettings(prefs.desktopShortcuts) { keys ->
                    repo.updateSettings { it.copy(desktopShortcuts = keys) }
                }
                SettingsSection.Info -> AboutSettings(
                    autoCheckUpdate = prefs.autoCheckUpdate,
                    onAutoCheckUpdateChange = { enabled -> repo.updateSettings { it.copy(autoCheckUpdate = enabled) } },
                    checkingUpdate = checking, updateResult = result,
                    onCheckUpdate = {
                        if (!checking) {
                            checking = true
                            scope.launch {
                                try { result = latestAppRelease() } finally { checking = false }
                            }
                        }
                    },
                    onOpenAuthor = onOpenAuthor, onOpenGuide = onOpenGuide,
                )
            }
        }
    }
}

@Composable
internal fun SettingsWorkspace(
    section: SettingsSection,
    desktop: Boolean,
    target: SettingTarget?,
    select: (SettingsSection) -> Unit,
    clear: (SettingTarget) -> Unit,
    phoneLayout: Boolean = false,
    content: @Composable (SettingsSection, BringIntoViewRequester) -> Unit,
) {
    val sections = SettingsSection.entries.filter { desktop || it != SettingsSection.Shortcuts }
    val state = rememberSaveableStateHolder()
    val bottom = shellBottomClearance()
    val scope = rememberCoroutineScope()
    val reduceMotion = reduceAppearanceMotion()
    var currentScroll by remember { mutableStateOf<ScrollState?>(null) }
    fun navigate(page: SettingsSection) {
        if (section == page) currentScroll?.let { scroll ->
            scope.launch {
                if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0, aliSpring(AliSpring.Gentle))
            }
        }
        select(page)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp && !phoneLayout
        Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 18.dp else 10.dp)) {
            if (!wide) SettingsNavigation(sections, section, false, ::navigate)
            Row(Modifier.fillMaxSize().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                if (wide) {
                    val rail = rememberScrollState()
                    Column(Modifier.width(186.dp).smoothWheelScroll(rail, LocalWheelSpeed.current)
                        .verticalScroll(rail, flingBehavior = appearanceFlingBehavior()).padding(bottom = bottom + 20.dp)) {
                        SettingsNavigation(sections, section, true, ::navigate)
                    }
                }
                StageSwap(section, Modifier.weight(1f).fillMaxHeight().clipToBounds()) { page ->
                    state.SaveableStateProvider(page.name) {
                        val scroll = rememberScrollState()
                        if (page == section) SideEffect { currentScroll = scroll }
                        val requester = remember { BringIntoViewRequester() }
                        LaunchedEffect(target) {
                            val item = target ?: return@LaunchedEffect
                            if (item.section != page) return@LaunchedEffect
                            withFrameNanos { }
                            if (item == SettingTarget.About || item == SettingTarget.Keys) scroll.scrollTo(0)
                            else requester.bringIntoView(Rect(0f, -12f, 1f, scroll.viewportSize * .82f))
                            delay(1800)
                            clear(item)
                        }
                        Column(
                            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                                .smoothWheelScroll(scroll, LocalWheelSpeed.current)
                                .verticalScroll(scroll, flingBehavior = appearanceFlingBehavior()).padding(bottom = bottom + 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) { content(page, requester) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsNavigation(
    pages: List<SettingsSection>,
    section: SettingsSection,
    vertical: Boolean,
    select: (SettingsSection) -> Unit,
) {
    if (!vertical) {
        AliStageTabs(pages.map { it.title }, pages.indexOf(section), { select(pages[it]) },
            Modifier.fillMaxWidth(), underline = true, drag = AliTabDrag.None)
        return
    }
    AliStagePanel(contentPadding = PaddingValues(vertical = 8.dp)) {
        pages.forEach { page ->
            SettingsDestination(page.title, stageIcon(page.iconName, filled = page == section), page == section) { select(page) }
        }
    }
}
