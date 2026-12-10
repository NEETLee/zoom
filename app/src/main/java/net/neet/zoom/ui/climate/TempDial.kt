package net.neet.zoom.ui.climate

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.neet.zoom.core.designsystem.component.ZoomIcon
import net.neet.zoom.core.designsystem.icon.ZoomIcons
import net.neet.zoom.core.designsystem.theme.ZoomDimens
import net.neet.zoom.core.designsystem.theme.ZoomTheme
import net.neet.zoom.core.designsystem.theme.ZoomType
import net.neet.zoom.core.model.normalizeAirTemperature
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 空调温控范围 18–32°，本车远控只接受整度：
 * 实车下发 24.5（`airTempSupplement=5`）车端会当成 25 执行。
 * 所以这里只做整度，UI 上也别再显示 `.0` 假精度。
 */
internal const val AirTempMin = 18f
internal const val AirTempMax = 32f
internal const val AirTempStep = 1f

internal fun snapAirTemp(raw: Float): Float = raw.roundToInt().toFloat().coerceIn(AirTempMin, AirTempMax)

internal fun parseAirTemp(raw: String): Float =
    (normalizeAirTemperature(raw) ?: 24).toFloat()

internal fun formatAirTemp(value: Float): String = snapAirTemp(value).roundToInt().toString()

@Composable
internal fun TempControl(
    value: Float,
    onValueChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    onStepCommit: (Float) -> Unit = onCommit,
    caption: String,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    fun step(delta: Float) {
        val next = snapAirTemp(value + delta)
        if (next == value) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onValueChange(next)
        onStepCommit(next)
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        TempDial(
            value = value,
            onValueChange = onValueChange,
            onCommit = onCommit,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            TempStepButton(ZoomIcons.Minus, enabled = value > AirTempMin) { step(-AirTempStep) }
            Spacer(Modifier.width(28.dp))
            BasicText(caption, style = ZoomType.subhead.copy(color = ZoomTheme.colors.text2))
            Spacer(Modifier.width(28.dp))
            TempStepButton(ZoomIcons.Plus, enabled = value < AirTempMax) { step(AirTempStep) }
        }
    }
}

@Composable
private fun TempStepButton(
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = ZoomTheme.colors
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(c.card3)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ZoomIcon(icon, Modifier.size(22.dp), if (enabled) c.text else c.text3)
    }
}

@Composable
private fun TempDial(
    value: Float,
    onValueChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    val c = ZoomTheme.colors
    val t = snapAirTemp(value)
    val p = ((t - AirTempMin) / (AirTempMax - AirTempMin)).coerceIn(0f, 1f)
    val changeState = rememberUpdatedState(onValueChange)
    val commitState = rememberUpdatedState(onCommit)
    val view = LocalView.current
    Box(Modifier.size(258.dp)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var last = t
                        fun apply(pos: Offset) {
                            val next = tempAt(pos, size.width.toFloat(), size.height.toFloat())
                            if (next != last) {
                                last = next
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                changeState.value(next)
                            }
                        }
                        apply(down.position)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            apply(change.position)
                            change.consume()
                        }
                        commitState.value(last)
                    }
                },
        ) {
            val stroke = 14.dp.toPx()
            val r = 108.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            val arcSize = Size(r * 2, r * 2)
            val topLeft = Offset(cx - r, cy - r)
            val track = Stroke(width = stroke, cap = StrokeCap.Round)
            drawArc(
                color = c.card3,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = track,
            )
            drawArc(
                color = c.live,
                startAngle = 135f,
                sweepAngle = 270f * p,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = track,
            )
            val steps = ((AirTempMax - AirTempMin) / AirTempStep).roundToInt()
            for (i in 0..steps) {
                val a = Math.toRadians((135.0 + i.toDouble() / steps * 270.0))
                val major = i % 2 == 0
                val inner = r - if (major) 20.dp.toPx() else 17.dp.toPx()
                val outer = r - 13.dp.toPx()
                val cos = cos(a).toFloat()
                val sin = sin(a).toFloat()
                drawLine(
                    color = c.text3.copy(alpha = if (major) 0.75f else 0.35f),
                    start = Offset(cx + inner * cos, cy + inner * sin),
                    end = Offset(cx + outer * cos, cy + outer * sin),
                    strokeWidth = if (major) 1.6.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            val knobA = Math.toRadians((135.0 + p * 270.0))
            drawCircle(
                color = c.knob,
                radius = 10.dp.toPx(),
                center = Offset(cx + r * cos(knobA).toFloat(), cy + r * sin(knobA).toFloat()),
            )
            drawCircle(
                color = c.live,
                radius = 10.dp.toPx(),
                center = Offset(cx + r * cos(knobA).toFloat(), cy + r * sin(knobA).toFloat()),
                style = Stroke(width = 3.5.dp.toPx()),
            )
        }
        val whole = formatAirTemp(t)
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                buildAnnotatedString {
                    withStyle(ZoomType.display.toSpanStyle().copy(color = c.text, fontSize = 64.sp)) {
                        append(whole)
                    }
                    withStyle(SpanStyle(color = c.text2, fontSize = ZoomDimens.xl, fontWeight = FontWeight.Medium, baselineShift = BaselineShift(0.9f))) {
                        append("°")
                    }
                },
            )
        }
    }
}

private fun tempAt(pos: Offset, w: Float, h: Float): Float {
    val dx = pos.x - w / 2f
    val dy = pos.y - h / 2f
    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
    var fromStart = deg - 135.0
    if (fromStart < 0) fromStart += 360.0
    val clamped = when {
        fromStart > 270.0 && fromStart < 315.0 -> 270.0
        fromStart >= 315.0 -> 0.0
        else -> fromStart.coerceIn(0.0, 270.0)
    }
    val raw = AirTempMin + (clamped / 270.0).toFloat() * (AirTempMax - AirTempMin)
    return snapAirTemp(raw)
}
