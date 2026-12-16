package app.ailiaili.feature.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
    fun anchor(item: SettingTarget): Modifier = if (item == target) {
        Modifier.bringIntoViewRequester(requester)
            .border(1.5.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
    } else Modifier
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
    content: @Composable (SettingsSection, BringIntoViewRequester) -> Unit,
) {
    val sections = SettingsSection.entries.filter { desktop || it != SettingsSection.Shortcuts }
    val state = rememberSaveableStateHolder()
    val bottom = shellBottomClearance()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 18.dp else 10.dp)) {
            if (!wide) SettingsNavigation(sections, section, false, select)
            Row(Modifier.fillMaxSize().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                if (wide) {
                    Column(Modifier.width(174.dp).verticalScroll(rememberScrollState()).padding(bottom = bottom + 20.dp)) {
                        SettingsNavigation(sections, section, true, select)
                    }
                }
                AliTabContent(section, Modifier.weight(1f).fillMaxHeight().clipToBounds()) { page ->
                    state.SaveableStateProvider(page.name) {
                        val scroll = rememberScrollState()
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
                                .verticalScroll(scroll).padding(bottom = bottom + 24.dp),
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
    val colors = MaterialTheme.colorScheme
    val selected = pages.indexOf(section)
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val cell = 90.dp
    LaunchedEffect(selected, vertical, density, scroll.viewportSize) {
        if (!vertical) scroll.animateScrollTo(with(density) { (cell * (selected + .5f)).roundToPx() } - scroll.viewportSize / 2)
    }
    AliStagePanel(contentPadding = PaddingValues(if (vertical) 6.dp else 2.dp)) {
        AliLinkedTabs(
            count = pages.size, selected = selected, onSelect = { select(pages[it]) },
            vertical = vertical, drag = AliTabDrag.None,
            modifier = if (vertical) Modifier.fillMaxWidth() else Modifier.horizontalScroll(scroll).width(cell * pages.size),
            itemSpacing = if (vertical) 4.dp else 0.dp,
            indicatorCorner = 12.dp, itemShape = MaterialTheme.shapes.medium, itemMinHeight = 46.dp,
        ) { index, active ->
            val page = pages[index]
            val color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (vertical) 14.dp else 2.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (vertical) Arrangement.spacedBy(12.dp) else Arrangement.Center,
            ) {
                if (vertical) Icon(page.icon, null, Modifier.size(20.dp), tint = color)
                Text(page.title, color = color, style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}
