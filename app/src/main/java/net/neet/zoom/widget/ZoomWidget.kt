package net.neet.zoom.widget

import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.neet.zoom.MainActivity
import net.neet.zoom.R
import net.neet.zoom.core.common.Diag
import net.neet.zoom.core.model.ControlCmd

/** 2×2：只读车况 + 刷新。 */
class ZoomWidgetSmall : ZoomWidgetBase() {
    override val wide = false
}

/** 4×2：车况 + 锁车 / 解锁 / 寻车。 */
class ZoomWidgetWide : ZoomWidgetBase() {
    override val wide = true
}

/**
 * 小组件只读 [WidgetSnapshot] 渲染，不在 `onUpdate` 里发网络请求——
 * 系统 30 分钟一次的 `updatePeriodMillis` 如果每次都打控车网关，等于给车端加了个定时轮询。
 * 真正的刷新只在用户点「刷新」时发生。
 */
abstract class ZoomWidgetBase : AppWidgetProvider() {
    abstract val wide: Boolean

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = renderWidget(context, wide)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }
}

/**
 * 桌面小组件按钮点击处理（`exported=false`）。
 *
 * 与 [ZoomWidgetBase] 拆开的原因：
 * - `AppWidgetProvider` 必须 `exported=true` 才能稳定收到系统/桌面的 `APPWIDGET_UPDATE`；
 * - 实际控车广播留在未导出的接收器里，只接受本应用发出的 PendingIntent。
 *
 * 不在广播接收器里直接跑 `goAsync()` 发网络/蓝牙请求：
 * Android 15+ 及 HyperOS 等系统会限制纯后台广播进程的网络访问并按 10s 超时冻结，
 * 必须把请求立即转交给短时前台服务 [WidgetActionService]（失败退回 [WidgetActionWorker]），
 * 让小组件在不打开 App 的情况下也能正常发请求。
 */
class ZoomWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_REFRESH && action != ACTION_CMD) return
        val wide = intent.getBooleanExtra(EXTRA_WIDE, true)
        val rawCmd = intent.getStringExtra(EXTRA_CMD)
        val cmd = if (action == ACTION_CMD) {
            ControlCmd.entries.firstOrNull { it.name == rawCmd } ?: return
        } else {
            null
        }
        Diag.i("widget", "tap action=$action cmd=${cmd?.cloud ?: "-"} wide=$wide")

        // 解锁类操作要求手机先解锁：锁屏时趁广播回调处于 BAL 豁免窗口内直接拉起 App 走解锁流程。
        if (cmd != null && cmd.opensCar &&
            context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true
        ) {
            postWidgetToast(context, "请先解锁手机")
            openZoomApp(context, shortcutFor(cmd))
            return
        }

        markWidgetBusy(
            context,
            wide,
            if (cmd != null) busyIcon(cmd) else R.id.widget_refresh,
            if (cmd != null) "${cmd.label}中…" else "同步中…",
        )
        WidgetActionDispatcher.enqueue(context, action, wide, cmd?.name)
    }

    internal companion object {
        const val ACTION_REFRESH = "net.neet.zoom.widget.REFRESH"
        const val ACTION_CMD = "net.neet.zoom.widget.CMD"
        const val EXTRA_CMD = "cmd"
        const val EXTRA_WIDE = "wide"
    }
}

/** 会让车「开起来」的操作：锁屏时不允许直接从小组件下发。 */
internal val ControlCmd.opensCar: Boolean
    get() = this == ControlCmd.UnLockDoor ||
        this == ControlCmd.OpenTrunk ||
        this == ControlCmd.OpenWindow ||
        this == ControlCmd.StartEngine ||
        this == ControlCmd.UnlockKeyDriving

internal fun openZoomApp(context: Context, shortcut: String? = null) {
    val intent = if (shortcut != null) {
        MainActivity.shortcutIntent(context, shortcut).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    } else {
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Diag.w("widget", "openApp blocked: ${it.message}") }
}

internal fun shortcutFor(cmd: ControlCmd): String? = when (cmd) {
    ControlCmd.LockDoor -> MainActivity.SHORTCUT_LOCK
    ControlCmd.UnLockDoor -> MainActivity.SHORTCUT_UNLOCK
    ControlCmd.RemoteSearchCar -> MainActivity.SHORTCUT_SEARCH
    else -> null
}

internal fun busyIcon(cmd: ControlCmd): Int? = when (cmd) {
    ControlCmd.LockDoor -> R.id.widget_lock_icon
    ControlCmd.UnLockDoor -> R.id.widget_unlock_icon
    ControlCmd.RemoteSearchCar -> R.id.widget_find_icon
    else -> null
}

internal fun postWidgetToast(context: Context, message: String) {
    runCatching { Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show() }
}

internal suspend fun showWidgetToast(context: Context, message: String) {
    withContext(Dispatchers.Main.immediate) {
        postWidgetToast(context, message)
    }
}

/** App 拉到新车况后同步给桌面：写缓存，再按缓存重绘。 */
fun pushWidgetSnapshot(context: Context, data: WidgetSnapshot.Data) {
    WidgetSnapshot.write(context, data)
    refreshWidgets(context)
}
