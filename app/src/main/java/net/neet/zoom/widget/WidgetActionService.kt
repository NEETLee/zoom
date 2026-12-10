package net.neet.zoom.widget

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.neet.zoom.MainActivity
import net.neet.zoom.R
import net.neet.zoom.core.auth.SessionStore
import net.neet.zoom.core.auth.VehicleRepository
import net.neet.zoom.core.common.Diag
import net.neet.zoom.core.common.Outcome
import net.neet.zoom.core.common.friendlyMessage
import net.neet.zoom.core.control.CloudControlImpl
import net.neet.zoom.core.control.VehicleController
import net.neet.zoom.core.model.ControlChannel
import net.neet.zoom.core.model.ControlCmd
import net.neet.zoom.core.model.ControlRequest
import java.util.concurrent.atomic.AtomicInteger

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetActionEntryPoint {
    fun sessions(): SessionStore
    fun vehicleRepo(): VehicleRepository
    fun controller(): VehicleController
}

/**
 * 把小组件点击派发到合法的前台/任务生命周期里执行，避免在纯 `BroadcastReceiver.goAsync()` 里
 * 被 Android 15+ 后台网络限制或 HyperOS 后台冻结卡死请求。
 *
 * 优先走 `shortService` 前台服务（即时启动、不拉起 App 界面、完成即撤掉通知）；
 * 极端 ROM 拒启前台服务时自动退回 WorkManager 加急任务。
 */
internal object WidgetActionDispatcher {
    fun enqueue(context: Context, action: String, wide: Boolean, cmdName: String?) {
        val intent = WidgetActionService.intent(context, action, wide, cmdName)
        val started = runCatching {
            ContextCompat.startForegroundService(context, intent)
            true
        }.getOrElse { err ->
            Diag.w("widget", "startForegroundService denied: ${err.javaClass.simpleName}: ${err.message}")
            false
        }
        if (!started) {
            WidgetActionWorker.enqueue(context.applicationContext, action, wide, cmdName)
        }
    }
}

/**
 * 桌面小组件短时前台服务（`foregroundServiceType="shortService"`）。
 *
 * 不使用 `@AndroidEntryPoint`：避免冷启动时在主线程 `onCreate` 里先解 `EncryptedSharedPreferences`，
 * 保证 `startForeground()` 毫秒级完成，依赖项放到 IO 协程通过 [EntryPointAccessors] 延迟获取。
 */
class WidgetActionService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeCount = AtomicInteger(0)

    @Volatile
    private var lastStartId: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val action = intent?.action.orEmpty()
        val wide = intent?.getBooleanExtra(ZoomWidgetActionReceiver.EXTRA_WIDE, true) ?: true
        val rawCmd = intent?.getStringExtra(ZoomWidgetActionReceiver.EXTRA_CMD)
        val cmd = ControlCmd.entries.firstOrNull { it.name == rawCmd }

        val label = when {
            action == ZoomWidgetActionReceiver.ACTION_REFRESH -> "正在同步车况…"
            cmd != null -> "正在${cmd.label}…"
            else -> "正在执行小组件操作…"
        }
        val promoted = promoteForeground(label)
        if (!promoted) {
            if (action == ZoomWidgetActionReceiver.ACTION_REFRESH || action == ZoomWidgetActionReceiver.ACTION_CMD) {
                WidgetActionWorker.enqueue(applicationContext, action, wide, rawCmd)
            }
            if (activeCount.get() <= 0) stopSelf(startId)
            return START_NOT_STICKY
        }

        if (action != ZoomWidgetActionReceiver.ACTION_REFRESH && action != ZoomWidgetActionReceiver.ACTION_CMD) {
            if (activeCount.get() <= 0) finishService()
            return START_NOT_STICKY
        }

        activeCount.incrementAndGet()
        serviceScope.launch {
            try {
                WidgetActionExecutor.execute(applicationContext, action, wide, rawCmd)
            } catch (t: Throwable) {
                Diag.w("widget", "service action failed: ${t.javaClass.simpleName}: ${t.message}")
                refreshWidgets(applicationContext)
            } finally {
                if (activeCount.decrementAndGet() <= 0) {
                    withContext(Dispatchers.Main.immediate) {
                        if (activeCount.get() <= 0) finishService()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) {
        handleTimeout(startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        handleTimeout(startId)
    }

    private fun handleTimeout(startId: Int) {
        Diag.w("widget", "shortService timeout startId=$startId")
        serviceScope.coroutineContext.cancelChildren()
        activeCount.set(0)
        refreshWidgets(applicationContext)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    private fun promoteForeground(statusText: String): Boolean {
        val notification = WidgetNotifications.buildProgress(applicationContext, statusText)
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
        } else {
            0
        }
        return runCatching {
            ServiceCompat.startForeground(this, WidgetNotifications.PROGRESS_ID, notification, fgsType)
            true
        }.getOrElse { err ->
            Diag.w("widget", "startForeground failed: ${err.javaClass.simpleName}: ${err.message}")
            false
        }
    }

    private fun finishService() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelfResult(lastStartId)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    internal companion object {
        fun intent(context: Context, action: String, wide: Boolean, cmdName: String?): Intent =
            Intent(context.applicationContext, WidgetActionService::class.java)
                .setAction(action)
                .putExtra(ZoomWidgetActionReceiver.EXTRA_WIDE, wide)
                .apply {
                    if (!cmdName.isNullOrBlank()) putExtra(ZoomWidgetActionReceiver.EXTRA_CMD, cmdName)
                }
    }
}

/** 前台服务被系统拦截时的兜底：交给 WorkManager 加急任务（带联网约束）执行。 */
class WidgetActionWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val rawCmd = inputData.getString(KEY_CMD)
        val cmd = ControlCmd.entries.firstOrNull { it.name == rawCmd }
        val text = if (cmd != null) "正在${cmd.label}…" else "正在同步车况…"
        val n = WidgetNotifications.buildProgress(applicationContext, text)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(WidgetNotifications.PROGRESS_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } else {
            ForegroundInfo(WidgetNotifications.PROGRESS_ID, n)
        }
    }

    override suspend fun doWork(): Result {
        val action = inputData.getString(KEY_ACTION).orEmpty()
        val wide = inputData.getBoolean(KEY_WIDE, true)
        val rawCmd = inputData.getString(KEY_CMD)
        return try {
            WidgetActionExecutor.execute(applicationContext, action, wide, rawCmd)
            Result.success()
        } catch (t: Throwable) {
            Diag.w("widget", "worker action failed: ${t.javaClass.simpleName}: ${t.message}")
            refreshWidgets(applicationContext)
            Result.failure()
        }
    }

    internal companion object {
        private const val KEY_ACTION = "action"
        private const val KEY_WIDE = "wide"
        private const val KEY_CMD = "cmd"

        fun enqueue(context: Context, action: String, wide: Boolean, cmdName: String?) {
            val req = OneTimeWorkRequestBuilder<WidgetActionWorker>()
                .setInputData(
                    workDataOf(
                        KEY_ACTION to action,
                        KEY_WIDE to wide,
                        KEY_CMD to cmdName,
                    ),
                )
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context).enqueue(req)
        }
    }
}

internal object WidgetActionExecutor {
    suspend fun execute(context: Context, action: String, wide: Boolean, rawCmd: String?) {
        val entry = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetActionEntryPoint::class.java,
        )
        when (action) {
            ZoomWidgetActionReceiver.ACTION_REFRESH -> handleRefresh(context, entry, wide)
            ZoomWidgetActionReceiver.ACTION_CMD -> handleCommand(context, entry, wide, rawCmd)
        }
    }

    private suspend fun handleRefresh(context: Context, entry: WidgetActionEntryPoint, wide: Boolean) {
        val session = entry.sessions().current()
        if (session == null || !session.iovReady) {
            refreshWidgets(context)
            openZoomApp(context)
            return
        }
        // 和下拉刷新一样：先让车主动上传，再读。车睡着就只更新缓存里的旧值。
        entry.controller().submitSilent(ControlRequest(ControlCmd.UpCarCondition), timeoutMs = 3_500)
        when (val r = entry.vehicleRepo().refresh()) {
            is Outcome.Ok -> {
                entry.controller().markBleOnline()
                val v = r.value
                WidgetSnapshot.write(
                    context,
                    WidgetSnapshot.Data(
                        soc = v.socDsp,
                        rangeKm = v.totalRangeMile.toString(),
                        locked = v.doorsLocked,
                        charging = v.charging,
                        airOn = v.airOn,
                        plate = session.plate,
                        updatedAt = System.currentTimeMillis(),
                        signedIn = true,
                    ),
                )
                refreshWidgets(context)
                showWidgetToast(context, "车况已更新")
            }
            is Outcome.Err -> {
                Diag.w("widget", "refresh err ${r.message}")
                refreshWidgets(context)
                markWidgetBusy(context, wide, null, "刷新失败")
                showWidgetToast(context, "刷新失败：${friendlyMessage(r.message)}")
            }
        }
    }

    private suspend fun handleCommand(
        context: Context,
        entry: WidgetActionEntryPoint,
        wide: Boolean,
        rawCmd: String?,
    ) {
        val cmd = ControlCmd.entries.firstOrNull { it.name == rawCmd } ?: return
        val session = entry.sessions().current()
        if (session == null || !session.iovReady) {
            refreshWidgets(context)
            openZoomApp(context)
            return
        }
        when (val r = entry.controller().submitQuick(ControlRequest(cmd))) {
            is Outcome.Ok -> {
                val channel = r.value
                applyOptimistic(context, cmd)
                refreshWidgets(context)
                val tip = if (channel == ControlChannel.Ble) {
                    "${cmd.label}成功（近车蓝牙）"
                } else {
                    "${cmd.label}已下发"
                }
                showWidgetToast(context, tip)
            }
            is Outcome.Err -> {
                when (r.message) {
                    CloudControlImpl.PIN_REQUIRED -> {
                        refreshWidgets(context)
                        markWidgetBusy(context, wide, null, "需输 PIN · 点此打开")
                        showWidgetToast(context, "需要控车 PIN，正在打开 zoom")
                        val shortcut = shortcutFor(cmd)
                        openZoomApp(context, shortcut)
                        WidgetNotifications.notifyAuthRequired(
                            context = context,
                            title = "${cmd.label}需要输入控车 PIN",
                            body = "点击打开 zoom 输入 PIN 完成操作",
                            shortcut = shortcut,
                        )
                    }
                    CloudControlImpl.SMS_REQUIRED -> {
                        refreshWidgets(context)
                        markWidgetBusy(context, wide, null, "需短信验证")
                        showWidgetToast(context, "需要短信验证，正在打开 zoom")
                        val shortcut = shortcutFor(cmd)
                        openZoomApp(context, shortcut)
                        WidgetNotifications.notifyAuthRequired(
                            context = context,
                            title = "${cmd.label}需要短信验证",
                            body = "点击打开 zoom 完成短信验证",
                            shortcut = shortcut,
                        )
                    }
                    else -> {
                        refreshWidgets(context)
                        markWidgetBusy(context, wide, null, "${cmd.label}失败")
                        showWidgetToast(context, "${cmd.label}失败：${friendlyMessage(r.message)}")
                    }
                }
            }
        }
    }

    private fun applyOptimistic(context: Context, cmd: ControlCmd) {
        val cur = WidgetSnapshot.read(context)
        val updated = when (cmd) {
            ControlCmd.LockDoor -> cur.copy(locked = true, updatedAt = System.currentTimeMillis(), signedIn = true)
            ControlCmd.UnLockDoor -> cur.copy(locked = false, updatedAt = System.currentTimeMillis(), signedIn = true)
            else -> cur.copy(updatedAt = System.currentTimeMillis(), signedIn = true)
        }
        WidgetSnapshot.write(context, updated)
    }
}

internal object WidgetNotifications {
    private const val CHANNEL_PROGRESS = "zoom_widget_action"
    private const val CHANNEL_AUTH = "zoom_widget_auth"
    const val PROGRESS_ID = 2201
    private const val AUTH_ID = 2202
    private const val AUTH_TIMEOUT_MS = 3 * 60_000L

    fun buildProgress(context: Context, text: String): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notify_lock)
            .setContentTitle("zoom 小组件")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /**
     * Android 14+ 后台静默拦截 `startActivity()` 时，补发一条可点通知兜底，
     * 避免需要 PIN / 短信验证时桌面毫无反馈。
     */
    fun notifyAuthRequired(context: Context, title: String, body: String, shortcut: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannels(context)
        val target = if (shortcut != null) {
            MainActivity.shortcutIntent(context, shortcut)
        } else {
            Intent(context, MainActivity::class.java)
        }
        val open = PendingIntent.getActivity(
            context,
            AUTH_ID,
            target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_AUTH)
            .setSmallIcon(R.drawable.ic_notify_lock)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(AUTH_TIMEOUT_MS)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(AUTH_ID, n) }
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL_PROGRESS) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_PROGRESS, "小组件控车", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "桌面小组件发送控车或刷新车况时的临时状态"
                    setShowBadge(false)
                },
            )
        }
        if (mgr.getNotificationChannel(CHANNEL_AUTH) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_AUTH, "小组件验证提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "小组件控车需要输入控车 PIN 或短信验证时提醒"
                },
            )
        }
    }
}
