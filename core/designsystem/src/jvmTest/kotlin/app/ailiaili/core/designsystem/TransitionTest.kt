package app.ailiaili.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TransitionTest {
    @Test
    fun routeBlurAvoidsRecomposingThePageOnEveryFrame() = runComposeUiTest {
        var visible by mutableStateOf(false)
        var updates = 0
        var lastLayer: Modifier? = null
        setContent {
            AnimatedVisibility(visible) {
                val blur = aliTransitionBlur(3.dp)
                SideEffect {
                    updates++
                    lastLayer = blur
                }
                Box(Modifier.size(80.dp).then(blur))
            }
        }
        runOnIdle { visible = true }
        runOnIdle {
            assertTrue(updates in 1..6, "updates=$updates")
            assertEquals(Modifier, lastLayer)
        }
    }
}
