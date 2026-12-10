package net.neet.zoom.ui.me

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.neet.zoom.BuildConfig
import net.neet.zoom.R
import net.neet.zoom.core.designsystem.component.PillKind
import net.neet.zoom.core.designsystem.component.ZoomButton
import net.neet.zoom.core.designsystem.component.ZoomButtonStyle
import net.neet.zoom.core.designsystem.component.ZoomDialog
import net.neet.zoom.core.designsystem.component.ZoomPill
import net.neet.zoom.core.designsystem.component.zoomPress
import net.neet.zoom.core.designsystem.theme.ZoomDimens
import net.neet.zoom.core.designsystem.theme.ZoomTheme
import net.neet.zoom.core.designsystem.theme.ZoomType
import net.neet.zoom.core.designsystem.theme.num

private val WING_STAGE_BG = Color(0xFF0A0B0F)
private val WING_GLOW = Color(0xFFF3F6FF)
private const val EGG_TAPS = 5
private const val EGG_WINDOW_MS = 1_500L
private const val AUTHOR_DISPLAY = "@neet"
private const val LICENSE_DISPLAY = "GPL-3.0 开源协议"
private const val REPO_DISPLAY = "github.com/NEETLee/zoom"
private const val REPO_URL = "https://github.com/NEETLee/zoom"

/**
 * 「我的」页底部版本号彩蛋：1.5 秒内连点 5 次点亮光之翼署名铭牌。
 * 平时完全是一行普通版本号，不打扰日常使用。
 */
@Composable
internal fun CreditsFooter() {
    val c = ZoomTheme.colors
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    var taps by remember { mutableIntStateOf(0) }
    var lastTapAt by remember { mutableLongStateOf(0L) }
    var open by remember { mutableStateOf(false) }

    LaunchedEffect(taps) {
        if (taps in 1 until EGG_TAPS) {
            delay(EGG_WINDOW_MS)
            taps = 0
        }
    }

    val left = EGG_TAPS - taps
    val showingHint = taps >= 3 && left > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    val now = System.currentTimeMillis()
                    val next = if (now - lastTapAt <= EGG_WINDOW_MS) taps + 1 else 1
                    lastTapAt = now
                    if (next >= EGG_TAPS) {
                        taps = 0
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        open = true
                    } else {
                        taps = next
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showingHint) {
                BasicText(
                    text = "再点 $left 下",
                    maxLines = 1,
                    style = ZoomType.footnote.copy(
                        color = c.ink,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            } else {
                BasicText(
                    text = "zoom",
                    modifier = Modifier.alignByBaseline(),
                    maxLines = 1,
                    style = ZoomType.footnote.copy(
                        color = c.text2,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                    ),
                )
                BasicText(
                    text = "v${BuildConfig.VERSION_NAME}",
                    modifier = Modifier.alignByBaseline(),
                    maxLines = 1,
                    style = ZoomType.caption.num().copy(color = c.text3),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            BasicText(
                text = AUTHOR_DISPLAY,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 4.dp),
                maxLines = 1,
                style = ZoomType.caption.copy(color = c.text3),
            )
            BasicText(
                text = "·",
                modifier = Modifier.padding(horizontal = 6.dp),
                style = ZoomType.caption.copy(color = c.text3.copy(alpha = 0.5f)),
            )
            BasicText(
                text = LICENSE_DISPLAY,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        // 连点版本号彩蛋期间屏蔽下方跳转，避免手指滑偏误打开浏览器。
                        if (taps == 0) runCatching { uriHandler.openUri(REPO_URL) }
                    }
                    .padding(top = 4.dp, bottom = 4.dp, end = 6.dp),
                maxLines = 1,
                style = ZoomType.caption.copy(color = c.text3),
            )
        }
    }

    if (open) {
        CreditsDialog(
            onOpenRepo = { runCatching { uriHandler.openUri(REPO_URL) } },
            onDismiss = { open = false },
        )
    }
}

@Composable
private fun CreditsDialog(onOpenRepo: () -> Unit, onDismiss: () -> Unit) {
    val c = ZoomTheme.colors
    var replay by remember { mutableIntStateOf(0) }

    ZoomDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 无论浅色还是深色主题，光之翼都在深色小舞台里点亮；轻点车头可重放动画。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ZoomDimens.rCard))
                    .background(WING_STAGE_BG)
                    .zoomPress(onTap = { replay++ })
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                MiniWingScene(replay = replay, tint = c.tint)
            }

            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                BasicText(
                    "ZOOM",
                    style = ZoomType.title2.copy(
                        color = c.text,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                ZoomPill("v${BuildConfig.VERSION_NAME}", PillKind.Accent)
            }

            Spacer(Modifier.height(4.dp))
            BasicText(
                "Feel alive.",
                style = ZoomType.subhead.copy(color = c.text2, letterSpacing = 0.5.sp),
            )

            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ZoomDimens.rCard))
                    .background(c.card2)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CreditRow(role = "发起与实车打磨", name = "robert.lee")
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                CreditRow(role = "协创伙伴", name = "Claude · Antigravity")
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                CreditRow(role = "开源主页", name = REPO_DISPLAY, onClick = onOpenRepo)
            }

            Spacer(Modifier.height(12.dp))
            BasicText(
                "轻点上方光之翼可重放 · 零广告 · 数据仅存本机",
                style = ZoomType.caption.copy(color = c.text3, textAlign = TextAlign.Center),
            )

            Spacer(Modifier.height(16.dp))
            ZoomButton(
                text = "收起",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                style = ZoomButtonStyle.Secondary,
            )
        }
    }
}

@Composable
private fun CreditRow(role: String, name: String, onClick: (() -> Unit)? = null) {
    val c = ZoomTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(role, style = ZoomType.caption.copy(color = c.text2))
        BasicText(
            name,
            style = ZoomType.subhead.copy(
                color = if (onClick != null) c.ink else c.text,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

private class WingRevealShape(private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val extra = size.width * 0.04f
        val half = size.width / 2f
        val w = half * progress + extra * progress
        return Outline.Rectangle(Rect(half - w, 0f, half + w, size.height))
    }
}

@Composable
private fun MiniWingScene(replay: Int, tint: Color) {
    val body = remember { Animatable(0f) }
    val blade = remember { Animatable(0f) }
    val halo = remember { Animatable(0f) }

    LaunchedEffect(replay) {
        if (replay == 0) {
            launch {
                body.animateTo(1f, tween(900, easing = CubicBezierEasing(0.22f, 0.9f, 0.28f, 1f)))
            }
            launch {
                delay(320)
                blade.animateTo(1f, tween(1150, easing = CubicBezierEasing(0.16f, 0.84f, 0.3f, 1f)))
            }
            launch {
                delay(620)
                halo.animateTo(1f, tween(900, easing = CubicBezierEasing(0.22f, 0.9f, 0.28f, 1f)))
            }
        } else {
            blade.snapTo(0f)
            halo.snapTo(0f)
            launch {
                delay(30)
                blade.animateTo(1f, tween(1150, easing = CubicBezierEasing(0.16f, 0.84f, 0.3f, 1f)))
            }
            launch {
                delay(240)
                halo.animateTo(1f, tween(900, easing = CubicBezierEasing(0.22f, 0.9f, 0.28f, 1f)))
            }
        }
    }

    val brightness = 0.45f + 0.55f * body.value
    val matrix = ColorMatrix().apply { setToScale(brightness, brightness, brightness, 1f) }

    Box(Modifier.fillMaxWidth(0.92f), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.wing_body),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.FillWidth,
            alpha = body.value,
            colorFilter = ColorFilter.colorMatrix(matrix),
        )
        Image(
            painter = painterResource(R.drawable.wing_blade),
            contentDescription = null,
            modifier = Modifier
                .matchParentSize()
                .clip(WingRevealShape(blade.value)),
            contentScale = ContentScale.FillWidth,
            alpha = if (blade.value <= 0f) 0f else 1f,
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            WING_GLOW.copy(alpha = 0.16f * halo.value),
                            tint.copy(alpha = 0.14f * halo.value),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
    }
}
