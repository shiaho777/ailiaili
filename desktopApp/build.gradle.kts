import java.io.OutputStream
import java.net.URI
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(project(":app"))
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:home"))
    implementation(project(":core:player"))
    implementation(libs.coroutines.swing)
}

val releaseVersion = providers.gradleProperty("appVersion").get()
val buildNumber = providers.gradleProperty("appVersionCode").get()

val windowsHost = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
val windowsResources = layout.buildDirectory.dir("generated/windowsResources")
val prepareWindowsVlc by tasks.registering {
    val version = "3.0.24"
    val checksum = "3da3f37ee2b2b10e5c788d830a3b513658c36521ea1b0f966ed86eb69f41ef3c"
    val archive = layout.buildDirectory.file("downloads/libvlc-$version.nupkg")
    val license = rootProject.file("LICENSE")
    val notices = files("packaging/LibVLC.txt", "packaging/LGPL-2.1.txt")
    inputs.property("libvlc", checksum)
    inputs.files(notices, license)
    outputs.dir(windowsResources)
    doLast {
        check(System.getProperty("os.arch") in listOf("amd64", "x86_64")) { "Windows packages require an x64 JDK" }
        val file = archive.get().asFile
        fun verified(): Boolean {
            if (!file.isFile) return false
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                DigestInputStream(input, digest).copyTo(OutputStream.nullOutputStream())
            }
            return HexFormat.of().formatHex(digest.digest()) == checksum
        }
        if (!verified()) {
            file.parentFile.mkdirs()
            val url = "https://api.nuget.org/v3-flatcontainer/videolan.libvlc.windows/$version/videolan.libvlc.windows.$version.nupkg"
            val connection = URI.create(url).toURL().openConnection().apply {
                connectTimeout = 20_000
                readTimeout = 90_000
            }
            connection.getInputStream().use { input -> file.outputStream().use { input.copyTo(it) } }
            check(verified()) { "LibVLC package checksum mismatch" }
        }
        project.sync {
            into(windowsResources.get().dir("common/vlc"))
            from(zipTree(file)) {
                include("build/x64/*.dll", "build/x64/plugins/**", "build/x64/hrtfs/**", "build/x64/lua/**")
                eachFile { path = path.removePrefix("build/x64/") }
                includeEmptyDirs = false
            }
            from(license) { rename { "GPL-3.0.txt" } }
            from(notices)
        }
    }
}

if (windowsHost) {
    tasks.matching { it.name == "prepareAppResources" }.configureEach {
        dependsOn(prepareWindowsVlc)
    }
}

compose.desktop {
    application {
        mainClass = "app.ailiaili.MainKt"
        if (System.getProperty("os.name").startsWith("Mac")) {
            jvmArgs += listOf(
                "-XX:+UseZGC",
                "-Xms64m",
                "-XX:SoftMaxHeapSize=384m",
                "-XX:ZUncommitDelay=30",
                "-XX:MetaspaceSize=80m",
            )
        }
        nativeDistributions {
            modules("jdk.unsupported", "jdk.httpserver")
            packageName = "ailiaili"
            packageVersion = releaseVersion
            description = "ailiaili"
            copyright = "ailiaili"
            vendor = "ailiaili"
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            macOS {
                packageBuildVersion = buildNumber
                if (releaseVersion.startsWith("0.")) {
                    packageVersion = buildNumber
                    dmgPackageVersion = releaseVersion
                }
                bundleID = "app.ailiaili"
                iconFile.set(project.file("packaging/ailiaili.icns"))
            }
            if (windowsHost) appResourcesRootDir.set(windowsResources)
            windows {
                shortcut = true
                menu = true
                perUserInstall = true
                dirChooser = true
                menuGroup = "ailiaili"
                upgradeUuid = "b6e2f4a1-7c3d-4e58-9a0b-1d5f8c2e7a93"
                iconFile.set(project.file("packaging/ailiaili.ico"))
            }
            linux {
                packageName = "ailiaili"
                iconFile.set(rootProject.file("core/designsystem/src/commonMain/composeResources/drawable/app_icon.png"))
            }
        }
    }
}

if (System.getProperty("os.name").startsWith("Mac") && releaseVersion.startsWith("0.")) {
    tasks.withType<AbstractJPackageTask>().configureEach {
        if (targetFormat == TargetFormat.AppImage) {
            inputs.property("releaseVersion", releaseVersion)
            doLast {
                val app = destinationDir.get().asFile.resolve("ailiaili.app")
                val plist = app.resolve("Contents/Info.plist")
                check(ProcessBuilder("/usr/bin/plutil", "-replace", "CFBundleShortVersionString",
                    "-string", releaseVersion, plist.path).inheritIO().start().waitFor() == 0)
                check(ProcessBuilder("/usr/bin/codesign", "--force", "--sign", "-", app.path)
                    .inheritIO().start().waitFor() == 0)
            }
        }
    }
}
