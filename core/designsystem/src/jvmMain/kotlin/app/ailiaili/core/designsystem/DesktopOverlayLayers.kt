@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package app.ailiaili.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.scene.ComposeScene
import androidx.compose.ui.scene.ComposeSceneContext
import androidx.compose.ui.scene.ComposeSceneLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay

@Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
private val sceneContext get() = androidx.compose.ui.scene.LocalComposeSceneContext

@Composable
fun DesktopOverlayLayers(content: @Composable () -> Unit) {
    if (System.getProperty("os.name").startsWith("Mac")) ReusableOverlayLayer(content) else content()
}

@Composable
internal fun ReusableOverlayLayer(content: @Composable () -> Unit) {
    val host = sceneContext.current
    if (host !is ComposeScene) {
        content()
        return
    }
    val root = rememberCompositionContext()
    val layers = remember(host, root) { OverlayLayers(host, root) }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    LaunchedEffect(layers) {
        delay(1500)
        layers.prepare(density, direction)
    }
    CompositionLocalProvider(sceneContext provides layers, content = content)
    DisposableEffect(layers) { onDispose { layers.dispose() } }
}

private class OverlayLayers(
    private val host: ComposeSceneContext,
    private val root: CompositionContext,
) : ComposeSceneContext by host {
    private var idle: ComposeSceneLayer? = null
    private var active = 0
    private var disposed = false

    fun prepare(density: Density, direction: LayoutDirection) {
        if (!disposed && idle == null && active == 0) {
            idle = host.createLayer(density, direction, false, false)
        }
    }

    override fun createLayer(
        density: Density,
        layoutDirection: LayoutDirection,
        focusable: Boolean,
        consumePointerInputOutside: Boolean,
    ): ComposeSceneLayer {
        val layer = idle?.apply {
            this.density = density
            this.layoutDirection = layoutDirection
            this.focusable = focusable
            this.consumePointerInputOutside = consumePointerInputOutside
        } ?: host.createLayer(density, layoutDirection, focusable, consumePointerInputOutside)
        idle = null
        active++
        return object : ComposeSceneLayer by layer {
            private var closed = false
            private var attached = false

            override fun setContent(parentCompositionContext: CompositionContext, content: @Composable () -> Unit) {
                layer.setContent(parentCompositionContext) {
                    DisposableEffect(Unit) {
                        attached = true
                        onDispose { attached = false }
                    }
                    content()
                }
            }

            override fun close() {
                if (closed) return
                closed = true
                active--
                if (disposed || !attached || active > 0) {
                    layer.close()
                    return
                }
                layer.setKeyEventListener()
                layer.setOutsidePointerEventListener()
                layer.focusable = false
                layer.consumePointerInputOutside = false
                layer.boundsInWindow = IntRect.Zero
                layer.compositionLocalContext = null
                layer.scrimColor = null
                layer.setContent(root) {}
                idle = layer
            }
        }
    }

    fun dispose() {
        disposed = true
        idle?.close()
        idle = null
    }
}
