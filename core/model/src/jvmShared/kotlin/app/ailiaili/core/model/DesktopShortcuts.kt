package app.ailiaili.core.model

enum class DesktopShortcut(val title: String, val defaultBinding: String) {
    PlayPause("播放或暂停", "Space"),
    SeekBackward("快退（长按倍速）", "Left"),
    SeekForward("快进（长按倍速）", "Right"),
    PreviousVideo("上一个视频", "Alt+Left"),
    NextVideo("下一个视频", "Alt+Right"),
    VolumeUp("提高音量", "Up"),
    VolumeDown("降低音量", "Down"),
    Mute("静音或恢复音量", "M"),
    Fullscreen("切换全屏", "F"),
    Theater("切换影院模式", "T"),
    JumpToTime("跳转到时间", "J"),
    MiniPlayer("切换置顶小窗", "P"),
    ClearScreen("临时清屏", "G"),
    Danmaku("开关弹幕", "D"),
    Subtitle("开关字幕", "C"),
    SubtitleEarlier("字幕提前 0.2 秒", "Z"),
    SubtitleLater("字幕延后 0.2 秒", "X"),
    Like("点赞", "L"),
    OpenSpace("打开 UP 主空间", "U"),
    Refresh("刷新当前页面", "F5"),
}

private val shortcutModifiers = listOf("Ctrl", "Alt", "Shift", "Meta")
private val shortcutKeys = (('A'..'Z').map { it.toString() } +
    (0..9).map { it.toString() } + (1..12).map { "F$it" } +
    listOf("Space", "Left", "Right", "Up", "Down", "Home", "End", "PageUp", "PageDown", "Minus", "Equals")).toSet()

fun isDesktopShortcutBinding(binding: String): Boolean {
    if (binding.isEmpty()) return true
    val parts = binding.split('+')
    val key = parts.last()
    val modifiers = parts.dropLast(1)
    if (key !in shortcutKeys || modifiers != shortcutModifiers.filter { it in modifiers }) return false
    if (("Ctrl" in modifiers || "Meta" in modifiers) && key in setOf("A", "C", "F", "H", "K", "M", "Q", "V", "W", "X", "Y", "Z")) return false
    return binding != "Alt+F4"
}

fun Map<DesktopShortcut, String>.shortcutBinding(action: DesktopShortcut): String =
    getOrElse(action) { action.defaultBinding }

fun Map<DesktopShortcut, String>.shortcutLabel(action: DesktopShortcut): String? =
    shortcutBinding(action).takeIf(String::isNotBlank)?.let(::shortcutBindingLabel)

fun Map<DesktopShortcut, String>.shortcutConflict(action: DesktopShortcut, binding: String): DesktopShortcut? =
    if (binding.isEmpty()) null else DesktopShortcut.entries.firstOrNull { it != action && shortcutBinding(it) == binding }

fun normalizeDesktopShortcuts(overrides: Map<DesktopShortcut, String>): Map<DesktopShortcut, String> {
    val valid = overrides.filter { (action, binding) -> binding != action.defaultBinding && isDesktopShortcutBinding(binding) }.toMutableMap()
    for (action in listOf(DesktopShortcut.PreviousVideo, DesktopShortcut.NextVideo, DesktopShortcut.Theater, DesktopShortcut.JumpToTime)) {
        if (action !in overrides && action.defaultBinding in valid.values) valid[action] = ""
    }
    while (true) {
        val duplicates = valid.filter { (action, binding) -> valid.shortcutConflict(action, binding) != null }
        if (duplicates.isEmpty()) return valid.toMap()
        valid.keys.removeAll(duplicates.keys)
    }
}

fun shortcutBindingLabel(binding: String): String {
    val key = binding.substringAfterLast('+')
    val label = when (key) {
        "" -> "未设置"
        "Space" -> "空格"
        "Left" -> "←"
        "Right" -> "→"
        "Up" -> "↑"
        "Down" -> "↓"
        "Minus" -> "-"
        "Equals" -> "="
        else -> key
    }
    return if ('+' in binding) binding.substringBeforeLast('+') + "+" + label else label
}
