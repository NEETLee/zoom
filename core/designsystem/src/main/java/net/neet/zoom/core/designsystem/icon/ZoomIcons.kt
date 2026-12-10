package net.neet.zoom.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import java.util.IdentityHashMap

// 由 scripts/gen_icons.py 生成，别手改：改那边的清单再跑一遍。

private val Ink = SolidColor(Color.White)

private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "MingCute.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

/**
 * 全套图标来自 [MingCute](https://www.mingcute.com/)（Apache-2.0，见 third_party/MingCute-LICENSE.txt），
 * 线性 2px 描边 / 填充成对，尾门图标采用 `cbi:tesla-trunk`（MIT）。路径编译期写死，启动时 [warm] 一次建好。
 * 路径一律白色，由 ColorFilter 着色。
 */
object ZoomIcons {
    fun warm() {
        Car
    }

    /** 选中 / 开启时用的填充版；没有填充版的原样返回。 */
    fun filled(icon: ImageVector): ImageVector = fills[icon] ?: icon

    /** `mingcute:car-line` */
    val Car: ImageVector = icon("car-line") {
        path(fill = Ink) {
            moveTo(8f, 14.5f)
            arcToRelative(0.5f, 0.5f, 0f, true, true, -1f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
            moveToRelative(9f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, true, true, -1f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
        }
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(3f, 9f)
            reflectiveCurveToRelative(4f, 2f, 9f, 2f)
            reflectiveCurveToRelative(9f, -2f, 9f, -2f)
            moveTo(8f, 14.5f)
            arcToRelative(0.5f, 0.5f, 0f, true, true, -1f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
            close()
            moveToRelative(9f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, true, true, -1f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
            close()
            moveToRelative(3f, 4f)
            verticalLineToRelative(1f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, -1f, 0f)
            verticalLineToRelative(-1f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
            close()
            moveToRelative(-15f, 0f)
            verticalLineToRelative(1f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, -1f, 0f)
            verticalLineToRelative(-1f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
            close()
            moveToRelative(-2f, -5.028f)
            verticalLineTo(16f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineToRelative(14f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            verticalLineToRelative(-2.528f)
            arcToRelative(2f, 2f, 0f, false, false, -0.211f, -0.894f)
            lineToRelative(-3.236f, -6.472f)
            arcTo(2f, 2f, 0f, false, false, 15.763f, 5f)
            horizontalLineTo(8.237f)
            arcToRelative(2f, 2f, 0f, false, false, -1.789f, 1.106f)
            lineToRelative(-3.236f, 6.472f)
            arcToRelative(2f, 2f, 0f, false, false, -0.211f, 0.894f)
            close()
        }
    }

    /** `mingcute:car-fill` */
    val CarFill: ImageVector = icon("car-fill") {
        path(fill = Ink) {
            moveTo(15.764f, 4f)
            arcToRelative(3f, 3f, 0f, false, true, 2.683f, 1.658f)
            lineToRelative(1.385f, 2.77f)
            quadToRelative(0.367f, -0.15f, 0.72f, -0.323f)
            arcToRelative(1f, 1f, 0f, false, true, 0.895f, 1.79f)
            quadToRelative(-0.361f, 0.16f, -0.726f, 0.311f)
            lineToRelative(0.963f, 1.925f)
            arcTo(3f, 3f, 0f, false, true, 22f, 13.47f)
            verticalLineTo(16f)
            arcToRelative(3f, 3f, 0f, false, true, -1f, 2.236f)
            verticalLineTo(19.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -3f, 0f)
            verticalLineTo(19f)
            horizontalLineTo(6f)
            verticalLineToRelative(0.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -3f, 0f)
            verticalLineToRelative(-1.264f)
            arcTo(3f, 3f, 0f, false, true, 2f, 16f)
            verticalLineToRelative(-2.528f)
            arcToRelative(3f, 3f, 0f, false, true, 0.316f, -1.341f)
            lineToRelative(0.955f, -1.91f)
            quadToRelative(-0.363f, -0.153f, -0.715f, -0.325f)
            arcToRelative(1.01f, 1.01f, 0f, false, true, -0.45f, -1.343f)
            arcToRelative(1f, 1f, 0f, false, true, 1.341f, -0.448f)
            quadToRelative(0.355f, 0.173f, 0.72f, 0.324f)
            lineToRelative(1.386f, -2.77f)
            arcTo(3f, 3f, 0f, false, true, 8.236f, 4f)
            close()
            moveTo(7.5f, 13f)
            arcToRelative(1.5f, 1.5f, 0f, true, false, 0f, 3f)
            arcToRelative(1.5f, 1.5f, 0f, false, false, 0f, -3f)
            moveToRelative(9f, 0f)
            arcToRelative(1.5f, 1.5f, 0f, true, false, 0f, 3f)
            arcToRelative(1.5f, 1.5f, 0f, false, false, 0f, -3f)
            moveTo(8.236f, 6f)
            arcToRelative(1f, 1f, 0f, false, false, -0.894f, 0.553f)
            lineTo(6.072f, 9.09f)
            curveTo(7.62f, 9.555f, 9.705f, 10f, 12f, 10f)
            reflectiveCurveToRelative(4.38f, -0.445f, 5.928f, -0.91f)
            lineToRelative(-1.27f, -2.537f)
            arcTo(1f, 1f, 0f, false, false, 15.764f, 6f)
            close()
        }
    }

    /** `mingcute:magic-2-line` */
    val Scene: ImageVector = icon("magic-2-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveToRelative(6.044f, 6.05f)
            lineToRelative(2.122f, 2.122f)
            moveTo(10.994f, 11f)
            lineToRelative(9.192f, 9.192f)
            moveTo(15.944f, 6.05f)
            lineToRelative(-2.122f, 2.122f)
            moveToRelative(-5.656f, 5.656f)
            lineTo(6.044f, 15.95f)
            moveTo(17.994f, 11f)
            horizontalLineToRelative(-3f)
            moveToRelative(-8f, 0f)
            horizontalLineToRelative(-3f)
            moveToRelative(7f, 7f)
            verticalLineToRelative(-3f)
            moveToRelative(0f, -8f)
            verticalLineTo(4f)
        }
    }

    /** `mingcute:magic-2-fill` */
    val SceneFill: ImageVector = icon("magic-2-fill") {
        path(stroke = Ink, strokeLineWidth = 3f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveToRelative(6.045f, 6.05f)
            lineToRelative(1.413f, 1.413f)
            moveTo(12f, 12f)
            lineToRelative(8.187f, 8.192f)
            moveTo(15.944f, 6.05f)
            lineToRelative(-1.411f, 1.412f)
            moveToRelative(-7.071f, 7.07f)
            lineTo(6.045f, 15.95f)
            moveTo(17.995f, 11f)
            horizontalLineToRelative(-2.05f)
            moveToRelative(-9.9f, 0f)
            horizontalLineToRelative(-2.05f)
            moveToRelative(7f, 7f)
            verticalLineToRelative(-2.05f)
            moveToRelative(0f, -9.9f)
            verticalLineTo(4f)
        }
    }

    /** `mingcute:flash-line` */
    val Energy: ImageVector = icon("flash-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(13.182f, 10f)
            lineTo(14f, 2f)
            lineTo(4f, 14f)
            horizontalLineToRelative(6.818f)
            lineTo(10f, 22f)
            lineToRelative(10f, -12f)
            close()
        }
    }

    /** `mingcute:flash-fill` */
    val EnergyFill: ImageVector = icon("flash-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(13.232f, 1.36f)
            curveToRelative(0.632f, -0.758f, 1.863f, -0.24f, 1.763f, 0.742f)
            lineTo(14.289f, 9f)
            horizontalLineTo(20f)
            arcToRelative(1f, 1f, 0f, false, true, 0.768f, 1.64f)
            lineToRelative(-10f, 12f)
            curveToRelative(-0.632f, 0.759f, -1.863f, 0.24f, -1.763f, -0.741f)
            lineTo(9.711f, 15f)
            horizontalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, -0.768f, -1.64f)
            close()
        }
    }

    /** `mingcute:user-3-line` */
    val Me: ImageVector = icon("user-3-line") {
        path(stroke = Ink, strokeLineWidth = 2f) {
            moveTo(20f, 18.5f)
            curveToRelative(0f, 1.933f, -3.582f, 2.5f, -8f, 2.5f)
            reflectiveCurveToRelative(-8f, -0.567f, -8f, -2.5f)
            reflectiveCurveTo(7.582f, 14f, 12f, 14f)
            reflectiveCurveToRelative(8f, 2.567f, 8f, 4.5f)
            close()
            moveTo(16f, 7f)
            arcToRelative(4f, 4f, 0f, true, true, -8f, 0f)
            arcToRelative(4f, 4f, 0f, false, true, 8f, 0f)
            close()
        }
    }

    /** `mingcute:user-3-fill` */
    val MeFill: ImageVector = icon("user-3-fill") {
        path(fill = Ink) {
            moveTo(12f, 13f)
            curveToRelative(2.396f, 0f, 4.575f, 0.694f, 6.178f, 1.672f)
            curveToRelative(0.8f, 0.489f, 1.484f, 1.064f, 1.978f, 1.69f)
            curveToRelative(0.486f, 0.615f, 0.844f, 1.351f, 0.844f, 2.138f)
            curveToRelative(0f, 0.845f, -0.411f, 1.512f, -1.003f, 1.986f)
            curveToRelative(-0.56f, 0.45f, -1.299f, 0.747f, -2.084f, 0.955f)
            curveTo(16.336f, 21.86f, 14.23f, 22f, 12f, 22f)
            reflectiveCurveToRelative(-4.336f, -0.14f, -5.913f, -0.559f)
            curveToRelative(-0.785f, -0.207f, -1.524f, -0.505f, -2.084f, -0.955f)
            curveTo(3.41f, 20.012f, 3f, 19.345f, 3f, 18.5f)
            curveToRelative(0f, -0.787f, 0.358f, -1.523f, 0.844f, -2.139f)
            curveToRelative(0.494f, -0.625f, 1.178f, -1.2f, 1.978f, -1.69f)
            curveTo(7.425f, 13.695f, 9.605f, 13f, 12f, 13f)
            moveToRelative(0f, -11f)
            arcToRelative(5f, 5f, 0f, true, true, 0f, 10f)
            arcToRelative(5f, 5f, 0f, false, true, 0f, -10f)
        }
    }

    /** `mingcute:lock-line` */
    val Lock: ImageVector = icon("lock-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 15f)
            verticalLineToRelative(2f)
            moveToRelative(0f, -2f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, 2f)
            close()
            moveToRelative(5f, -6f)
            verticalLineTo(8f)
            arcTo(5f, 5f, 0f, false, false, 7f, 8f)
            verticalLineToRelative(1f)
            close()
            moveTo(5f, 21f)
            horizontalLineToRelative(14f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            verticalLineTo(10f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(10f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            close()
        }
    }

    /** `mingcute:lock-fill` */
    val LockFill: ImageVector = icon("lock-fill") {
        path(fill = Ink) {
            moveTo(12f, 2f)
            arcToRelative(6f, 6f, 0f, false, true, 6f, 6f)
            horizontalLineToRelative(1f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(10f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(10f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(1f)
            arcToRelative(6f, 6f, 0f, false, true, 6f, -6f)
            moveToRelative(-0.107f, 10.005f)
            arcTo(1.998f, 1.998f, 0f, false, false, 11f, 15.729f)
            verticalLineTo(17f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            verticalLineToRelative(-1.27f)
            arcToRelative(1.997f, 1.997f, 0f, false, false, -0.894f, -3.725f)
            arcToRelative(1f, 1f, 0f, false, false, -0.213f, 0f)
            moveTo(12f, 4f)
            arcToRelative(4f, 4f, 0f, false, false, -4f, 4f)
            horizontalLineToRelative(8f)
            arcToRelative(4f, 4f, 0f, false, false, -4f, -4f)
        }
    }

    /** `mingcute:unlock-line` */
    val Unlock: ImageVector = icon("unlock-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 15f)
            verticalLineToRelative(2f)
            moveToRelative(0f, -2f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, 2f)
            close()
            moveTo(7f, 9f)
            verticalLineTo(8f)
            arcToRelative(5f, 5f, 0f, false, true, 7.5f, -4.33f)
            moveToRelative(3.875f, -0.615f)
            lineToRelative(-0.13f, 0.483f)
            moveToRelative(1.414f, 2.448f)
            lineToRelative(0.966f, 0.26f)
            moveTo(5f, 21f)
            horizontalLineToRelative(14f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            verticalLineTo(10f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(10f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            close()
        }
    }

    /** `mingcute:unlock-fill` */
    val UnlockFill: ImageVector = icon("unlock-fill") {
        path(fill = Ink) {
            moveTo(12f, 2f)
            curveToRelative(1.091f, 0f, 2.117f, 0.293f, 3.001f, 0.804f)
            arcToRelative(1f, 1f, 0f, false, true, -1.002f, 1.731f)
            arcTo(4f, 4f, 0f, false, false, 8f, 8f)
            horizontalLineToRelative(11f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(10f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(10f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(1f)
            arcToRelative(6f, 6f, 0f, false, true, 6f, -6f)
            moveToRelative(-0.107f, 10.005f)
            arcTo(1.998f, 1.998f, 0f, false, false, 11f, 15.729f)
            verticalLineTo(17f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            verticalLineToRelative(-1.27f)
            arcToRelative(1.997f, 1.997f, 0f, false, false, -0.894f, -3.725f)
            arcToRelative(1f, 1f, 0f, false, false, -0.213f, 0f)
            moveToRelative(6.8f, -6.276f)
            arcToRelative(1f, 1f, 0f, false, true, 1.225f, -0.708f)
            lineToRelative(0.966f, 0.26f)
            arcToRelative(1f, 1f, 0f, true, true, -0.518f, 1.93f)
            lineToRelative(-0.966f, -0.258f)
            arcToRelative(1f, 1f, 0f, false, true, -0.707f, -1.224f)
            moveTo(17.41f, 2.796f)
            arcToRelative(1f, 1f, 0f, false, true, 1.932f, 0.517f)
            lineToRelative(-0.13f, 0.484f)
            arcToRelative(1f, 1f, 0f, false, true, -1.932f, -0.518f)
            close()
        }
    }

    /** `mingcute:fan-line` */
    val Ac: ImageVector = icon("fan-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(11f, 11.075f)
            curveTo(8.995f, 9.688f, 6f, 6.092f, 9.224f, 3.674f)
            curveToRelative(0.948f, -0.711f, 3.263f, -1.486f, 5.576f, 0.826f)
            curveToRelative(0.996f, 0.997f, 0.216f, 1.527f, -0.72f, 2.165f)
            curveToRelative(-0.37f, 0.25f, -0.762f, 0.517f, -1.08f, 0.835f)
            curveToRelative(-0.786f, 0.787f, -1.277f, 2.095f, -0.537f, 3.575f)
            lineToRelative(0.183f, 0.368f)
            quadToRelative(0.126f, -0.22f, 0.28f, -0.442f)
            curveToRelative(1.387f, -2.005f, 4.983f, -5f, 7.4f, -1.776f)
            curveToRelative(0.712f, 0.948f, 1.487f, 3.263f, -0.826f, 5.576f)
            curveToRelative(-0.996f, 0.996f, -1.527f, 0.215f, -2.164f, -0.721f)
            curveToRelative(-0.25f, -0.369f, -0.518f, -0.761f, -0.836f, -1.08f)
            curveToRelative(-0.786f, -0.786f, -2.094f, -1.277f, -3.575f, -0.537f)
            lineToRelative(-0.367f, 0.184f)
            quadToRelative(0.22f, 0.126f, 0.442f, 0.279f)
            curveToRelative(2.005f, 1.387f, 5f, 4.983f, 1.776f, 7.401f)
            curveToRelative(-0.948f, 0.711f, -3.263f, 1.487f, -5.576f, -0.826f)
            curveToRelative(-0.996f, -0.997f, -0.216f, -1.527f, 0.721f, -2.165f)
            curveToRelative(0.368f, -0.25f, 0.76f, -0.517f, 1.08f, -0.835f)
            curveToRelative(0.785f, -0.787f, 1.277f, -2.095f, 0.537f, -3.575f)
            lineToRelative(-0.184f, -0.368f)
            arcToRelative(6f, 6f, 0f, false, true, -0.28f, 0.443f)
            curveToRelative(-1.387f, 2.004f, -4.982f, 5f, -7.4f, 1.775f)
            curveToRelative(-0.712f, -0.948f, -1.487f, -3.262f, 0.826f, -5.575f)
            curveToRelative(0.996f, -0.997f, 1.527f, -0.216f, 2.164f, 0.72f)
            curveToRelative(0.25f, 0.369f, 0.518f, 0.761f, 0.836f, 1.08f)
            curveToRelative(0.786f, 0.786f, 2.095f, 1.277f, 3.575f, 0.537f)
            lineToRelative(0.368f, -0.184f)
            arcToRelative(6f, 6f, 0f, false, true, -0.443f, -0.279f)
            close()
        }
    }

    /** `mingcute:fan-fill` */
    val AcFill: ImageVector = icon("fan-fill") {
        path(fill = Ink) {
            moveTo(9f, 3.001f)
            curveToRelative(1.024f, -0.768f, 4f, -1.5f, 6.5f, 1f)
            curveToRelative(0.953f, 0.953f, 0.635f, 1.899f, -1.5f, 3.5f)
            curveToRelative(-0.962f, 0.721f, -2.3f, 1.9f, -1.5f, 3.5f)
            curveToRelative(1.5f, -2.167f, 5.5f, -6f, 8.5f, -2f)
            curveToRelative(0.768f, 1.025f, 1.5f, 4f, -1f, 6.5f)
            curveToRelative(-0.953f, 0.953f, -1.899f, 0.635f, -3.5f, -1.5f)
            curveToRelative(-0.721f, -0.961f, -1.9f, -2.3f, -3.5f, -1.5f)
            curveToRelative(2.166f, 1.5f, 6f, 5.5f, 2f, 8.5f)
            curveToRelative(-1.025f, 0.768f, -4f, 1.5f, -6.5f, -1f)
            curveToRelative(-0.953f, -0.953f, -0.635f, -1.899f, 1.5f, -3.5f)
            curveToRelative(0.961f, -0.721f, 2.3f, -1.9f, 1.5f, -3.5f)
            curveToRelative(-1.5f, 2.167f, -5.5f, 6f, -8.5f, 2f)
            curveToRelative(-0.768f, -1.025f, -1.5f, -4f, 1f, -6.5f)
            curveToRelative(0.953f, -0.953f, 1.899f, -0.635f, 3.5f, 1.5f)
            curveToRelative(0.721f, 0.962f, 1.9f, 2.3f, 3.5f, 1.5f)
            curveToRelative(-2.167f, -1.5f, -6f, -5.5f, -2f, -8.5f)
        }
    }

    /** `mingcute:car-window-line` */
    val Win: ImageVector = icon("car-window-line") {
        path(fill = Ink) {
            moveTo(15f, 14f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            close()
            moveToRelative(1f, 2f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            close()
            moveToRelative(4f, -10f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(13f)
            horizontalLineToRelative(2f)
            verticalLineTo(6f)
            close()
            moveToRelative(-1f, 14f)
            verticalLineToRelative(-1f)
            horizontalLineTo(5f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(14f)
            close()
            moveTo(13f, 4f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(5f)
            verticalLineTo(3f)
            horizontalLineToRelative(-5f)
            close()
            moveTo(4f, 19f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(-5.667f)
            horizontalLineTo(3f)
            verticalLineTo(19f)
            close()
            moveToRelative(0.8f, -8.067f)
            lineToRelative(0.8f, 0.6f)
            lineTo(9f, 7f)
            lineToRelative(-0.8f, -0.6f)
            lineToRelative(-0.8f, -0.6f)
            lineTo(4f, 10.333f)
            close()
            moveTo(4.5f, 12f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(15f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-15f)
            close()
            moveTo(15f, 15f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-1f)
            close()
            moveTo(4f, 13.333f)
            horizontalLineToRelative(1f)
            arcToRelative(3f, 3f, 0f, false, true, 0.6f, -1.8f)
            lineToRelative(-0.8f, -0.6f)
            lineToRelative(-0.8f, -0.6f)
            arcToRelative(5f, 5f, 0f, false, false, -1f, 3f)
            close()
            moveTo(13f, 4f)
            verticalLineTo(3f)
            arcToRelative(7f, 7f, 0f, false, false, -5.6f, 2.8f)
            lineToRelative(0.8f, 0.6f)
            lineToRelative(0.8f, 0.6f)
            arcToRelative(5f, 5f, 0f, false, true, 4f, -2f)
            close()
            moveTo(5f, 20f)
            verticalLineToRelative(-1f)
            horizontalLineTo(3f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            close()
            moveToRelative(15f, -1f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(2f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            close()
            moveToRelative(0f, -13f)
            horizontalLineToRelative(1f)
            arcToRelative(3f, 3f, 0f, false, false, -3f, -3f)
            verticalLineToRelative(2f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            close()
        }
    }

    /** `mingcute:car-window-fill` */
    val WinFill: ImageVector = icon("car-window-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(7.4f, 5.8f)
            arcTo(7f, 7f, 0f, false, true, 13f, 3f)
            horizontalLineToRelative(5f)
            arcToRelative(3f, 3f, 0f, false, true, 3f, 3f)
            verticalLineToRelative(13f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineToRelative(-5.667f)
            arcToRelative(5f, 5f, 0f, false, true, 1f, -3f)
            close()
            moveTo(13f, 5f)
            arcToRelative(5f, 5f, 0f, false, false, -4f, 2f)
            lineToRelative(-3f, 4f)
            horizontalLineToRelative(13f)
            verticalLineTo(6f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            close()
            moveToRelative(2f, 9f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            horizontalLineToRelative(1f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            close()
        }
    }

    /** `zoom:trunk` */
    val Trunk: ImageVector = icon("zoom:trunk") {
        path(fill = Ink) {
            moveToRelative(21.548f, 13.358f)
            lineToRelative(-0.248f, -0.473f)
            lineToRelative(0.013f, -1.291f)
            curveToRelative(0.005f, -0.206f, 0.27f, -0.022f, 0.339f, -0.215f)
            lineToRelative(0.255f, -0.891f)
            curveToRelative(0.34f, -0.635f, -0.577f, -1.621f, -0.912f, -1.557f)
            lineToRelative(-3.267f, -0.687f)
            arcToRelative(11.4f, 11.4f, 0f, false, true, -1.768f, -0.525f)
            lineToRelative(-0.267f, -0.1f)
            lineToRelative(2.293f, -2.324f)
            arcToRelative(0.816f, 0.816f, 0f, false, true, 1.322f, 0.135f)
            lineToRelative(0.307f, 0.377f)
            arcToRelative(1.115f, 1.115f, 0f, false, false, 1.582f, 0.148f)
            arcToRelative(0.87f, 0.87f, 0f, false, false, 0.078f, -1.254f)
            lineToRelative(-1.424f, -1.343f)
            arcToRelative(1.574f, 1.574f, 0f, false, false, -2.41f, 0f)
            lineToRelative(-3.67f, 3.514f)
            lineToRelative(-5.249f, -2.034f)
            arcToRelative(5.9f, 5.9f, 0f, false, false, -2.139f, -0.4f)
            horizontalLineTo(3.046f)
            arcToRelative(1.046f, 1.046f, 0f, false, false, 0f, 2.092f)
            horizontalLineTo(6.1f)
            arcToRelative(5.4f, 5.4f, 0f, false, true, 1.932f, 0.365f)
            lineToRelative(7.121f, 2.758f)
            arcToRelative(13.5f, 13.5f, 0f, false, false, 2.035f, 0.608f)
            lineToRelative(0.652f, 0.14f)
            curveToRelative(0.7f, 0.152f, 1.844f, 0.126f, 1.5f, 0.759f)
            lineToRelative(-0.229f, 0.436f)
            lineToRelative(0.017f, 1.651f)
            lineToRelative(0.566f, 0.993f)
            arcToRelative(1.1f, 1.1f, 0f, false, true, 0.306f, 0.755f)
            verticalLineToRelative(0.585f)
            arcToRelative(1.08f, 1.08f, 0f, false, true, -1.08f, 1.08f)
            horizontalLineToRelative(-1.152f)
            curveToRelative(0.013f, -0.129f, 0.028f, -0.256f, 0.032f, -0.387f)
            curveToRelative(0f, -0.045f, 0.007f, -0.088f, 0.007f, -0.132f)
            arcToRelative(5.062f, 5.062f, 0f, true, false, -10.124f, 0f)
            verticalLineToRelative(0.085f)
            curveToRelative(0f, 0.147f, 0.017f, 0.29f, 0.032f, 0.434f)
            horizontalLineTo(3.046f)
            arcToRelative(1.047f, 1.047f, 0f, false, false, 0f, 2.093f)
            horizontalLineToRelative(5.383f)
            arcToRelative(5.027f, 5.027f, 0f, false, false, 8.633f, 0f)
            horizontalLineToRelative(2.3f)
            curveToRelative(1.509f, 0f, 2.613f, -0.681f, 2.613f, -2.189f)
            lineTo(22f, 14.32f)
            arcToRelative(1.8f, 1.8f, 0f, false, false, -0.452f, -0.962f)
            moveTo(10.2f, 16.233f)
            curveToRelative(0f, -0.032f, -0.01f, -0.063f, -0.01f, -0.1f)
            arcToRelative(2.551f, 2.551f, 0f, true, true, 5.1f, 0f)
            curveToRelative(0f, 0.041f, -0.01f, 0.079f, -0.012f, 0.12f)
            arcToRelative(2.5f, 2.5f, 0f, false, true, -0.053f, 0.4f)
            arcToRelative(2.55f, 2.55f, 0f, false, true, -1.386f, 1.773f)
            arcToRelative(2.46f, 2.46f, 0f, false, true, -2.24f, -0.023f)
            arcToRelative(2.57f, 2.57f, 0f, false, true, -1.4f, -2.173f)
            close()
        }
    }

    /** `mingcute:horn-2-line` */
    val Find: ImageVector = icon("horn-2-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveToRelative(9f, 15f)
            lineToRelative(-0.572f, 1.334f)
            arcToRelative(1f, 1f, 0f, false, false, 0.603f, 1.343f)
            lineToRelative(5.096f, 1.699f)
            arcToRelative(1f, 1f, 0f, false, false, 1.236f, -0.555f)
            lineTo(16f, 17.333f)
            moveTo(7f, 9.01f)
            verticalLineToRelative(4.98f)
            moveToRelative(13f, -2.49f)
            curveToRelative(0f, -2.87f, -0.407f, -4.722f, -0.701f, -5.688f)
            curveToRelative(-0.145f, -0.476f, -0.65f, -0.695f, -1.122f, -0.538f)
            lineToRelative(-10.86f, 3.62f)
            arcToRelative(1f, 1f, 0f, false, true, -0.633f, 0f)
            lineTo(5.316f, 8.44f)
            arcTo(1f, 1f, 0f, false, false, 4f, 9.387f)
            verticalLineToRelative(4.226f)
            arcToRelative(1f, 1f, 0f, false, false, 1.316f, 0.948f)
            lineToRelative(1.368f, -0.456f)
            arcToRelative(1f, 1f, 0f, false, true, 0.632f, 0f)
            lineToRelative(10.861f, 3.62f)
            curveToRelative(0.472f, 0.158f, 0.977f, -0.06f, 1.122f, -0.537f)
            curveToRelative(0.294f, -0.966f, 0.701f, -2.819f, 0.701f, -5.688f)
            close()
        }
    }

    /** `mingcute:horn-2-fill` */
    val FindFill: ImageVector = icon("horn-2-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(20.255f, 5.52f)
            curveToRelative(-0.331f, -1.087f, -1.464f, -1.504f, -2.394f, -1.194f)
            lineTo(7f, 7.946f)
            lineToRelative(-1.368f, -0.455f)
            arcTo(2f, 2f, 0f, false, false, 3f, 9.388f)
            verticalLineToRelative(4.225f)
            arcToRelative(2f, 2f, 0f, false, false, 2.632f, 1.898f)
            lineTo(7f, 15.055f)
            lineToRelative(0.778f, 0.259f)
            lineToRelative(-0.269f, 0.627f)
            arcToRelative(2f, 2f, 0f, false, false, 1.206f, 2.685f)
            lineToRelative(5.096f, 1.699f)
            arcToRelative(2f, 2f, 0f, false, false, 2.47f, -1.11f)
            lineToRelative(0.4f, -0.933f)
            lineToRelative(1.18f, 0.393f)
            curveToRelative(0.93f, 0.31f, 2.063f, -0.107f, 2.394f, -1.195f)
            curveToRelative(0.325f, -1.063f, 0.745f, -3.014f, 0.745f, -5.98f)
            curveToRelative(0f, -2.964f, -0.42f, -4.916f, -0.745f, -5.98f)
            moveToRelative(-5.477f, 12.127f)
            lineTo(9.682f, 15.95f)
            lineToRelative(-0.335f, 0.78f)
            lineToRelative(5.096f, 1.699f)
            close()
        }
    }

    /** `mingcute:volume-line` */
    val Horn: ImageVector = icon("volume-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(17f, 9.764f)
            arcTo(3f, 3f, 0f, false, true, 18f, 12f)
            curveToRelative(0f, 0.888f, -0.386f, 1.687f, -1f, 2.236f)
            moveToRelative(2f, -6.708f)
            arcTo(6f, 6f, 0f, false, true, 21f, 12f)
            arcToRelative(6f, 6f, 0f, false, true, -2f, 4.472f)
            moveTo(14f, 4f)
            verticalLineToRelative(16f)
            lineToRelative(-6.74f, -4.814f)
            arcTo(1f, 1f, 0f, false, false, 6.68f, 15f)
            horizontalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
            verticalLineToRelative(-4f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            horizontalLineToRelative(2.68f)
            arcToRelative(1f, 1f, 0f, false, false, 0.58f, -0.186f)
            close()
        }
    }

    /** `mingcute:volume-fill` */
    val HornFill: ImageVector = icon("volume-fill") {
        path(fill = Ink) {
            moveTo(13.26f, 3.299f)
            arcToRelative(1.1f, 1.1f, 0f, false, true, 1.74f, 0.894f)
            verticalLineToRelative(15.612f)
            arcToRelative(1.1f, 1.1f, 0f, false, true, -1.74f, 0.895f)
            lineToRelative(-6.58f, -4.701f)
            horizontalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineToRelative(-4f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(2.68f)
            close()
            moveToRelative(4.995f, 3.561f)
            arcToRelative(1f, 1f, 0f, false, true, 1.412f, -0.078f)
            arcTo(7f, 7f, 0f, false, true, 22f, 12f)
            arcToRelative(7f, 7f, 0f, false, true, -2.333f, 5.218f)
            arcToRelative(1f, 1f, 0f, false, true, -1.334f, -1.49f)
            arcTo(5f, 5f, 0f, false, false, 20f, 11.998f)
            curveToRelative(0f, -1.48f, -0.643f, -2.81f, -1.667f, -3.727f)
            arcToRelative(1f, 1f, 0f, false, true, -0.078f, -1.412f)
            moveToRelative(-2f, 2.237f)
            arcToRelative(1f, 1f, 0f, false, true, 1.412f, -0.079f)
            arcTo(4f, 4f, 0f, false, true, 19f, 11.998f)
            arcToRelative(4f, 4f, 0f, false, true, -1.333f, 2.982f)
            arcToRelative(1f, 1f, 0f, false, true, -1.334f, -1.49f)
            arcToRelative(1.996f, 1.996f, 0f, false, false, 0f, -2.981f)
            arcToRelative(1f, 1f, 0f, false, true, -0.078f, -1.412f)
        }
    }

    /** `mingcute:low-beam-headlights-line` */
    val Flash: ImageVector = icon("low-beam-headlights-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(8f, 6f)
            lineTo(3f, 8f)
            moveToRelative(5f, 3f)
            lineToRelative(-5f, 2f)
            moveToRelative(5f, 3f)
            lineToRelative(-5f, 2f)
            moveToRelative(8f, -6f)
            curveToRelative(0f, 1.694f, 0.095f, 3.197f, 0.226f, 4.468f)
            curveToRelative(0.25f, 2.418f, 2.759f, 3.65f, 4.98f, 2.663f)
            lineToRelative(0.225f, -0.1f)
            arcToRelative(7.694f, 7.694f, 0f, false, false, 0f, -14.062f)
            lineToRelative(-0.225f, -0.1f)
            curveToRelative(-2.221f, -0.987f, -4.73f, 0.245f, -4.98f, 2.663f)
            arcTo(44f, 44f, 0f, false, false, 11f, 12f)
        }
    }

    /** `mingcute:low-beam-headlights-fill` */
    val FlashFill: ImageVector = icon("low-beam-headlights-fill") {
        path(fill = Ink) {
            moveTo(10.232f, 7.43f)
            curveToRelative(0.33f, -3.195f, 3.633f, -4.694f, 6.38f, -3.473f)
            lineToRelative(0.225f, 0.1f)
            arcToRelative(8.694f, 8.694f, 0f, false, true, 0f, 15.888f)
            lineToRelative(-0.224f, 0.1f)
            curveToRelative(-2.748f, 1.221f, -6.051f, -0.28f, -6.381f, -3.474f)
            arcTo(45f, 45f, 0f, false, true, 10f, 12f)
            curveToRelative(0f, -1.731f, 0.097f, -3.27f, 0.232f, -4.57f)
            moveToRelative(-2.603f, 7.642f)
            arcToRelative(1f, 1f, 0f, false, true, 0.742f, 1.857f)
            lineToRelative(-5f, 2f)
            arcToRelative(1f, 1f, 0f, false, true, -0.742f, -1.857f)
            close()
            moveToRelative(0f, -5f)
            arcToRelative(1f, 1f, 0f, false, true, 0.742f, 1.857f)
            lineToRelative(-5f, 2f)
            arcToRelative(1f, 1f, 0f, false, true, -0.742f, -1.857f)
            close()
            moveToRelative(0f, -5f)
            arcToRelative(1f, 1f, 0f, false, true, 0.742f, 1.857f)
            lineToRelative(-5f, 2f)
            arcToRelative(1f, 1f, 0f, false, true, -0.742f, -1.857f)
            close()
        }
    }

    /** `mingcute:sun-line` */
    val Roof: ImageVector = icon("sun-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 4f)
            verticalLineTo(3f)
            moveToRelative(5.657f, 3.343f)
            lineToRelative(0.707f, -0.707f)
            moveTo(20f, 12f)
            horizontalLineToRelative(1f)
            moveToRelative(-3.343f, 5.657f)
            lineToRelative(0.707f, 0.707f)
            moveTo(12f, 20f)
            verticalLineToRelative(1f)
            moveToRelative(-5.657f, -3.343f)
            lineToRelative(-0.707f, 0.707f)
            moveTo(4f, 12f)
            horizontalLineTo(3f)
            moveToRelative(3.343f, -5.657f)
            lineToRelative(-0.707f, -0.707f)
            moveTo(17f, 12f)
            arcToRelative(5f, 5f, 0f, true, true, -10f, 0f)
            arcToRelative(5f, 5f, 0f, false, true, 10f, 0f)
            close()
        }
    }

    /** `mingcute:sun-fill` */
    val RoofFill: ImageVector = icon("sun-fill") {
        path(fill = Ink) {
            moveTo(12f, 19f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(1f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            verticalLineToRelative(-1f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            moveToRelative(6.364f, -2.05f)
            arcToRelative(1f, 1f, 0f, true, false, -1.414f, 1.414f)
            lineToRelative(0.707f, 0.707f)
            arcToRelative(1f, 1f, 0f, false, false, 1.414f, -1.414f)
            close()
            moveToRelative(-11.314f, 0f)
            arcToRelative(1f, 1f, 0f, false, false, -1.414f, 0f)
            lineToRelative(-0.707f, 0.707f)
            arcToRelative(1f, 1f, 0f, false, false, 1.414f, 1.414f)
            lineToRelative(0.707f, -0.707f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, -1.414f)
            moveTo(12f, 6f)
            arcToRelative(6f, 6f, 0f, true, false, 0f, 12f)
            arcToRelative(6f, 6f, 0f, false, false, 0f, -12f)
            moveToRelative(8f, 5f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            horizontalLineToRelative(1f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            close()
            moveTo(3f, 11f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            horizontalLineToRelative(1f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            close()
            moveToRelative(16.071f, -6.071f)
            arcToRelative(1f, 1f, 0f, false, false, -1.414f, 0f)
            lineToRelative(-0.707f, 0.707f)
            arcToRelative(1f, 1f, 0f, true, false, 1.414f, 1.414f)
            lineToRelative(0.707f, -0.707f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, -1.414f)
            moveToRelative(-12.728f, 0f)
            arcToRelative(1f, 1f, 0f, false, false, -1.414f, 1.414f)
            lineToRelative(0.707f, 0.707f)
            arcTo(1f, 1f, 0f, true, false, 7.05f, 5.636f)
            close()
            moveTo(12f, 2f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(1f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            verticalLineTo(3f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
        }
    }

    /** `mingcute:shield-line` */
    val Shield: ImageVector = icon("shield-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(9f, 12f)
            horizontalLineToRelative(6f)
            moveToRelative(-3f, 3f)
            verticalLineTo(9f)
            moveTo(8.422f, 19.211f)
            lineToRelative(3.354f, 1.677f)
            arcToRelative(0.5f, 0.5f, 0f, false, false, 0.448f, 0f)
            lineToRelative(3.354f, -1.677f)
            arcTo(8f, 8f, 0f, false, false, 20f, 12.056f)
            verticalLineTo(6.693f)
            arcToRelative(1f, 1f, 0f, false, false, -0.649f, -0.936f)
            lineToRelative(-7f, -2.625f)
            arcToRelative(1f, 1f, 0f, false, false, -0.702f, 0f)
            lineToRelative(-7f, 2.625f)
            arcTo(1f, 1f, 0f, false, false, 4f, 6.693f)
            verticalLineToRelative(5.363f)
            arcToRelative(8f, 8f, 0f, false, false, 4.422f, 7.155f)
            close()
        }
    }

    /** `mingcute:shield-fill` */
    val ShieldFill: ImageVector = icon("shield-fill") {
        path(fill = Ink) {
            moveTo(11.298f, 2.196f)
            arcToRelative(2f, 2f, 0f, false, true, 1.404f, 0f)
            lineToRelative(7f, 2.625f)
            arcTo(2f, 2f, 0f, false, true, 21f, 6.694f)
            verticalLineToRelative(5.362f)
            arcToRelative(9f, 9f, 0f, false, true, -4.975f, 8.05f)
            lineToRelative(-3.354f, 1.677f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.342f, 0f)
            lineToRelative(-3.354f, -1.677f)
            arcTo(9f, 9f, 0f, false, true, 3f, 12.056f)
            verticalLineTo(6.694f)
            arcTo(2f, 2f, 0f, false, true, 4.298f, 4.82f)
            close()
            moveTo(12f, 8f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(2f)
            horizontalLineTo(9f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, 2f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(2f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            horizontalLineToRelative(-2f)
            verticalLineTo(9f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
        }
    }

    /** `mingcute:location-line` */
    val Pin: ImageVector = icon("location-line") {
        path(stroke = Ink, strokeLineWidth = 2f) {
            moveTo(15f, 11f)
            arcToRelative(3f, 3f, 0f, true, true, -6f, 0f)
            arcToRelative(3f, 3f, 0f, false, true, 6f, 0f)
            close()
        }
        path(stroke = Ink, strokeLineWidth = 2f) {
            moveTo(20f, 11f)
            curveToRelative(0f, 5.396f, -5.896f, 9.108f, -7.565f, 10.05f)
            arcToRelative(0.87f, 0.87f, 0f, false, true, -0.87f, 0f)
            curveTo(9.895f, 20.108f, 4f, 16.396f, 4f, 11f)
            arcToRelative(8f, 8f, 0f, true, true, 16f, 0f)
            close()
        }
    }

    /** `mingcute:location-fill` */
    val PinFill: ImageVector = icon("location-fill") {
        path(fill = Ink) {
            moveTo(12f, 2f)
            arcToRelative(9f, 9f, 0f, false, true, 9f, 9f)
            curveToRelative(0f, 3.074f, -1.676f, 5.59f, -3.441f, 7.395f)
            curveToRelative(-1.776f, 1.815f, -3.759f, 3.033f, -4.632f, 3.526f)
            arcToRelative(1.87f, 1.87f, 0f, false, true, -1.854f, 0f)
            curveToRelative(-0.873f, -0.493f, -2.856f, -1.71f, -4.632f, -3.526f)
            curveTo(4.676f, 16.589f, 3f, 14.074f, 3f, 11f)
            arcToRelative(9f, 9f, 0f, false, true, 9f, -9f)
            moveToRelative(0f, 6f)
            arcToRelative(3f, 3f, 0f, true, false, 0f, 6f)
            arcToRelative(3f, 3f, 0f, false, false, 0f, -6f)
        }
    }

    /** `mingcute:heartbeat-line` */
    val Heart: ImageVector = icon("heartbeat-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(4f, 12f)
            horizontalLineToRelative(3f)
            lineToRelative(2.5f, -8f)
            lineTo(14f, 20f)
            lineToRelative(3f, -8f)
            horizontalLineToRelative(3f)
        }
    }

    /** `mingcute:heartbeat-fill` */
    val HeartFill: ImageVector = icon("heartbeat-fill") {
        path(stroke = Ink, strokeLineWidth = 3f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(4f, 12f)
            horizontalLineToRelative(3f)
            lineToRelative(2.5f, -8f)
            lineTo(14f, 20f)
            lineToRelative(3f, -8f)
            horizontalLineToRelative(3f)
        }
    }

    /** `mingcute:notification-line` */
    val Bell: ImageVector = icon("notification-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(15f, 17f)
            arcToRelative(3f, 3f, 0f, true, true, -6f, 0f)
            moveTo(6f, 9f)
            verticalLineToRelative(3.528f)
            arcToRelative(2f, 2f, 0f, false, true, -0.211f, 0.894f)
            lineToRelative(-1.717f, 3.433f)
            arcToRelative(0.1f, 0.1f, 0f, false, false, 0.09f, 0.145f)
            horizontalLineToRelative(15.676f)
            arcToRelative(0.1f, 0.1f, 0f, false, false, 0.09f, -0.145f)
            lineToRelative(-1.717f, -3.433f)
            arcToRelative(2f, 2f, 0f, false, true, -0.211f, -0.894f)
            verticalLineTo(9f)
            arcTo(6f, 6f, 0f, false, false, 6f, 9f)
            close()
        }
    }

    /** `mingcute:notification-fill` */
    val BellFill: ImageVector = icon("notification-fill") {
        path(fill = Ink) {
            moveTo(14.826f, 19f)
            arcTo(3f, 3f, 0f, false, true, 12f, 21f)
            arcToRelative(3f, 3f, 0f, false, true, -2.825f, -2f)
            close()
            moveTo(12f, 2f)
            arcToRelative(7f, 7f, 0f, false, true, 7f, 7f)
            verticalLineToRelative(3.528f)
            arcToRelative(1f, 1f, 0f, false, false, 0.106f, 0.447f)
            lineToRelative(1.717f, 3.433f)
            arcTo(1.1f, 1.1f, 0f, false, true, 19.838f, 18f)
            horizontalLineTo(4.162f)
            arcToRelative(1.1f, 1.1f, 0f, false, true, -0.984f, -1.592f)
            lineToRelative(1.717f, -3.433f)
            arcTo(1f, 1f, 0f, false, false, 5f, 12.528f)
            verticalLineTo(9f)
            arcToRelative(7f, 7f, 0f, false, true, 7f, -7f)
        }
    }

    /** `mingcute:left-line` */
    val Back: ImageVector = icon("left-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(14.657f, 17.657f)
            lineTo(9f, 12f)
            lineToRelative(5.657f, -5.657f)
        }
    }

    /** `mingcute:right-line` */
    val Chev: ImageVector = icon("right-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(9.343f, 6.343f)
            lineTo(15f, 12f)
            lineToRelative(-5.657f, 5.657f)
        }
    }

    /** `mingcute:battery-automotive-line` */
    val Batt: ImageVector = icon("battery-automotive-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(15f, 11f)
            verticalLineToRelative(4f)
            moveToRelative(-2f, -2f)
            horizontalLineToRelative(4f)
            moveTo(6f, 13f)
            horizontalLineToRelative(3f)
            moveTo(6f, 4f)
            verticalLineToRelative(2f)
            moveToRelative(11f, -2f)
            verticalLineToRelative(2f)
            moveTo(4f, 20f)
            horizontalLineToRelative(15f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            verticalLineTo(7f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(12f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            close()
        }
    }

    /** `mingcute:battery-automotive-fill` */
    val BattFill: ImageVector = icon("battery-automotive-fill") {
        path(fill = Ink) {
            moveTo(17f, 3f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(1f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(12f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(7f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(1f)
            verticalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, 2f, 0f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(9f)
            verticalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            moveToRelative(-2f, 7f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(-1f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(1f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            verticalLineToRelative(-1f)
            horizontalLineToRelative(1f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(-1f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            moveToRelative(-9f, 2f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            horizontalLineToRelative(3f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            close()
        }
    }

    /** `mingcute:navigation-line` */
    val Nav: ImageVector = icon("navigation-line") {
        path(stroke = Ink, strokeLineWidth = 2f) {
            moveToRelative(3.33f, 9.672f)
            lineToRelative(16.777f, -6.04f)
            arcToRelative(0.2f, 0.2f, 0f, false, true, 0.256f, 0.257f)
            lineToRelative(-6.04f, 16.777f)
            arcToRelative(0.2f, 0.2f, 0f, false, true, -0.374f, 0.005f)
            lineToRelative(-2.829f, -7.229f)
            arcToRelative(1f, 1f, 0f, false, false, -0.566f, -0.567f)
            lineToRelative(-7.229f, -2.828f)
            arcToRelative(0.2f, 0.2f, 0f, false, true, 0.005f, -0.375f)
            close()
        }
    }

    /** `mingcute:navigation-fill` */
    val NavFill: ImageVector = icon("navigation-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(19.768f, 2.693f)
            curveToRelative(0.956f, -0.343f, 1.88f, 0.58f, 1.536f, 1.536f)
            lineToRelative(-6.04f, 16.777f)
            curveToRelative(-0.375f, 1.042f, -1.842f, 1.063f, -2.246f, 0.03f)
            lineToRelative(-2.829f, -7.228f)
            lineToRelative(-7.228f, -2.828f)
            curveToRelative(-1.032f, -0.404f, -1.012f, -1.872f, 0.03f, -2.247f)
            close()
        }
    }

    /** `mingcute:add-line` */
    val Plus: ImageVector = icon("add-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(5f, 12f)
            horizontalLineToRelative(14f)
            moveToRelative(-7f, 7f)
            verticalLineTo(5f)
        }
    }

    /** `mingcute:minimize-line` */
    val Minus: ImageVector = icon("minimize-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(5f, 12f)
            horizontalLineToRelative(14f)
        }
    }

    /** `mingcute:settings-3-line` */
    val Gear: ImageVector = icon("settings-3-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(17.947f, 5.545f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, -0.171f, -0.447f)
            arcToRelative(9f, 9f, 0f, false, false, -2.684f, -1.551f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, -0.473f, 0.075f)
            curveToRelative(-0.761f, 0.548f, -1.658f, 0.88f, -2.619f, 0.88f)
            curveToRelative(-0.96f, 0f, -1.858f, -0.332f, -2.62f, -0.88f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, -0.473f, -0.075f)
            arcToRelative(9f, 9f, 0f, false, false, -2.683f, 1.552f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, -0.171f, 0.446f)
            curveToRelative(0.093f, 0.933f, -0.068f, 1.875f, -0.548f, 2.706f)
            curveToRelative(-0.48f, 0.832f, -1.215f, 1.443f, -2.07f, 1.828f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, -0.302f, 0.373f)
            arcToRelative(9f, 9f, 0f, false, false, 0f, 3.098f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, 0.301f, 0.373f)
            curveToRelative(0.856f, 0.386f, 1.59f, 0.997f, 2.07f, 1.828f)
            reflectiveCurveToRelative(0.642f, 1.773f, 0.549f, 2.706f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, 0.171f, 0.447f)
            arcToRelative(9f, 9f, 0f, false, false, 2.683f, 1.552f)
            curveToRelative(0.16f, 0.058f, 0.336f, 0.024f, 0.474f, -0.075f)
            curveToRelative(0.761f, -0.549f, 1.659f, -0.88f, 2.619f, -0.88f)
            reflectiveCurveToRelative(1.858f, 0.331f, 2.62f, 0.88f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, 0.473f, 0.075f)
            arcToRelative(9f, 9f, 0f, false, false, 2.683f, -1.552f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, 0.171f, -0.447f)
            curveToRelative(-0.093f, -0.933f, 0.068f, -1.875f, 0.548f, -2.706f)
            reflectiveCurveToRelative(1.215f, -1.442f, 2.07f, -1.828f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, 0.302f, -0.373f)
            arcToRelative(9f, 9f, 0f, false, false, 0f, -3.098f)
            arcToRelative(0.51f, 0.51f, 0f, false, false, -0.301f, -0.373f)
            curveToRelative(-0.856f, -0.385f, -1.59f, -0.996f, -2.07f, -1.828f)
            curveToRelative(-0.48f, -0.83f, -0.642f, -1.773f, -0.549f, -2.706f)
            close()
        }
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(15f, 12f)
            arcToRelative(3f, 3f, 0f, true, true, -6f, 0f)
            arcToRelative(3f, 3f, 0f, false, true, 6f, 0f)
            close()
        }
    }

    /** `mingcute:settings-3-fill` */
    val GearFill: ImageVector = icon("settings-3-fill") {
        path(fill = Ink) {
            moveTo(14.035f, 2.808f)
            curveToRelative(0.369f, -0.266f, 0.89f, -0.39f, 1.402f, -0.203f)
            arcToRelative(10f, 10f, 0f, false, true, 2.981f, 1.725f)
            curveToRelative(0.417f, 0.35f, 0.57f, 0.86f, 0.524f, 1.313f)
            curveToRelative(-0.075f, 0.752f, 0.058f, 1.48f, 0.42f, 2.106f)
            curveToRelative(0.361f, 0.627f, 0.924f, 1.106f, 1.615f, 1.417f)
            curveToRelative(0.414f, 0.187f, 0.782f, 0.576f, 0.875f, 1.113f)
            arcToRelative(10f, 10f, 0f, false, true, 0f, 3.44f)
            arcToRelative(1.51f, 1.51f, 0f, false, true, -0.875f, 1.114f)
            curveToRelative(-0.69f, 0.311f, -1.254f, 0.79f, -1.616f, 1.416f)
            curveToRelative(-0.361f, 0.627f, -0.494f, 1.354f, -0.419f, 2.106f)
            curveToRelative(0.046f, 0.452f, -0.107f, 0.964f, -0.524f, 1.313f)
            arcToRelative(10f, 10f, 0f, false, true, -2.981f, 1.724f)
            arcToRelative(1.51f, 1.51f, 0f, false, true, -1.402f, -0.202f)
            curveToRelative(-0.614f, -0.442f, -1.31f, -0.691f, -2.035f, -0.691f)
            curveToRelative(-0.724f, 0f, -1.42f, 0.249f, -2.035f, 0.691f)
            arcToRelative(1.51f, 1.51f, 0f, false, true, -1.402f, 0.202f)
            arcToRelative(10f, 10f, 0f, false, true, -2.981f, -1.724f)
            curveToRelative(-0.417f, -0.35f, -0.57f, -0.86f, -0.524f, -1.313f)
            curveToRelative(0.075f, -0.752f, -0.058f, -1.48f, -0.42f, -2.106f)
            curveToRelative(-0.361f, -0.627f, -0.925f, -1.105f, -1.615f, -1.416f)
            arcToRelative(1.51f, 1.51f, 0f, false, true, -0.876f, -1.114f)
            arcToRelative(10f, 10f, 0f, false, true, 0f, -3.44f)
            curveToRelative(0.094f, -0.537f, 0.462f, -0.926f, 0.876f, -1.113f)
            curveToRelative(0.69f, -0.311f, 1.254f, -0.79f, 1.616f, -1.417f)
            curveToRelative(0.361f, -0.627f, 0.494f, -1.354f, 0.419f, -2.106f)
            arcToRelative(1.51f, 1.51f, 0f, false, true, 0.524f, -1.313f)
            arcToRelative(10f, 10f, 0f, false, true, 2.981f, -1.725f)
            arcToRelative(1.51f, 1.51f, 0f, false, true, 1.402f, 0.203f)
            curveToRelative(0.614f, 0.442f, 1.31f, 0.691f, 2.035f, 0.691f)
            curveToRelative(0.724f, 0f, 1.42f, -0.249f, 2.035f, -0.691f)
            moveTo(12f, 8.999f)
            arcToRelative(3f, 3f, 0f, true, false, 0f, 6f)
            arcToRelative(3f, 3f, 0f, false, false, 0f, -6f)
        }
    }

    /** `mingcute:upload-2-line` */
    val Ota: ImageVector = icon("upload-2-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(20f, 16f)
            verticalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, 1f)
            horizontalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
            verticalLineToRelative(-4f)
            moveToRelative(8f, -12f)
            verticalLineToRelative(12f)
            moveTo(7.757f, 8.247f)
            lineTo(12f, 4.005f)
            lineToRelative(4.243f, 4.242f)
        }
    }

    /** `mingcute:upload-2-fill` */
    val OtaFill: ImageVector = icon("upload-2-fill") {
        path(stroke = Ink, strokeLineWidth = 3f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(20f, 16f)
            verticalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, 1f)
            horizontalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
            verticalLineToRelative(-4f)
            moveToRelative(8f, -12f)
            verticalLineToRelative(12f)
            moveTo(7.757f, 8.247f)
            lineTo(12f, 4.005f)
            lineToRelative(4.243f, 4.242f)
        }
    }

    /** `mingcute:book-2-line` */
    val Book: ImageVector = icon("book-2-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveToRelative(19f, 17f)
            lineToRelative(-0.553f, 1.106f)
            arcToRelative(2f, 2f, 0f, false, false, 0f, 1.788f)
            lineTo(19f, 21f)
            horizontalLineTo(7f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(11f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            close()
            moveToRelative(0f, 4f)
            horizontalLineTo(7.01f)
            arcToRelative(2f, 2f, 0f, true, true, 0f, -4f)
            horizontalLineTo(19f)
            moveToRelative(0f, 0f)
            horizontalLineToRelative(-2f)
            moveToRelative(-7f, -9f)
            horizontalLineToRelative(4f)
        }
    }

    /** `mingcute:book-2-fill` */
    val BookFill: ImageVector = icon("book-2-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(4f, 5f)
            arcToRelative(3f, 3f, 0f, false, true, 3f, -3f)
            horizontalLineToRelative(11f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(12.99f)
            curveToRelative(0f, 0.168f, -0.038f, 0.322f, -0.113f, 0.472f)
            lineToRelative(-0.545f, 1.09f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, 0.895f)
            lineToRelative(0.543f, 1.088f)
            arcTo(1f, 1f, 0f, false, true, 19f, 22f)
            horizontalLineTo(7f)
            arcToRelative(3f, 3f, 0f, false, true, -3f, -3f)
            close()
            moveToRelative(3f, 13f)
            horizontalLineToRelative(10.408f)
            arcToRelative(3f, 3f, 0f, false, false, 0f, 2f)
            horizontalLineTo(7f)
            arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
            moveToRelative(3f, -11f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, 2f)
            horizontalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            close()
        }
    }

    /** `mingcute:calendar-line` */
    val Calendar: ImageVector = icon("calendar-line") {
        path(fill = Ink) {
            moveTo(17f, 4f)
            arcToRelative(1f, 1f, 0f, true, false, -2f, 0f)
            close()
            moveToRelative(-2f, 2f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            close()
            moveTo(9f, 4f)
            arcToRelative(1f, 1f, 0f, false, false, -2f, 0f)
            close()
            moveTo(7f, 6f)
            arcToRelative(1f, 1f, 0f, false, false, 2f, 0f)
            close()
            moveTo(5f, 6f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(14f)
            verticalLineTo(5f)
            horizontalLineTo(5f)
            close()
            moveToRelative(15f, 1f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(12f)
            horizontalLineToRelative(2f)
            verticalLineTo(7f)
            close()
            moveToRelative(-1f, 13f)
            verticalLineToRelative(-1f)
            horizontalLineTo(5f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(14f)
            close()
            moveTo(4f, 19f)
            horizontalLineToRelative(1f)
            verticalLineTo(7f)
            horizontalLineTo(3f)
            verticalLineToRelative(12f)
            close()
            moveToRelative(0f, -8f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(16f)
            verticalLineToRelative(-2f)
            horizontalLineTo(4f)
            close()
            moveToRelative(12f, -7f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(2f)
            verticalLineTo(4f)
            close()
            moveTo(8f, 4f)
            horizontalLineTo(7f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(2f)
            verticalLineTo(4f)
            close()
            moveTo(5f, 20f)
            verticalLineToRelative(-1f)
            horizontalLineTo(3f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            close()
            moveToRelative(15f, -1f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(2f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            close()
            moveTo(19f, 6f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(2f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            close()
            moveTo(5f, 6f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            horizontalLineToRelative(2f)
            close()
        }
    }

    /** `mingcute:calendar-fill` */
    val CalendarFill: ImageVector = icon("calendar-fill") {
        path(fill = Ink) {
            moveTo(21f, 19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineToRelative(-7f)
            horizontalLineToRelative(18f)
            close()
            moveTo(16f, 3f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(2f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(3f)
            horizontalLineTo(3f)
            verticalLineTo(7f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(2f)
            verticalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, 2f, 0f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(6f)
            verticalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
        }
    }

    /** `mingcute:grid-line` */
    val Grid: ImageVector = icon("grid-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(20f, 5f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineToRelative(-4f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            horizontalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            close()
            moveTo(10f, 5f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            horizontalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            close()
            moveToRelative(10f, 10f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineToRelative(-4f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            horizontalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            close()
            moveToRelative(-10f, 0f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            horizontalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            close()
        }
    }

    /** `mingcute:grid-fill` */
    val GridFill: ImageVector = icon("grid-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(21f, 5f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            horizontalLineToRelative(-4f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            close()
            moveTo(11f, 5f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            close()
            moveToRelative(10f, 10f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            horizontalLineToRelative(-4f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            close()
            moveToRelative(-10f, 0f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineToRelative(4f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            close()
        }
    }

    /** `mingcute:key-2-line` */
    val Key: ImageVector = icon("key-2-line") {
        path(fill = Ink) {
            moveTo(16.24f, 8.26f)
            arcToRelative(0.5f, 0.5f, 0f, true, true, -1f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
        }
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12.633f, 13.913f)
            arcToRelative(5.502f, 5.502f, 0f, false, false, 6.29f, -8.84f)
            arcToRelative(5.5f, 5.5f, 0f, false, false, -9.122f, 5.587f)
            lineToRelative(-6.08f, 6.081f)
            verticalLineToRelative(2.829f)
            horizontalLineToRelative(4.242f)
            verticalLineToRelative(-2.83f)
            horizontalLineToRelative(2.828f)
            verticalLineToRelative(-2.828f)
            close()
        }
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(16.24f, 8.26f)
            arcToRelative(0.5f, 0.5f, 0f, true, true, -1f, 0f)
            arcToRelative(0.5f, 0.5f, 0f, false, true, 1f, 0f)
            close()
        }
    }

    /** `mingcute:key-2-fill` */
    val KeyFill: ImageVector = icon("key-2-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(10.438f, 4.367f)
            arcToRelative(6.5f, 6.5f, 0f, true, true, 1.975f, 10.546f)
            horizontalLineToRelative(-0.622f)
            verticalLineToRelative(1.828f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, 1f)
            horizontalLineTo(8.963f)
            verticalLineToRelative(1.829f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, 1f)
            horizontalLineTo(3.72f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
            verticalLineToRelative(-2.83f)
            arcToRelative(1f, 1f, 0f, false, true, 0.293f, -0.707f)
            lineToRelative(5.673f, -5.672f)
            arcToRelative(6.5f, 6.5f, 0f, false, true, 1.752f, -5.995f)
            moveTo(14.24f, 8.26f)
            arcToRelative(1.5f, 1.5f, 0f, true, true, 3f, 0f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -3f, 0f)
        }
    }

    /** `mingcute:time-line` */
    val Clock: ImageVector = icon("time-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 7f)
            verticalLineToRelative(5f)
            lineToRelative(3f, 3f)
            moveToRelative(6f, -3f)
            arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
            arcToRelative(9f, 9f, 0f, false, true, 18f, 0f)
        }
    }

    /** `mingcute:time-fill` */
    val ClockFill: ImageVector = icon("time-fill") {
        path(fill = Ink) {
            moveTo(12f, 2f)
            curveToRelative(5.523f, 0f, 10f, 4.477f, 10f, 10f)
            reflectiveCurveToRelative(-4.477f, 10f, -10f, 10f)
            reflectiveCurveTo(2f, 17.523f, 2f, 12f)
            reflectiveCurveTo(6.477f, 2f, 12f, 2f)
            moveToRelative(0f, 4f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(5f)
            arcToRelative(1f, 1f, 0f, false, false, 0.293f, 0.707f)
            lineToRelative(3f, 3f)
            arcToRelative(1f, 1f, 0f, true, false, 1.414f, -1.414f)
            lineTo(13f, 11.586f)
            verticalLineTo(7f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
        }
    }

    /** `mingcute:charging-pile-line` */
    val Pile: ImageVector = icon("charging-pile-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(3f, 20f)
            horizontalLineToRelative(12f)
            moveTo(4f, 20f)
            verticalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            horizontalLineToRelative(8f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineToRelative(15f)
            moveToRelative(0f, -7f)
            horizontalLineToRelative(2f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineToRelative(2.5f)
            arcToRelative(1.5f, 1.5f, 0f, false, false, 3f, 0f)
            verticalLineToRelative(-6.086f)
            arcToRelative(1f, 1f, 0f, false, false, -0.293f, -0.707f)
            lineTo(17f, 7f)
            moveToRelative(0.75f, 0.75f)
            lineTo(17f, 8.5f)
            moveTo(9f, 8f)
            lineToRelative(-2f, 4f)
            horizontalLineToRelative(4f)
            lineToRelative(-2f, 4f)
        }
    }

    /** `mingcute:charging-pile-fill` */
    val PileFill: ImageVector = icon("charging-pile-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(3f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(8f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(7f)
            horizontalLineToRelative(1f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(2.5f)
            arcToRelative(0.5f, 0.5f, 0f, false, false, 1f, 0f)
            verticalLineToRelative(-6.086f)
            lineToRelative(-1.25f, -1.25f)
            lineToRelative(-0.043f, 0.043f)
            arcToRelative(1f, 1f, 0f, true, true, -1.414f, -1.414f)
            lineToRelative(0.043f, -0.043f)
            lineToRelative(-0.043f, -0.043f)
            arcToRelative(1f, 1f, 0f, false, true, 1.414f, -1.414f)
            lineToRelative(0.75f, 0.75f)
            lineTo(20.414f, 9f)
            arcTo(2f, 2f, 0f, false, true, 21f, 10.414f)
            verticalLineTo(16.5f)
            arcToRelative(2.5f, 2.5f, 0f, false, true, -5f, 0f)
            verticalLineTo(14f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(5f)
            arcToRelative(1f, 1f, 0f, true, true, 0f, 2f)
            horizontalLineTo(3f)
            arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
            close()
            moveToRelative(6.447f, 2.106f)
            arcToRelative(1f, 1f, 0f, false, true, 0.447f, 1.341f)
            lineTo(8.618f, 11f)
            horizontalLineTo(11f)
            arcToRelative(1f, 1f, 0f, false, true, 0.894f, 1.447f)
            lineToRelative(-2f, 4f)
            arcToRelative(1f, 1f, 0f, true, true, -1.788f, -0.894f)
            lineTo(9.382f, 13f)
            horizontalLineTo(7f)
            arcToRelative(1f, 1f, 0f, false, true, -0.894f, -1.447f)
            lineToRelative(2f, -4f)
            arcToRelative(1f, 1f, 0f, false, true, 1.341f, -0.447f)
        }
    }

    /** `mingcute:route-line` */
    val Route: ImageVector = icon("route-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(11f, 5f)
            horizontalLineToRelative(4.5f)
            arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, 7f)
            horizontalLineToRelative(-7f)
            arcToRelative(3.5f, 3.5f, 0f, true, false, 0f, 7f)
            horizontalLineTo(13f)
            moveTo(8f, 5f)
            arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
            arcToRelative(2f, 2f, 0f, false, true, 4f, 0f)
            close()
            moveToRelative(12f, 14f)
            arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
            arcToRelative(2f, 2f, 0f, false, true, 4f, 0f)
            close()
        }
    }

    /** `mingcute:chart-bar-line` */
    val Chart: ImageVector = icon("chart-bar-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(9f, 20f)
            verticalLineToRelative(-8f)
            horizontalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(6f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            close()
            moveToRelative(0f, 0f)
            horizontalLineToRelative(6f)
            moveToRelative(-6f, 0f)
            verticalLineTo(5f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            horizontalLineToRelative(4f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineToRelative(15f)
            moveToRelative(0f, 0f)
            horizontalLineToRelative(5f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            verticalLineToRelative(-9f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineToRelative(-5f)
            close()
        }
    }

    /** `mingcute:chart-bar-fill` */
    val ChartFill: ImageVector = icon("chart-bar-fill") {
        path(fill = Ink) {
            moveTo(7f, 21f)
            horizontalLineTo(4f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineToRelative(-6f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(3f)
            close()
            moveToRelative(6f, -18f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(16f)
            horizontalLineTo(9f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            close()
            moveToRelative(7f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(9f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineToRelative(-3f)
            verticalLineTo(8f)
            close()
        }
    }

    /** `mingcute:close-line` */
    val Close: ImageVector = icon("close-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveToRelative(5.636f, 5.637f)
            lineToRelative(12.728f, 12.728f)
            moveToRelative(-12.728f, 0f)
            lineTo(18.364f, 5.637f)
        }
    }

    /** `mingcute:exit-line` */
    val Logout: ImageVector = icon("exit-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 4f)
            horizontalLineTo(7f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            verticalLineToRelative(12f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            horizontalLineToRelative(5f)
            moveToRelative(0f, -8f)
            horizontalLineToRelative(7.5f)
            moveTo(17f, 9.172f)
            lineTo(19.828f, 12f)
            lineTo(17f, 14.828f)
        }
    }

    /** `mingcute:check-line` */
    val Check: ImageVector = icon("check-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveToRelative(3.514f, 11.83f)
            lineToRelative(5.657f, 5.656f)
            lineTo(20.485f, 6.172f)
        }
    }

    /** `mingcute:refresh-2-line` */
    val Sync: ImageVector = icon("refresh-2-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(3.811f, 8.264f)
            arcTo(9f, 9f, 0f, false, true, 14.33f, 3.307f)
            arcToRelative(9f, 9f, 0f, false, true, 6.672f, 8.622f)
            curveToRelative(0f, 0.08f, -0.088f, 0.126f, -0.154f, 0.082f)
            lineToRelative(-2.678f, -1.804f)
            curveToRelative(-0.091f, -0.062f, -0.03f, -0.205f, 0.078f, -0.181f)
            lineTo(20f, 10.41f)
            moveToRelative(0.189f, 5.327f)
            curveToRelative(-1.789f, 3.932f, -6.208f, 6.112f, -10.519f, 4.956f)
            arcToRelative(9f, 9f, 0f, false, true, -6.672f, -8.622f)
            curveToRelative(0f, -0.08f, 0.088f, -0.126f, 0.154f, -0.082f)
            lineToRelative(2.678f, 1.805f)
            curveToRelative(0.091f, 0.061f, 0.03f, 0.204f, -0.078f, 0.18f)
            lineTo(4f, 13.59f)
        }
    }

    /** `mingcute:power-line` */
    val Power: ImageVector = icon("power-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(16.977f, 4.5f)
            arcToRelative(9f, 9f, 0f, true, true, -9.953f, 0f)
            moveTo(12f, 3f)
            verticalLineToRelative(10f)
        }
    }

    /** `mingcute:front-windshield-defroster-line` */
    val Defrost: ImageVector = icon("front-windshield-defroster-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(6f, 15f)
            lineTo(3.255f, 7.679f)
            curveToRelative(-0.152f, -0.405f, -0.02f, -0.856f, 0.361f, -1.059f)
            curveTo(4.706f, 6.04f, 7.313f, 5f, 12f, 5f)
            reflectiveCurveToRelative(7.294f, 1.04f, 8.384f, 1.62f)
            curveToRelative(0.382f, 0.203f, 0.513f, 0.654f, 0.361f, 1.059f)
            lineTo(18f, 15f)
            moveToRelative(-8f, -4f)
            lineToRelative(-0.233f, 0.291f)
            arcTo(3.16f, 3.16f, 0f, false, false, 10f, 15.5f)
            arcToRelative(3.16f, 3.16f, 0f, false, true, 0.233f, 4.209f)
            lineTo(10f, 20f)
            moveToRelative(4f, -9f)
            lineToRelative(-0.233f, 0.291f)
            arcTo(3.16f, 3.16f, 0f, false, false, 14f, 15.5f)
            arcToRelative(3.16f, 3.16f, 0f, false, true, 0.233f, 4.209f)
            lineTo(14f, 20f)
        }
    }

    /** `mingcute:front-windshield-defroster-fill` */
    val DefrostFill: ImageVector = icon("front-windshield-defroster-fill") {
        path(fill = Ink) {
            moveTo(12f, 4f)
            curveToRelative(4.84f, 0f, 7.61f, 1.076f, 8.853f, 1.737f)
            curveToRelative(0.895f, 0.477f, 1.127f, 1.496f, 0.828f, 2.293f)
            lineToRelative(-2.576f, 6.87f)
            arcToRelative(1.517f, 1.517f, 0f, false, true, -1.842f, 0.92f)
            curveToRelative(-0.452f, -0.13f, -1.206f, -0.33f, -2.11f, -0.499f)
            arcToRelative(4.16f, 4.16f, 0f, false, true, -0.14f, 5.012f)
            lineToRelative(-0.233f, 0.291f)
            arcToRelative(1f, 1f, 0f, false, true, -1.561f, -1.249f)
            lineToRelative(0.233f, -0.291f)
            arcToRelative(2.16f, 2.16f, 0f, false, false, -0.16f, -2.877f)
            arcToRelative(4.1f, 4.1f, 0f, false, true, -0.832f, -1.197f)
            arcToRelative(13f, 13f, 0f, false, false, -1.525f, 0.031f)
            lineToRelative(-0.02f, -0.021f)
            arcToRelative(4.16f, 4.16f, 0f, false, true, 0.098f, 5.313f)
            lineToRelative(-0.233f, 0.291f)
            arcToRelative(1f, 1f, 0f, false, true, -1.561f, -1.249f)
            lineToRelative(0.233f, -0.291f)
            arcToRelative(2.16f, 2.16f, 0f, false, false, -0.16f, -2.877f)
            arcToRelative(4.2f, 4.2f, 0f, false, true, -0.65f, -0.844f)
            curveToRelative(-0.813f, 0.16f, -1.488f, 0.337f, -1.905f, 0.457f)
            arcToRelative(1.52f, 1.52f, 0f, false, true, -1.843f, -0.92f)
            lineTo(2.318f, 8.03f)
            curveToRelative(-0.299f, -0.797f, -0.067f, -1.816f, 0.828f, -2.293f)
            curveTo(4.39f, 5.076f, 7.16f, 4f, 12f, 4f)
            moveToRelative(0.457f, 11.008f)
            horizontalLineToRelative(0.002f)
            lineToRelative(-0.023f, -0.048f)
            close()
            moveToRelative(-4.1f, -0.242f)
            lineToRelative(0.022f, 0.058f)
            close()
            moveToRelative(-0.099f, -0.285f)
            lineToRelative(0.016f, 0.053f)
            close()
            moveToRelative(2.367f, -4.262f)
            arcToRelative(1f, 1f, 0f, false, false, -1.406f, 0.156f)
            lineToRelative(-0.233f, 0.291f)
            arcToRelative(4.16f, 4.16f, 0f, false, false, -0.745f, 3.755f)
            curveToRelative(0.6f, -0.124f, 1.282f, -0.24f, 2.002f, -0.32f)
            arcToRelative(2.16f, 2.16f, 0f, false, true, 0.305f, -2.185f)
            lineToRelative(0.232f, -0.292f)
            arcToRelative(1f, 1f, 0f, false, false, -0.155f, -1.405f)
            moveToRelative(1.536f, 3.88f)
            lineToRelative(0.031f, 0.145f)
            close()
            moveToRelative(2.464f, -3.88f)
            arcToRelative(1f, 1f, 0f, false, false, -1.406f, 0.156f)
            lineToRelative(-0.233f, 0.291f)
            arcToRelative(4.15f, 4.15f, 0f, false, false, -0.844f, 3.336f)
            curveToRelative(0.727f, 0.007f, 1.45f, 0.07f, 2.128f, 0.162f)
            arcToRelative(2.16f, 2.16f, 0f, false, true, 0.278f, -2.248f)
            lineToRelative(0.232f, -0.292f)
            arcToRelative(1f, 1f, 0f, false, false, -0.155f, -1.405f)
        }
    }

    /** `mingcute:rear-windshield-defroster-line` */
    val RearDefrost: ImageVector = icon("rear-windshield-defroster-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveToRelative(10f, 11f)
            lineToRelative(-0.233f, 0.291f)
            arcTo(3.16f, 3.16f, 0f, false, false, 10f, 15.5f)
            arcToRelative(3.16f, 3.16f, 0f, false, true, 0.233f, 4.209f)
            lineTo(10f, 20f)
            moveToRelative(4f, -9f)
            lineToRelative(-0.233f, 0.291f)
            arcTo(3.16f, 3.16f, 0f, false, false, 14f, 15.5f)
            arcToRelative(3.16f, 3.16f, 0f, false, true, 0.233f, 4.209f)
            lineTo(14f, 20f)
            moveToRelative(-8f, -4f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(7f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(14f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(7f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineToRelative(-1f)
        }
    }

    /** `mingcute:rear-windshield-defroster-fill` */
    val RearDefrostFill: ImageVector = icon("rear-windshield-defroster-fill") {
        path(fill = Ink) {
            moveTo(9.795f, 17f)
            horizontalLineTo(5f)
            arcToRelative(3f, 3f, 0f, false, true, -3f, -3f)
            verticalLineTo(7f)
            arcToRelative(3f, 3f, 0f, false, true, 3f, -3f)
            horizontalLineToRelative(14f)
            arcToRelative(3f, 3f, 0f, false, true, 3f, 3f)
            verticalLineToRelative(7f)
            arcToRelative(3f, 3f, 0f, false, true, -3f, 3f)
            horizontalLineToRelative(-3.14f)
            lineToRelative(-0.016f, -0.07f)
            arcToRelative(4.15f, 4.15f, 0f, false, true, -0.83f, 3.403f)
            lineToRelative(-0.232f, 0.292f)
            arcToRelative(1.002f, 1.002f, 0f, false, true, -1.562f, -1.25f)
            lineToRelative(0.233f, -0.291f)
            arcTo(2.16f, 2.16f, 0f, false, false, 13.795f, 17f)
            horizontalLineToRelative(-1.936f)
            lineToRelative(-0.015f, -0.07f)
            arcToRelative(4.15f, 4.15f, 0f, false, true, -0.83f, 3.403f)
            lineToRelative(-0.232f, 0.292f)
            arcToRelative(1.002f, 1.002f, 0f, false, true, -1.562f, -1.25f)
            lineToRelative(0.233f, -0.291f)
            arcTo(2.16f, 2.16f, 0f, false, false, 9.795f, 17f)
            moveToRelative(-0.345f, -0.616f)
            quadToRelative(-0.073f, -0.092f, -0.156f, -0.177f)
            arcTo(4f, 4f, 0f, false, true, 9.102f, 16f)
            horizontalLineToRelative(2.442f)
            arcToRelative(4.1f, 4.1f, 0f, false, false, -0.837f, -1.207f)
            arcToRelative(2.16f, 2.16f, 0f, false, true, -0.16f, -2.877f)
            lineToRelative(0.234f, -0.291f)
            arcToRelative(1.001f, 1.001f, 0f, false, false, -1.562f, -1.25f)
            lineToRelative(-0.233f, 0.292f)
            arcToRelative(4.16f, 4.16f, 0f, false, false, 0.307f, 5.54f)
            quadToRelative(0.084f, 0.085f, 0.157f, 0.177f)
            moveToRelative(4f, 0f)
            arcToRelative(2f, 2f, 0f, false, false, -0.156f, -0.177f)
            arcToRelative(4f, 4f, 0f, false, true, -0.192f, -0.207f)
            horizontalLineToRelative(2.442f)
            arcToRelative(4.1f, 4.1f, 0f, false, false, -0.837f, -1.207f)
            arcToRelative(2.16f, 2.16f, 0f, false, true, -0.16f, -2.877f)
            lineToRelative(0.234f, -0.291f)
            arcToRelative(1.001f, 1.001f, 0f, false, false, -1.562f, -1.25f)
            lineToRelative(-0.233f, 0.292f)
            arcToRelative(4.16f, 4.16f, 0f, false, false, 0.307f, 5.54f)
            quadToRelative(0.084f, 0.085f, 0.157f, 0.177f)
            moveToRelative(0.131f, 0.181f)
        }
    }

    /** `mingcute:wind-line` */
    val Air: ImageVector = icon("wind-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(3f, 12f)
            horizontalLineToRelative(15.5f)
            arcToRelative(2.5f, 2.5f, 0f, true, false, -2.45f, -3f)
            moveTo(5f, 8f)
            horizontalLineToRelative(5.5f)
            arcToRelative(2.5f, 2.5f, 0f, true, false, -2.45f, -3f)
            moveTo(8f, 16f)
            horizontalLineToRelative(6.5f)
            arcToRelative(2.5f, 2.5f, 0f, true, true, -2.45f, 3f)
        }
    }

    /** `mingcute:download-line` */
    val Export: ImageVector = icon("download-line") {
        path(fill = Ink) {
            moveTo(13f, 3f)
            arcToRelative(1f, 1f, 0f, true, false, -2f, 0f)
            close()
            moveToRelative(-2f, 13f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            close()
            moveToRelative(-1.828f, -4f)
            arcToRelative(1f, 1f, 0f, true, false, -1.415f, 1.414f)
            lineToRelative(0.707f, -0.707f)
            close()
            moveTo(12f, 16.243f)
            lineToRelative(-0.707f, 0.707f)
            arcToRelative(1f, 1f, 0f, false, false, 1.414f, 0f)
            close()
            moveToRelative(4.243f, -2.829f)
            arcTo(1f, 1f, 0f, true, false, 14.828f, 12f)
            lineToRelative(0.708f, 0.707f)
            close()
            moveTo(20f, 7f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(13f)
            horizontalLineToRelative(2f)
            verticalLineTo(7f)
            close()
            moveToRelative(-1f, 14f)
            verticalLineToRelative(-1f)
            horizontalLineTo(5f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(14f)
            close()
            moveTo(4f, 20f)
            horizontalLineToRelative(1f)
            verticalLineTo(7f)
            horizontalLineTo(3f)
            verticalLineToRelative(13f)
            close()
            moveTo(5f, 6f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(3f)
            verticalLineTo(5f)
            horizontalLineTo(5f)
            close()
            moveToRelative(11f, 0f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(3f)
            verticalLineTo(5f)
            horizontalLineToRelative(-3f)
            close()
            moveToRelative(-4f, -3f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(13f)
            horizontalLineToRelative(2f)
            verticalLineTo(3f)
            close()
            moveToRelative(-3.536f, 9.707f)
            lineToRelative(-0.707f, 0.707f)
            lineToRelative(3.536f, 3.536f)
            lineToRelative(0.707f, -0.707f)
            lineToRelative(0.707f, -0.707f)
            lineTo(9.172f, 12f)
            close()
            moveTo(12f, 16.243f)
            lineToRelative(0.707f, 0.707f)
            lineToRelative(3.536f, -3.536f)
            lineToRelative(-0.707f, -0.707f)
            lineToRelative(-0.708f, -0.707f)
            lineToRelative(-3.535f, 3.536f)
            close()
            moveTo(4f, 7f)
            horizontalLineToRelative(1f)
            verticalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            close()
            moveToRelative(1f, 14f)
            verticalLineToRelative(-1f)
            horizontalLineTo(3f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            close()
            moveToRelative(15f, -1f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(2f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            close()
            moveToRelative(0f, -13f)
            horizontalLineToRelative(1f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, -2f)
            verticalLineToRelative(2f)
            close()
        }
    }

    /** `mingcute:download-fill` */
    val ExportFill: ImageVector = icon("download-fill") {
        path(fill = Ink) {
            moveTo(11f, 13.828f)
            lineTo(9.172f, 12f)
            arcToRelative(1.001f, 1.001f, 0f, false, false, -1.415f, 1.414f)
            lineToRelative(3.536f, 3.536f)
            arcToRelative(1f, 1f, 0f, false, false, 1.414f, 0f)
            lineToRelative(3.535f, -3.536f)
            arcTo(1f, 1f, 0f, true, false, 14.828f, 12f)
            lineTo(13f, 13.828f)
            verticalLineTo(5f)
            horizontalLineToRelative(6f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(13f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(5f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineTo(7f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(6f)
            close()
            moveTo(12f, 2f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-2f)
            verticalLineTo(3f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
        }
    }

    /** `mingcute:information-line` */
    val Info: ImageVector = icon("information-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 8f)
            horizontalLineToRelative(0.002f)
            moveTo(11f, 11f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(6f)
            horizontalLineToRelative(0.5f)
            moveToRelative(8.5f, -5f)
            arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
            arcToRelative(9f, 9f, 0f, false, true, 18f, 0f)
        }
    }

    /** `mingcute:information-fill` */
    val InfoFill: ImageVector = icon("information-fill") {
        path(fill = Ink) {
            moveTo(12f, 2f)
            curveToRelative(5.523f, 0f, 10f, 4.477f, 10f, 10f)
            reflectiveCurveToRelative(-4.477f, 10f, -10f, 10f)
            reflectiveCurveTo(2f, 17.523f, 2f, 12f)
            reflectiveCurveTo(6.477f, 2f, 12f, 2f)
            moveToRelative(-1f, 8f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            verticalLineToRelative(5f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            horizontalLineToRelative(0.5f)
            arcToRelative(1f, 1f, 0f, false, false, 0.5f, -1.865f)
            verticalLineTo(11f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            close()
            moveToRelative(1f, -3f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            horizontalLineToRelative(0.002f)
            arcToRelative(1f, 1f, 0f, false, false, 0f, -2f)
            close()
        }
    }

    /** `mingcute:dashboard-3-line` */
    val Odo: ImageVector = icon("dashboard-3-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(21f, 12f)
            arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
            moveToRelative(18f, 0f)
            horizontalLineToRelative(-2f)
            moveToRelative(2f, 0f)
            arcToRelative(8.97f, 8.97f, 0f, false, false, -2.636f, -6.364f)
            moveTo(3f, 12f)
            arcToRelative(9f, 9f, 0f, false, true, 9f, -9f)
            moveToRelative(-9f, 9f)
            horizontalLineToRelative(2f)
            moveToRelative(7f, -9f)
            verticalLineToRelative(2f)
            moveToRelative(0f, -2f)
            arcToRelative(8.97f, 8.97f, 0f, false, true, 6.364f, 2.636f)
            moveToRelative(-12.728f, 0f)
            lineTo(7.05f, 7.05f)
            moveToRelative(11.314f, -1.414f)
            lineToRelative(-4.95f, 4.95f)
            moveToRelative(0f, 0f)
            arcToRelative(2f, 2f, 0f, true, false, -2.828f, 2.828f)
            arcToRelative(2f, 2f, 0f, false, false, 2.828f, -2.828f)
            close()
        }
    }

    /** `mingcute:dashboard-3-fill` */
    val OdoFill: ImageVector = icon("dashboard-3-fill") {
        path(fill = Ink) {
            moveTo(12f, 2f)
            curveToRelative(2.402f, 0f, 4.606f, 0.847f, 6.33f, 2.259f)
            lineToRelative(-0.037f, 0.034f)
            lineToRelative(-5.002f, 5.002f)
            arcTo(3f, 3f, 0f, false, false, 12f, 9f)
            arcToRelative(3f, 3f, 0f, true, false, 3f, 3f)
            curveToRelative(0f, -0.463f, -0.108f, -0.9f, -0.296f, -1.292f)
            lineToRelative(0.003f, -0.001f)
            lineToRelative(5f, -5f)
            lineToRelative(0.033f, -0.038f)
            arcTo(9.96f, 9.96f, 0f, false, true, 22f, 12f)
            curveToRelative(0f, 5.523f, -4.477f, 10f, -10f, 10f)
            reflectiveCurveTo(2f, 17.523f, 2f, 12f)
            reflectiveCurveTo(6.477f, 2f, 12f, 2f)
            moveToRelative(-7.936f, 9f)
            quadToRelative(-0.062f, 0.492f, -0.064f, 1f)
            quadToRelative(0.002f, 0.508f, 0.064f, 1f)
            horizontalLineTo(5f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, -2f)
            close()
            moveTo(12f, 11f)
            arcToRelative(1f, 1f, 0f, true, true, 0f, 2f)
            arcToRelative(1f, 1f, 0f, false, true, 0f, -2f)
            moveToRelative(7f, 0f)
            arcToRelative(1f, 1f, 0f, true, false, 0f, 2f)
            horizontalLineToRelative(0.936f)
            curveToRelative(0.04f, -0.328f, 0.064f, -0.661f, 0.064f, -1f)
            reflectiveCurveToRelative(-0.024f, -0.672f, -0.064f, -1f)
            close()
            moveTo(7.096f, 5.68f)
            arcToRelative(8f, 8f, 0f, false, false, -1.414f, 1.416f)
            lineToRelative(0.66f, 0.66f)
            arcToRelative(1.001f, 1.001f, 0f, false, false, 1.416f, -1.413f)
            close()
            moveTo(12f, 4f)
            quadToRelative(-0.508f, 0.002f, -1f, 0.063f)
            verticalLineTo(5f)
            arcToRelative(1f, 1f, 0f, true, false, 2f, 0f)
            verticalLineToRelative(-0.937f)
            arcTo(8f, 8f, 0f, false, false, 12f, 4f)
        }
    }

    /** `mingcute:coin-line` */
    val Coin: ImageVector = icon("coin-line") {
        path(stroke = Ink, strokeLineWidth = 2f) {
            moveTo(21f, 10f)
            curveToRelative(0f, 2.21f, -4.03f, 4f, -9f, 4f)
            reflectiveCurveToRelative(-9f, -1.79f, -9f, -4f)
            moveToRelative(18f, 0f)
            curveToRelative(0f, -2.21f, -4.03f, -4f, -9f, -4f)
            reflectiveCurveToRelative(-9f, 1.79f, -9f, 4f)
            moveToRelative(18f, 0f)
            verticalLineToRelative(4f)
            curveToRelative(0f, 2.21f, -4.03f, 4f, -9f, 4f)
            reflectiveCurveToRelative(-9f, -1.79f, -9f, -4f)
            verticalLineToRelative(-4f)
        }
    }

    /** `mingcute:coin-fill` */
    val CoinFill: ImageVector = icon("coin-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(12f, 5f)
            curveToRelative(-2.592f, 0f, -4.986f, 0.465f, -6.77f, 1.258f)
            curveToRelative(-0.89f, 0.396f, -1.674f, 0.893f, -2.247f, 1.496f)
            curveTo(2.404f, 8.36f, 2f, 9.122f, 2f, 10f)
            verticalLineToRelative(4f)
            curveToRelative(0f, 0.878f, 0.404f, 1.639f, 0.983f, 2.246f)
            curveToRelative(0.573f, 0.603f, 1.356f, 1.1f, 2.247f, 1.496f)
            curveTo(7.014f, 18.535f, 9.408f, 19f, 12f, 19f)
            reflectiveCurveToRelative(4.986f, -0.465f, 6.77f, -1.258f)
            curveToRelative(0.89f, -0.396f, 1.674f, -0.893f, 2.247f, -1.496f)
            curveToRelative(0.579f, -0.607f, 0.983f, -1.368f, 0.983f, -2.246f)
            verticalLineToRelative(-4f)
            curveToRelative(0f, -0.878f, -0.404f, -1.639f, -0.983f, -2.246f)
            curveToRelative(-0.573f, -0.603f, -1.356f, -1.1f, -2.247f, -1.496f)
            curveTo(16.986f, 5.465f, 14.592f, 5f, 12f, 5f)
            moveToRelative(8f, 8.08f)
            curveToRelative(-0.375f, 0.246f, -0.79f, 0.466f, -1.23f, 0.662f)
            curveTo(16.986f, 14.535f, 14.592f, 15f, 12f, 15f)
            reflectiveCurveToRelative(-4.986f, -0.465f, -6.77f, -1.258f)
            arcTo(9f, 9f, 0f, false, true, 4f, 13.08f)
            verticalLineTo(14f)
            curveToRelative(0f, 0.227f, 0.1f, 0.518f, 0.432f, 0.868f)
            curveToRelative(0.337f, 0.354f, 0.872f, 0.719f, 1.61f, 1.047f)
            curveTo(7.516f, 16.57f, 9.622f, 17f, 12f, 17f)
            reflectiveCurveToRelative(4.484f, -0.43f, 5.958f, -1.085f)
            curveToRelative(0.738f, -0.328f, 1.273f, -0.693f, 1.61f, -1.047f)
            curveToRelative(0.333f, -0.35f, 0.432f, -0.641f, 0.432f, -0.868f)
            close()
        }
    }

    /** `mingcute:cellphone-line` */
    val Phone: ImageVector = icon("cellphone-line") {
        path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 17f)
            horizontalLineToRelative(0.01f)
            moveTo(7f, 21f)
            horizontalLineToRelative(10f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
            verticalLineTo(4f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, -1f)
            horizontalLineTo(7f)
            arcToRelative(1f, 1f, 0f, false, false, -1f, 1f)
            verticalLineToRelative(16f)
            arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
            close()
        }
    }

    /** `mingcute:cellphone-fill` */
    val PhoneFill: ImageVector = icon("cellphone-fill") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(5f, 4f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(10f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(16f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineTo(7f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            close()
            moveToRelative(6f, 13f)
            arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
            horizontalLineToRelative(0.01f)
            arcToRelative(1f, 1f, 0f, true, true, 0f, 2f)
            horizontalLineTo(12f)
            arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
        }
    }

    /** `mingcute:eye-2-line` */
    val Eye: ImageVector = icon("eye-2-line") {
        path(stroke = Ink, strokeLineWidth = 2f) {
            moveTo(21f, 12f)
            curveToRelative(0f, 1.5f, -4.03f, 6f, -9f, 6f)
            reflectiveCurveToRelative(-9f, -4.5f, -9f, -6f)
            reflectiveCurveToRelative(4.03f, -6f, 9f, -6f)
            reflectiveCurveToRelative(9f, 4.5f, 9f, 6f)
            close()
        }
        path(stroke = Ink, strokeLineWidth = 2f) {
            moveTo(14f, 12f)
            arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
            arcToRelative(2f, 2f, 0f, false, true, 4f, 0f)
            close()
        }
    }

    private val fills = IdentityHashMap<ImageVector, ImageVector>().apply {
        put(Car, CarFill)
        put(Scene, SceneFill)
        put(Energy, EnergyFill)
        put(Me, MeFill)
        put(Lock, LockFill)
        put(Unlock, UnlockFill)
        put(Ac, AcFill)
        put(Win, WinFill)
        put(Find, FindFill)
        put(Horn, HornFill)
        put(Flash, FlashFill)
        put(Roof, RoofFill)
        put(Shield, ShieldFill)
        put(Pin, PinFill)
        put(Heart, HeartFill)
        put(Bell, BellFill)
        put(Batt, BattFill)
        put(Nav, NavFill)
        put(Gear, GearFill)
        put(Ota, OtaFill)
        put(Book, BookFill)
        put(Calendar, CalendarFill)
        put(Grid, GridFill)
        put(Key, KeyFill)
        put(Clock, ClockFill)
        put(Pile, PileFill)
        put(Chart, ChartFill)
        put(Defrost, DefrostFill)
        put(RearDefrost, RearDefrostFill)
        put(Export, ExportFill)
        put(Info, InfoFill)
        put(Odo, OdoFill)
        put(Coin, CoinFill)
        put(Phone, PhoneFill)
    }
}
