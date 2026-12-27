package app.ailiaili.core.designsystem.mochi

@Target(AnnotationTarget.FILE)
@Retention(AnnotationRetention.SOURCE)
internal annotation class AdaptedFromMochi(
    val copyright: String = "Copyright 2026, mochi-compose contributors",
    val modifications: String = "Modified by ailiaili. See files/mochi-license.txt (Apache-2.0)",
)
