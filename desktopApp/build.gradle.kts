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
    implementation(libs.coroutines.swing)
}

val releaseVersion = providers.gradleProperty("appVersion").get()
val buildNumber = providers.gradleProperty("appVersionCode").get()

compose.desktop {
    application {
        mainClass = "app.ailiaili.MainKt"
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
            windows {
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
