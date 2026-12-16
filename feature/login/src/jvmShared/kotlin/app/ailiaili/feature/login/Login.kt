package app.ailiaili.feature.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ailiaili.core.data.AppGraph
import app.ailiaili.core.designsystem.AliMaterial
import app.ailiaili.core.designsystem.AliSpring
import app.ailiaili.core.designsystem.AliStageIconButton
import app.ailiaili.core.designsystem.AliStagePageHeader
import app.ailiaili.core.designsystem.AliStagePanel
import app.ailiaili.core.designsystem.BiliBusyIndicator
import app.ailiaili.core.designsystem.aliAmbient
import app.ailiaili.core.designsystem.aliControlFeedback
import app.ailiaili.core.designsystem.aliMaterial
import app.ailiaili.core.designsystem.aliSpring
import app.ailiaili.core.designsystem.appIconPainter
import app.ailiaili.core.designsystem.biliPressScale
import app.ailiaili.core.model.QrStatus
import kotlinx.coroutines.delay

private enum class LoginPhase { Loading, Ready, Scanned, Expired, Failed, Success }

@Composable
fun LoginRoute(onBack: () -> Unit, onSuccess: () -> Unit) {
    var message by remember { mutableStateOf("正在获取二维码…") }
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(LoginPhase.Loading) }

    LaunchedEffect(refresh) {
        message = "正在获取二维码…"
        bitmap = null
        failed = false
        phase = LoginPhase.Loading
        val ticket = AppGraph.repo.qrGenerate().getOrElse {
            message = it.message ?: "二维码获取失败"
            failed = true
            phase = LoginPhase.Failed
            return@LaunchedEffect
        }
        bitmap = qrBitmap(ticket.url)
        message = "用哔哩哔哩 App 扫码登录"
        phase = LoginPhase.Ready
        while (true) {
            delay(2000)
            when (AppGraph.repo.qrPoll(ticket.key).getOrNull()) {
                QrStatus.Scanned -> {
                    message = "已扫码，请在手机上确认"
                    phase = LoginPhase.Scanned
                }
                QrStatus.Success -> {
                    message = "登录成功"
                    phase = LoginPhase.Success
                    // 归档到多账号列表（昵称/头像由我的页加载后补齐）。
                    AppGraph.repo.rememberCurrentAccount().onFailure {
                        app.ailiaili.core.designsystem.QuickActions.showToast("已登录，但未能保存到账号列表")
                    }
                    delay(650)
                    onSuccess()
                    return@LaunchedEffect
                }
                QrStatus.Expired -> {
                    bitmap = null
                    message = "二维码已过期，请刷新"
                    failed = true
                    phase = LoginPhase.Expired
                    return@LaunchedEffect
                }
                QrStatus.Failed -> {
                    bitmap = null
                    message = "登录信息未保存，请检查存储空间后重新扫码"
                    failed = true
                    phase = LoginPhase.Failed
                    return@LaunchedEffect
                }
                else -> Unit
            }
        }
    }

    Scaffold(
        topBar = {
            AliStagePageHeader("扫码登录", onBack = onBack) {
                AliStageIconButton(
                    Icons.Filled.Refresh, "刷新二维码", { refresh++ },
                    enabled = bitmap != null || failed,
                )
            }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).aliAmbient().verticalScroll(rememberScrollState()).padding(14.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            AliStagePanel(Modifier.widthIn(max = 448.dp).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(appIconPainter(), null, Modifier.size(48.dp))
                    Text(
                        "登录哔哩哔哩",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    val qr = bitmap
                    val stage = when (phase) {
                        LoginPhase.Loading -> 0
                        LoginPhase.Ready, LoginPhase.Scanned -> 1
                        LoginPhase.Expired, LoginPhase.Failed -> 2
                        LoginPhase.Success -> 3
                    }
                    val scanned by animateFloatAsState(
                        targetValue = if (phase == LoginPhase.Scanned) 1f else 0f,
                        animationSpec = aliSpring(AliSpring.Gentle),
                        label = "login-scanned",
                    )
                    Box(
                        Modifier.size(236.dp)
                            .aliMaterial(AliMaterial.Inset, MaterialTheme.shapes.large)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = stage,
                            transitionSpec = {
                                (fadeIn(aliSpring(AliSpring.Gentle)) +
                                    scaleIn(aliSpring(AliSpring.Spatial), initialScale = .94f) togetherWith
                                    fadeOut(aliSpring(AliSpring.Gentle)) +
                                    scaleOut(aliSpring(AliSpring.Spatial), targetScale = .96f))
                                    .using(SizeTransform { _, _ -> aliSpring(AliSpring.Spatial) })
                            },
                            label = "login-qr",
                        ) { target ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                when (target) {
                                    0 -> BiliBusyIndicator(Modifier.size(28.dp))
                                    1 -> {
                                        val image = qr
                                        if (image != null) {
                                            Box(
                                                Modifier.fillMaxSize()
                                                    .clip(MaterialTheme.shapes.medium)
                                                    .background(Color.White)
                                                    .padding(10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Image(image, "登录二维码", Modifier.fillMaxSize())
                                            }
                                        } else {
                                            BiliBusyIndicator(Modifier.size(28.dp))
                                        }
                                    }
                                    2 -> Icon(
                                        Icons.Filled.QrCodeScanner, null, Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    else -> Icon(
                                        Icons.Filled.Check, null, Modifier.size(44.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        if (scanned > 0f) {
                            Box(
                                Modifier.fillMaxSize()
                                    .clip(MaterialTheme.shapes.medium)
                                    .graphicsLayer { alpha = scanned }
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Check, null, Modifier.size(30.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        "已扫码",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                    Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        AnimatedContent(
                            targetState = message,
                            transitionSpec = {
                                (fadeIn(aliSpring(AliSpring.Gentle)) togetherWith
                                    fadeOut(aliSpring(AliSpring.Gentle)))
                                    .using(SizeTransform { _, _ -> aliSpring(AliSpring.Spatial) })
                            },
                            label = "login-message",
                        ) { text ->
                            Text(
                                text,
                                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = failed,
                        enter = fadeIn(aliSpring(AliSpring.Gentle)) + expandVertically(aliSpring(AliSpring.Spatial)),
                        exit = fadeOut(aliSpring(AliSpring.Gentle)) + shrinkVertically(aliSpring(AliSpring.Spatial)),
                        label = "login-retry",
                    ) {
                        LoginActionButton("重新获取") { refresh++ }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginActionButton(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .biliPressScale(interaction, .96f)
            .aliMaterial(AliMaterial.Accent, MaterialTheme.shapes.small)
            .aliControlFeedback(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Filled.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            label,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

internal expect fun qrBitmap(content: String): ImageBitmap
