plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.jetbrains.compose) apply false
}

val verifyFlatUi by tasks.registering {
    group = "verification"
    description = "Checks UI sources and vector resources for gradient fills."
    val sources = fileTree(rootDir) {
        include("**/src/**/*.kt", "**/src/**/*.java", "**/src/**/*.xml", "**/src/**/*.svg", "static/artwork/**/*.svg")
        exclude("**/build/**", "**/.gradle/**", "**/.git/**")
    }
    inputs.files(sources)
    doLast {
        val fill = Regex("""(?i)\b(?:linear|radial|sweep|horizontal|vertical|conic)Gradient(?:Shader|Brush|Paint)?\b|<gradient\b""")
        val matches = sources.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                if (fill.containsMatchIn(line)) "$file:${index + 1}" else null
            }
        }
        check(matches.isEmpty()) { "Use solid UI fills in:\n" + matches.joinToString("\n") }
    }
}

tasks.register("verifyJvm") {
    group = "verification"
    description = "Runs shared JVM tests and compiles the desktop application."
    dependsOn(
        verifyFlatUi,
        ":core:model:jvmTest",
        ":core:network:jvmTest",
        ":core:data:jvmTest",
        ":core:designsystem:jvmTest",
        ":core:player:jvmTest",
        ":feature:home:jvmTest",
        ":feature:library:jvmTest",
        ":feature:dynamic:jvmTest",
        ":feature:region:jvmTest",
        ":feature:messages:jvmTest",
        ":feature:mine:jvmTest",
        ":feature:player:jvmTest",
        ":feature:search:jvmTest",
        ":feature:settings:jvmTest",
        ":feature:space:jvmTest",
        ":app:jvmTest",
        ":desktopApp:compileKotlin",
    )
}
