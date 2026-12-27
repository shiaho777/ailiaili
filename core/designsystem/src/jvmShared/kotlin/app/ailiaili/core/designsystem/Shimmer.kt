package app.ailiaili.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSkeleton
import ui.feice.mochi.navigation.rememberMochiNavSettled

@Composable
internal fun BiliCoverSkeleton(loading: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val showPlaceholder = loading && rememberMochiNavSettled().value
    val motion = if (showPlaceholder) LocalMochiReduceMotion.current else true
    CompositionLocalProvider(LocalMochiReduceMotion provides motion) {
        MochiSkeleton(
            loading = showPlaceholder,
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            content = content,
        )
    }
}
