package app.ailiaili.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent

fun Modifier.coverShimmer(loading: Boolean): Modifier = composed {
    if (!loading) return@composed this
    val breathe = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            breathe.aliSpringTo(1f, kind = AliSpring.Gentle)
            breathe.aliSpringTo(0f, kind = AliSpring.Gentle)
        }
    }
    drawWithContent {
        drawContent()
        drawRect(AliColors.StageInk.copy(alpha = .04f + .08f * breathe.value))
    }
}
