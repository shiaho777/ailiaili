package app.ailiaili.core.player

import com.sun.jna.NativeLibrary
import uk.co.caprica.vlcj.binding.lib.LibC
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import java.io.File

internal object VlcLocator {
    const val MISSING_MESSAGE = "没有找到 VLC。请先安装 VLC 媒体播放器（https://www.videolan.org/vlc/），然后重新打开 ailiaili。"

    fun libraryFileName(osName: String = System.getProperty("os.name").orEmpty()): String = when {
        osName.contains("win", ignoreCase = true) -> "libvlc.dll"
        osName.contains("mac", ignoreCase = true) -> "libvlc.dylib"
        else -> "libvlc.so"
    }

    fun candidateDirs(
        osName: String = System.getProperty("os.name").orEmpty(),
        userHome: String = System.getProperty("user.home").orEmpty(),
        programFiles: String? = System.getenv("ProgramFiles"),
        programFilesX86: String? = System.getenv("ProgramFiles(x86)"),
    ): List<String> {
        val home = userHome.trimEnd('/', '\\')
        return when {
            osName.contains("mac", ignoreCase = true) -> listOf(
                "/Applications/VLC.app/Contents/MacOS/lib",
                "/Applications/VLC.app/Contents/Frameworks",
                "$home/Applications/VLC.app/Contents/MacOS/lib",
                "$home/Applications/VLC.app/Contents/Frameworks",
                "/opt/homebrew/lib",
                "/usr/local/lib",
            )
            osName.contains("win", ignoreCase = true) -> listOfNotNull(
                programFiles?.let { "$it\\VideoLAN\\VLC" },
                programFilesX86?.let { "$it\\VideoLAN\\VLC" },
            )
            else -> listOf(
                "/usr/lib/x86_64-linux-gnu",
                "/usr/lib/aarch64-linux-gnu",
                "/usr/lib64",
                "/usr/local/lib64",
                "/usr/lib/i386-linux-gnu",
                "/usr/lib",
                "/usr/local/lib",
            )
        }
    }

    fun locate(
        osName: String = System.getProperty("os.name").orEmpty(),
        userHome: String = System.getProperty("user.home").orEmpty(),
        programFiles: String? = System.getenv("ProgramFiles"),
        programFilesX86: String? = System.getenv("ProgramFiles(x86)"),
        exists: (String) -> Boolean = { File(it).isFile },
    ): String? {
        val library = libraryFileName(osName)
        val separator = if (osName.contains("win", ignoreCase = true)) "\\" else "/"
        return candidateDirs(osName, userHome, programFiles, programFilesX86).firstOrNull { dir ->
            exists("$dir$separator$library")
        }
    }

    internal fun bundledWindowsDir(resources: String?, exists: (File) -> Boolean = File::isFile): File? {
        if (resources.isNullOrBlank()) return null
        val folder = File(resources, "vlc")
        return folder.takeIf { it.isAbsolute && exists(File(it, "libvlccore.dll")) && exists(File(it, "libvlc.dll")) }
    }

    private var loadedCore: NativeLibrary? = null
    private var loadedVlc: NativeLibrary? = null

    @Synchronized
    fun prepareDiscovery(): NativeDiscovery? {
        if (loadedCore != null) return null
        if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            val bundled = bundledWindowsDir(System.getProperty("compose.application.resources.dir"))
            if (bundled != null) {
                val core = NativeLibrary.getInstance(File(bundled, "libvlccore.dll").absolutePath)
                NativeLibrary.addSearchPath("libvlc", bundled.absolutePath)
                NativeLibrary.addSearchPath("vlc", bundled.absolutePath)
                loadedVlc = NativeLibrary.getInstance(File(bundled, "libvlc.dll").absolutePath)
                loadedCore = core
                return null
            }
        }
        val dir = locate() ?: return NativeDiscovery()
        NativeLibrary.addSearchPath("vlc", dir)
        NativeLibrary.addSearchPath("vlccore", dir)
        val paths = System.getProperty("jna.library.path").orEmpty().split(File.pathSeparator)
        if (dir !in paths) {
            System.setProperty("jna.library.path", (listOf(dir) + paths.filter(String::isNotBlank)).joinToString(File.pathSeparator))
        }
        if (!System.getProperty("os.name").orEmpty().contains("mac", ignoreCase = true)) return NativeDiscovery()
        val core = NativeLibrary.getInstance("vlccore")
        val plugins = File(dir, "../plugins")
        if (plugins.isDirectory) {
            check(LibC.INSTANCE.setenv("VLC_PLUGIN_PATH", plugins.canonicalPath, 1) == 0) { "无法配置 VLC 插件目录" }
        }
        NativeLibrary.getInstance("vlc")
        loadedCore = core
        return null
    }

    fun friendlyError(raw: String?, installed: Boolean = false): String {
        val blob = raw.orEmpty().lowercase()
        if ("wrong architecture" in blob || "incompatible architecture" in blob) {
            return "VLC 与应用架构不匹配，请安装相同架构的 VLC 后重新打开应用。"
        }
        if ("failed to properly initialise" in blob || "could not initialize class" in blob ||
            "libvlccore" in blob || "vlc" in blob && installed
        ) return "VLC 初始化失败，请检查 VLC 安装是否完整，再重新打开应用。"
        if (raw.isNullOrBlank() ||
            "unable to load library" in blob ||
            "libvlc" in blob ||
            "unsatisfiedlink" in blob
        ) {
            return MISSING_MESSAGE
        }
        return raw.lineSequence().firstOrNull()?.trim()?.take(120) ?: MISSING_MESSAGE
    }
}
