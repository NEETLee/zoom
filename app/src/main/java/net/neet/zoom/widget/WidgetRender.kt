package net.neet.zoom.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import net.neet.zoom.MainActivity
import net.neet.zoom.R
import net.neet.zoom.core.designsystem.theme.ZoomColors
import net.neet.zoom.core.designsystem.theme.zoomColors
import net.neet.zoom.core.model.Appearance
import net.neet.zoom.core.model.ControlCmd
import net.neet.zoom.core.model.ThemeMode
import net.neet.zoom.data.AppearanceStore
import net.neet.zoom.ui.res.carDrawable

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetDeps {
    fun appearance(): AppearanceStore
}

/** 小组件跟 App 用同一份外观设置：深浅色 + 车漆主题色。 */
internal fun widgetAppearance(context: Context): Appearance =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetDeps::class.java)
        .appearance().state.value

/**
 * 按缓存重绘桌面上所有 zoom 小组件。直接 `updateAppWidget`，不绕系统广播。
 *
 * 外观（深浅色、车漆）变了也要调它：[AppearanceStore] 里已经接好。
 * [appearance] 不传就现读一次。
 */
fun refreshWidgets(context: Context, appearance: Appearance? = null) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    val look = appearance ?: widgetAppearance(context)
    val data = WidgetSnapshot.read(context)
    WIDGETS.forEach { (cls, wide) ->
        val ids = manager.getAppWidgetIds(ComponentName(context, cls))
        if (ids.isEmpty()) return@forEach
        val views = renderWidget(context, wide, data, look)
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}

internal val WIDGETS = listOf(ZoomWidgetSmall::class.java to false, ZoomWidgetWide::class.java to true)

/**
 * 拼一份小组件的 RemoteViews。[interactive] 为 false 时不挂点击（App 里的预览缩略图用）。
 *
 * 颜色：App 选了深 / 浅色就写死那一套；选「跟随系统」时，Android 12+ 用 `setColorInt` 带上
 * 日 / 夜两个值、背景用 values-night 的资源，由桌面按系统夜间模式自己挑；更老的系统只能按当前模式画。
 */
internal fun renderWidget(
    context: Context,
    wide: Boolean,
    data: WidgetSnapshot.Data = WidgetSnapshot.read(context),
    appearance: Appearance = widgetAppearance(context),
    interactive: Boolean = true,
): RemoteViews {
    val views = RemoteViews(context.packageName, if (wide) R.layout.widget_wide else R.layout.widget_small)
    val ink = WidgetInk(context, views, appearance)

    ink.background(R.id.widget_root, R.drawable.widget_bg_dark, R.drawable.widget_bg_light)
    ink.text(R.id.widget_title) { it.text3 }
    ink.text(R.id.widget_soc) { it.text }
    // 主题色只点在 % 和锁车图标上，别把整张卡染了。
    ink.text(R.id.widget_unit) { it.ink }
    ink.text(R.id.widget_range) { it.text2 }
    ink.tint(R.id.widget_refresh) { it.text2 }
    ink.background(R.id.widget_refresh, R.drawable.widget_chip_dark, R.drawable.widget_chip_light)

    val signedOut = !data.signedIn && !data.known
    if (signedOut) {
        views.setTextViewText(R.id.widget_soc, "未登录")
        views.setTextViewTextSize(R.id.widget_soc, TypedValue.COMPLEX_UNIT_SP, 24f)
        views.setViewVisibility(R.id.widget_unit, View.GONE)
        views.setTextViewText(R.id.widget_range, "点击进入 zoom 登录")
        views.setViewVisibility(R.id.widget_dot, View.GONE)
        views.setViewVisibility(R.id.widget_state, if (wide) View.GONE else View.INVISIBLE)
        views.setViewVisibility(R.id.widget_upd, if (wide) View.GONE else View.INVISIBLE)
    } else {
        views.setTextViewText(R.id.widget_soc, if (data.known) data.soc.toString() else "--")
        views.setTextViewText(
            R.id.widget_range,
            if (data.rangeKm.isBlank()) "续航 — km" else "续航 ${data.rangeKm} km",
        )
        views.setTextViewText(
            R.id.widget_state,
            buildString {
                append(if (data.locked) "已锁车" else "未锁车")
                if (data.charging) append(" · 充电中")
                if (data.airOn) append(" · 空调开")
            },
        )
        // 已锁是常态，状态点给绿色、字不抢眼；没锁整行转成提醒色。
        ink.tint(R.id.widget_dot) { if (data.locked) it.positive else it.attn }
        ink.text(R.id.widget_state) { if (data.locked) it.text2 else it.attn }
        views.setTextViewText(
            R.id.widget_upd,
            when {
                data.updatedAt <= 0 -> "未同步"
                // 2×2 只在右上角放时间，4×2 有整行。
                !wide -> if (data.stale) "旧数据 ${data.timeText}" else data.timeText
                data.stale -> "旧数据 · ${data.timeText}"
                else -> "同步于 ${data.timeText}"
            },
        )
        ink.text(R.id.widget_upd) { if (data.stale) it.attn else it.text3 }
    }

    if (wide) {
        views.setImageViewResource(R.id.widget_car, appearance.paint.carDrawable())
        listOf(R.id.widget_lock, R.id.widget_unlock, R.id.widget_find).forEach {
            ink.background(it, R.drawable.widget_btn_dark, R.drawable.widget_btn_light)
        }
        ink.tint(R.id.widget_lock_icon) { it.ink }
        ink.tint(R.id.widget_unlock_icon) { it.text }
        ink.tint(R.id.widget_find_icon) { it.text }
        listOf(R.id.widget_lock_text, R.id.widget_unlock_text, R.id.widget_find_text).forEach {
            ink.text(it) { c -> c.text }
        }
    }

    if (interactive) {
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        views.setOnClickPendingIntent(R.id.widget_refresh, widgetBroadcast(context, wide, ZoomWidgetActionReceiver.ACTION_REFRESH, null))
        if (wide) {
            views.setOnClickPendingIntent(R.id.widget_lock, widgetBroadcast(context, true, ZoomWidgetActionReceiver.ACTION_CMD, ControlCmd.LockDoor))
            views.setOnClickPendingIntent(R.id.widget_unlock, widgetBroadcast(context, true, ZoomWidgetActionReceiver.ACTION_CMD, ControlCmd.UnLockDoor))
            views.setOnClickPendingIntent(R.id.widget_find, widgetBroadcast(context, true, ZoomWidgetActionReceiver.ACTION_CMD, ControlCmd.RemoteSearchCar))
        }
    }
    return views
}

/** 按下后立刻压暗图标并给出状态文案，等回执或重画后恢复。RemoteViews 做不了转圈。 */
internal fun markWidgetBusy(context: Context, wide: Boolean, iconId: Int?, statusText: String) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    val provider = if (wide) ZoomWidgetWide::class.java else ZoomWidgetSmall::class.java
    val ids = manager.getAppWidgetIds(ComponentName(context, provider))
    if (ids.isEmpty()) return
    val layout = if (wide) R.layout.widget_wide else R.layout.widget_small
    val views = RemoteViews(context.packageName, layout)
    if (iconId != null) views.setInt(iconId, "setImageAlpha", 90)
    views.setTextViewText(R.id.widget_upd, statusText)
    runCatching { manager.partiallyUpdateAppWidget(ids, views) }
}

private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
    context,
    0,
    Intent(context, MainActivity::class.java),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

private fun widgetBroadcast(context: Context, wide: Boolean, action: String, cmd: ControlCmd?): PendingIntent {
    val intent = Intent(context, ZoomWidgetActionReceiver::class.java)
        .setAction(action)
        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        .putExtra(ZoomWidgetActionReceiver.EXTRA_WIDE, wide)
    cmd?.let { intent.putExtra(ZoomWidgetActionReceiver.EXTRA_CMD, it.name) }
    return PendingIntent.getBroadcast(
        context,
        (wide.toString() + action + cmd?.name).hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** 颜色全从 [zoomColors] 取，和 App 内同一套令牌、同一个车漆算法。 */
private class WidgetInk(context: Context, private val views: RemoteViews, appearance: Appearance) {
    private val light = zoomColors(false, appearance.paint)
    private val dark = zoomColors(true, appearance.paint)

    /** 交给桌面按夜间模式挑。 */
    private val auto = appearance.themeMode == ThemeMode.System && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    private val isDark = when (appearance.themeMode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System ->
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
    }

    fun text(id: Int, pick: (ZoomColors) -> Color) = color(id, "setTextColor", pick)

    fun tint(id: Int, pick: (ZoomColors) -> Color) = color(id, "setColorFilter", pick)

    /** layout 里默认是跟夜间模式走的那份（widget_bg 等），跟随系统时不用改。 */
    fun background(id: Int, darkRes: Int, lightRes: Int) {
        if (auto) return
        views.setInt(id, "setBackgroundResource", if (isDark) darkRes else lightRes)
    }

    private fun color(id: Int, method: String, pick: (ZoomColors) -> Color) {
        if (auto && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorInt(id, method, pick(light).toArgb(), pick(dark).toArgb())
        } else {
            views.setInt(id, method, pick(if (isDark) dark else light).toArgb())
        }
    }
}
