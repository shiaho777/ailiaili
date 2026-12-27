package app.ailiaili.core.player

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class VlcLocatorTest {
    @Test
    fun installedButUnusableVlcDoesNotSuggestMissingInstallation() {
        val message = VlcLocator.friendlyError("Failed to properly initialise the native library", installed = true)
        assertEquals("VLC 初始化失败，请检查 VLC 安装是否完整，再重新打开应用。", message)
        assertEquals(message, VlcLocator.friendlyError("Library not loaded: @rpath/libvlccore.dylib", installed = true))
        assertEquals(
            "VLC 与应用架构不匹配，请安装相同架构的 VLC 后重新打开应用。",
            VlcLocator.friendlyError("mach-o file, but is an incompatible architecture", installed = true),
        )
    }

    @Test
    fun macPlaybackDoesNotRequireServiceLoaderProvidersOnWorkerThread() {
        if (!System.getProperty("os.name").contains("Mac", ignoreCase = true) || VlcLocator.locate() == null) return
        val worker = Thread.currentThread()
        val original = worker.contextClassLoader
        val engine = PlayerEngine()
        try {
            worker.contextClassLoader = ClassLoader.getPlatformClassLoader()
            val runtime = DesktopPlayback.acquire(false)
            DesktopPlayback.drop(runtime)
            engine.prepare()
            engine.prepare()
            engine.release()
            val reused = DesktopPlayback.acquire(true)
            try {
                assertSame(runtime, reused)
                assertNull(VlcLocator.prepareDiscovery())
            } finally {
                DesktopPlayback.drop(reused)
            }
        } finally {
            worker.contextClassLoader = original
            engine.release()
        }
    }

    @Test
    fun macPrefersAppLibDirectory() {
        val present = setOf("/Applications/VLC.app/Contents/MacOS/lib/libvlc.dylib")
        val found = VlcLocator.locate(
            osName = "Mac OS X",
            userHome = "/Users/demo",
            exists = { it in present },
        )
        assertEquals("/Applications/VLC.app/Contents/MacOS/lib", found)
    }

    @Test
    fun macFallsBackToFrameworks() {
        val present = setOf("/Applications/VLC.app/Contents/Frameworks/libvlc.dylib")
        val found = VlcLocator.locate(
            osName = "Mac OS X",
            userHome = "/Users/demo",
            exists = { it in present },
        )
        assertEquals("/Applications/VLC.app/Contents/Frameworks", found)
    }

    @Test
    fun macFindsUserApplicationsCopy() {
        val present = setOf("/Users/demo/Applications/VLC.app/Contents/MacOS/lib/libvlc.dylib")
        val found = VlcLocator.locate(
            osName = "Mac OS X",
            userHome = "/Users/demo",
            exists = { it in present },
        )
        assertEquals("/Users/demo/Applications/VLC.app/Contents/MacOS/lib", found)
    }

    @Test
    fun windowsLoadsOnlyCompleteBundlesFromAnAbsoluteResourcePath() {
        val resources = File("安装路径 with spaces/resources").absoluteFile
        val vlc = File(resources, "vlc")
        val files = setOf(File(vlc, "libvlccore.dll"), File(vlc, "libvlc.dll"))
        assertEquals(vlc, VlcLocator.bundledWindowsDir(resources.path) { it in files })
        assertNull(VlcLocator.bundledWindowsDir(resources.path) { it.name == "libvlc.dll" })
        assertNull(VlcLocator.bundledWindowsDir("relative") { true })
        assertNull(VlcLocator.bundledWindowsDir(null) { true })
    }

    @Test
    fun windowsFindsProgramFilesInstall() {
        val present = setOf("""C:\Program Files\VideoLAN\VLC\libvlc.dll""")
        val found = VlcLocator.locate(
            osName = "Windows 11",
            userHome = """C:\Users\demo""",
            programFiles = """C:\Program Files""",
            programFilesX86 = """C:\Program Files (x86)""",
            exists = { it in present },
        )
        assertEquals("""C:\Program Files\VideoLAN\VLC""", found)
    }

    @Test
    fun linuxFindsUsrLib() {
        val present = setOf("/usr/lib/x86_64-linux-gnu/libvlc.so")
        val found = VlcLocator.locate(
            osName = "Linux",
            userHome = "/home/demo",
            exists = { it in present },
        )
        assertEquals("/usr/lib/x86_64-linux-gnu", found)
    }

    @Test
    fun missingLibraryReturnsNull() {
        val found = VlcLocator.locate(
            osName = "Mac OS X",
            userHome = "/Users/demo",
            exists = { false },
        )
        assertNull(found)
    }

    @Test
    fun jnaDumpBecomesInstallHint() {
        val dump = """
            Unable to load library 'vlc':
            Native library (darwin-aarch64/libvlc.dylib) not found in resource path
        """.trimIndent()
        assertEquals(VlcLocator.MISSING_MESSAGE, VlcLocator.friendlyError(dump))
    }

    @Test
    fun blankErrorBecomesInstallHint() {
        assertEquals(VlcLocator.MISSING_MESSAGE, VlcLocator.friendlyError(null))
        assertEquals(VlcLocator.MISSING_MESSAGE, VlcLocator.friendlyError("  "))
    }
}
