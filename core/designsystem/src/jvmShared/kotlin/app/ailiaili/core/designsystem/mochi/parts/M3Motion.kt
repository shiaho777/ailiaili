@file:app.ailiaili.core.designsystem.mochi.AdaptedFromMochi

package app.ailiaili.core.designsystem.mochi.parts

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.shape.MochiContinuity

@Composable
internal fun m3ReduceMotion(): Boolean = mochiReduceMotion()

internal val M3StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

internal val M3EmphasizedAccelerateEasing: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

internal val M3EmphasizedDecelerateEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

internal val M3ColorSpring: SpringSpec<Color> = spring(dampingRatio = 1f, stiffness = MochiMotions.stiffnessFor(0.28f))

internal class G2OutlineCache {
    private var width = -1f
    private var height = -1f
    private var radius = -1f
    private var outline: Outline? = null

    fun get(width: Float, height: Float, radius: Float): Outline {
        val cached = outline
        if (cached != null && width == this.width && height == this.height && radius == this.radius) return cached
        val corner = radius.coerceIn(0f, minOf(width, height) / 2f)
        return MochiContinuity.createRoundedRectangleOutline(Size(width, height), corner, corner, corner, corner).also {
            this.width = width
            this.height = height
            this.radius = radius
            outline = it
        }
    }

    fun capsule(width: Float, height: Float): Outline = get(width, height, minOf(width, height) / 2f)
}
