package app.ailiaili.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.APP_ISSUES_URL
import app.ailiaili.core.data.APP_PROJECT_URL
import app.ailiaili.core.data.APP_RELEASES_URL
import app.ailiaili.core.data.AppRelease
import app.ailiaili.core.model.AppSettings
import app.ailiaili.core.model.ThemeMode
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
class SettingsWorkspaceTest {
    @Test
    fun appearanceGuideKeepsWallpaperPreferenceAcrossShadeAndBack() = runComposeUiTest {
        var prefs by mutableStateOf(AppSettings(accentFollowSystem = true))
        var finished = false
        setContent {
            app.ailiaili.core.designsystem.BiliTheme(ThemeMode.Light, fontPath = app.ailiaili.core.designsystem.SystemUiFontPath) {
                AppearanceGuide(prefs, { prefs = it(prefs) }) { finished = true }
            }
        }
        onNodeWithContentDescription("深色").performClick().assertIsSelected()
        runOnIdle {
            assertEquals(ThemeMode.Dark, prefs.theme)
            assertTrue(prefs.accentFollowSystem)
        }
        onNodeWithText("下一步").performClick()
        onNodeWithText("准备就绪").assertExists()
        onNodeWithText("上一步").performClick()
        onNodeWithContentDescription("深色").assertIsSelected()
        onNodeWithText("下一步").performClick()
        onNodeWithText("开始使用").performClick()
        runOnIdle { assertTrue(finished) }
    }

    @Test
    fun externalLinksRequireConfirmationForEveryVisit() = runComposeUiTest(testTimeout = 3.minutes) {
        val opened = mutableListOf<String>()
        var guides = 0
        val authors = mutableListOf<Long>()
        var release by mutableStateOf<AppRelease?>(null)
        setContent {
            MaterialTheme {
                Column(Modifier.size(340.dp, 620.dp).verticalScroll(rememberScrollState())) {
                    AboutSettings(
                        autoCheckUpdate = false, onAutoCheckUpdateChange = {}, checkingUpdate = false,
                        updateResult = release?.let { Result.success(it) }, onCheckUpdate = {},
                        onOpenAuthor = { authors.add(it) }, onOpenGuide = { guides++ }, onOpenUrl = { opened.add(it) },
                    )
                }
            }
        }
        onNodeWithText("首次启动说明").performScrollTo().performClick()
        runOnIdle { assertEquals(1, guides) }
        onNodeWithText("作者 shiaho").performScrollTo().performClick()
        runOnIdle {
            assertEquals(listOf(2127032909L), authors)
            assertTrue(opened.isEmpty())
        }
        val newer = AppRelease("999.0.0", "$APP_RELEASES_URL/tag/v999.0.0", "")
        val links = listOf(
            "发布记录" to APP_RELEASES_URL,
            "反馈问题" to APP_ISSUES_URL,
            "项目主页" to APP_PROJECT_URL,
            "开源许可" to "$APP_PROJECT_URL/blob/main/LICENSE",
            "MiSans 字体" to "https://hyperos.mi.com/font/zh/",
            "下载新版本" to newer.page,
        )
        for ((title, url) in links) {
            if (url == newer.page) runOnIdle { release = newer }
            val row = onNodeWithText(title)
            row.performScrollTo().performClick()
            onNodeWithText(url).assertIsDisplayed()
            onNodeWithText("取消").performClick()
            onNodeWithText(url).assertDoesNotExist()
            runOnIdle { assertTrue(opened.isEmpty()) }
            row.performClick()
            onNodeWithText("继续打开").performClick()
            onNodeWithText(url).assertDoesNotExist()
            runOnIdle {
                assertEquals(listOf(url), opened)
                opened.clear()
            }
        }
    }

    @Test
    fun inputValidationAndStorageUnits() {
        assertNull(proxyIssue(""))
        assertNull(proxyIssue("http://127.0.0.1:7890"))
        for (bad in listOf("a:0", "host:70000", "a b:32", "https://x:42")) assertNotNull(proxyIssue(bad))
        assertEquals(listOf("a", "b", "c"), keywordTokens("a, b；c，b\na"))
        assertNotNull(keywordIssue("re:["))
        assertNull(keywordIssue("re:ab+"))
        assertEquals("1.5 MB", storageSize(1572864L))
        assertEquals("0 B", storageSize(0))
    }

    @Test
    fun finderFiltersUnavailableItems() {
        fun results(q: String, desktop: Boolean) = SettingTarget.entries.filter { it.matches(q, desktop, false, false, false) }
        assertEquals(listOf(SettingTarget.About), results("shiaho", false))
        assertEquals(listOf(SettingTarget.About), results("作者", true))
        assertEquals(listOf(SettingTarget.Proxy), results("网络 proxy", true))
        assertEquals(listOf(SettingTarget.Guide), results("免责声明", false))
        assertEquals(listOf(SettingTarget.Guide), results("首次启动", true))
        assertTrue(results("托盘", true).isEmpty())
        assertTrue(results("开播", true).isEmpty())
        assertTrue(results("快捷键", false).isEmpty())
        assertEquals(listOf(SettingTarget.Metered), results("流量", false))
    }

    @Test
    fun smallWindowNavigationAndLiveCaptionControls() = runComposeUiTest {
        var page by mutableStateOf(SettingsSection.Look)
        var prefs by mutableStateOf(AppSettings())
        setContent {
            MaterialTheme {
                Box(Modifier.size(340.dp, 660.dp)) {
                    SettingsWorkspace(page, false, null, { page = it }, {}) { section, requester ->
                        val pane = SettingsPane(prefs, { prefs = it(prefs) }, false, null, requester)
                        when (section) {
                            SettingsSection.Look -> pane.AppearanceSettings()
                            SettingsSection.Captions -> pane.CaptionSettings()
                            else -> pane.PlaybackSettings(false)
                        }
                    }
                }
            }
        }
        onNodeWithText("深色").performClick()
        runOnIdle { assertEquals(ThemeMode.Dark, prefs.theme) }
        onNodeWithText("字幕与弹幕").performScrollTo().performClick()
        val comments = listOf("67", "棍木", "老吴")
        comments.forEach { onNodeWithText(it).assertIsDisplayed() }
        runOnIdle { prefs = prefs.copy(danmakuEnabled = false) }
        comments.forEach { onNodeWithText(it).assertDoesNotExist() }
        runOnIdle { prefs = prefs.copy(danmakuEnabled = true) }
        onNodeWithContentDescription("增大字幕字号").performScrollTo().performClick()
        runOnIdle { assertEquals(18, prefs.subtitleFontSp) }
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))[0].performTouchInput { click(center) }
        runOnIdle { assertEquals(24, prefs.subtitleFontSp) }
        onNodeWithContentDescription("字幕字号").performSemanticsAction(SemanticsActions.RequestFocus)
            .performKeyInput { pressKey(Key.DirectionLeft) }
        runOnIdle { assertEquals(23, prefs.subtitleFontSp) }
        onNodeWithText("还原样式").performClick()
        runOnIdle { assertEquals(17, prefs.subtitleFontSp) }
        onNodeWithText("过滤与同步").performClick()
        onNodeWithText("弹幕关键词").performScrollTo().assertIsDisplayed()
        onNodeWithText("提前 0.5 秒").performScrollTo().performClick()
        runOnIdle { assertEquals(-500, prefs.danmakuDelayMs) }
        onNodeWithContentDescription("弹幕时间偏移").performSemanticsAction(SemanticsActions.SetProgress) { it(1310f) }
        runOnIdle { assertEquals(1500, prefs.danmakuDelayMs) }
        onNodeWithText("重置").performClick()
        runOnIdle { assertEquals(0, prefs.danmakuDelayMs) }
        onNodeWithText("字幕与弹幕").performScrollTo().performClick()
        onNodeWithText("字幕").assertIsDisplayed()
        onNodeWithText("播放").performScrollTo().performClick()
        onNodeWithText("播放画质").performClick()
        onNodeWithText("4K").performClick()
        runOnIdle { assertEquals(120, prefs.defaultQn) }
    }

    @Test
    fun keyboardSearchOpensNestedControlsAndEscapeRestoresTheSection() = runComposeUiTest {
        var page by mutableStateOf(SettingsSection.Look)
        var target by mutableStateOf<SettingTarget?>(null)
        val prefs = AppSettings()
        setContent {
            MaterialTheme {
                SettingsSearchLayout(prefs, false, true, true, false, {
                    target = it
                    page = it.section
                }) {
                    SettingsWorkspace(page, true, target, { page = it }, { target = null }) { section, requester ->
                        val pane = SettingsPane(prefs, {}, true, target, requester)
                        if (section == SettingsSection.Captions) pane.CaptionSettings() else pane.AppearanceSettings()
                    }
                }
            }
        }
        val field = onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription("查找设置")))
        field.performClick()
        field.performTextInput("弹幕关键词")
        onNode(hasText("弹幕关键词") and hasClickAction() and !hasSetTextAction()).assertIsDisplayed()
        field.performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("弹幕关键词").assertIsDisplayed()
        onNodeWithText("过滤与同步").assertIsSelected()
        field.performClick()
        field.performTextInput("画质")
        onNodeWithText("默认下载画质").assertIsDisplayed()
        field.performKeyInput { pressKey(Key.Escape) }
        onNodeWithText("过滤与同步").assertIsSelected()
    }

    @Test
    fun invalidProxyCannotSaveAndCancelDoesNotCommit() = runComposeUiTest {
        var saved = ""
        setContent {
            MaterialTheme {
                EditSetting("HTTP 代理", "", "直连", "输入地址", validate = ::proxyIssue) { saved = it }
            }
        }
        onNodeWithText("HTTP 代理").performClick()
        onNode(hasSetTextAction()).performTextReplacement("server:99999")
        onNode(hasClickAction() and hasAnyDescendant(hasText("保存"))).assertIsNotEnabled()
        onNode(hasSetTextAction()).performTextReplacement("server:80")
        onNodeWithText("取消").performClick()
        runOnIdle { assertEquals("", saved) }
        onNodeWithText("HTTP 代理").performClick()
        onNode(hasSetTextAction()).performTextReplacement("server:80")
        onNodeWithText("保存").performClick()
        runOnIdle { assertEquals("server:80", saved) }
    }
}
