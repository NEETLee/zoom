package net.neet.zoom.core.control

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import net.neet.zoom.core.blekey.BleKeyGateway
import net.neet.zoom.core.blekey.BleLinkState
import net.neet.zoom.core.common.Outcome
import net.neet.zoom.core.common.friendlyMessage
import net.neet.zoom.core.model.ControlChannel
import net.neet.zoom.core.model.ControlCmd
import net.neet.zoom.core.model.ControlRequest
import net.neet.zoom.core.model.HudStage
import net.neet.zoom.core.model.HudState
import net.neet.zoom.core.model.Session
import javax.inject.Inject
import javax.inject.Singleton

interface CloudControl {
    /**
     * [awaitAck] 为 false 时只把指令送到，不等车端回执。
     * 回执要靠轮询 `get-control-result`，车端真正执行完往往要十几秒；
     * 唤醒和主动上传车况这类没人等结果的指令不该为此挂着。
     */
    suspend fun execute(
        session: Session,
        request: ControlRequest,
        onStage: (HudStage) -> Unit = {},
        awaitAck: Boolean = true,
    ): Outcome<Unit>

    suspend fun sendRiskSms(session: Session): Outcome<Unit>

    suspend fun verifyRiskSms(session: Session, code: String, type: String): Outcome<Unit>
}

/**
 * 串行队列 + 策略：BLE 能处理则走钥匙，否则云端。HUD 跟着真实网络步骤走。
 */
@Singleton
class VehicleController @Inject constructor(
    private val ble: BleKeyGateway,
    private val cloud: CloudControl,
    private val sessions: net.neet.zoom.core.auth.SessionStore,
) {
    private val mutex = Mutex()
    private val _hud = MutableStateFlow(HudState())
    val hud: StateFlow<HudState> = _hud.asStateFlow()
    val bleState: StateFlow<BleLinkState> = ble.state

    /**
     * [submitSilent] 送到就返回，车端还要接着跑几秒，而网关一次只认一条在途指令。
     * [mutex] 只挡住了「同时发」，挡不住「车还没跑完就发下一条」——
     * 那种情况服务端回 code=4000，表现出来就是锁车成功、紧跟着的哨兵自己失败。
     */
    @Volatile
    private var gatewayBusyUntil = 0L

    suspend fun submit(request: ControlRequest): Outcome<Unit> = mutex.withLock {
        val session = sessions.current() ?: return Outcome.Err("未登录")
        val preferBle = ble.canHandle(request.cmd)
        var channel = if (preferBle) ControlChannel.Ble else ControlChannel.Cloud
        net.neet.zoom.core.common.Diag.i(
            "ctl",
            "submit ${request.cmd.cloud} preferBle=$preferBle rke=${ble.rkeReady.value} " +
                "ble=${ble.state.value} offline=${ble.offlineLeft.value} hasPin=${!request.pin.isNullOrBlank()}",
        )
        emit(
            HudState(
                visible = true,
                title = titleOf(request.cmd, channel),
                subtitle = step(HudStage.Wake, channel),
                stage = HudStage.Wake,
                running = true,
                channel = channel,
            ),
        )
        val result = if (preferBle) {
            // 已经鉴权就直接写 RKE；刚走远回来还是 Idle/Nearby，HUD 停在「查找车辆」
            // 让 sendRke 当场扫描握手。以前这里一律切到 Auth，还没连上的人会以为在鉴权，
            // 实际却因为 canHandle 要求已连接而根本没走蓝牙。
            if (ble.rkeReady.value) {
                emit(_hud.value.copy(stage = HudStage.Auth, subtitle = step(HudStage.Auth, channel)))
            }
            val bleOut = ble.sendRke(request.cmd)
            if (bleOut.isSuccess) {
                net.neet.zoom.core.common.Diag.i("ctl", "ble ok ${request.cmd.cloud}")
                Outcome.Ok(Unit)
            } else {
                channel = ControlChannel.Cloud
                // 带上蓝牙那边的原话。「近车未响应」把「钥匙额度用尽」「鉴权失败」
                // 这些能说清的原因全盖掉了，用户只会觉得站在车边还要输 PIN 莫名其妙。
                val why = bleOut.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "近车未响应"
                net.neet.zoom.core.common.Diag.w("ctl", "ble fail ${request.cmd.cloud}: $why → cloud")
                emit(_hud.value.copy(title = titleOf(request.cmd, channel), channel = channel, subtitle = "$why，改走云端"))
                cloud.execute(session, request, onStage = { stage ->
                    emit(_hud.value.copy(stage = stage, subtitle = step(stage, channel), channel = channel))
                })
            }
        } else {
            cloud.execute(session, request, onStage = { stage ->
                emit(_hud.value.copy(stage = stage, subtitle = step(stage, channel)))
            })
        }
        when (result) {
            is Outcome.Ok -> {
                net.neet.zoom.core.common.Diag.i("ctl", "ok ${request.cmd.cloud} via=$channel")
                emit(_hud.value.copy(stage = HudStage.Ack, subtitle = step(HudStage.Ack, channel), done = true, running = false))
                delay(900)
                emit(HudState())
            }
            is Outcome.Err -> {
                net.neet.zoom.core.common.Diag.w(
                    "ctl",
                    "err ${request.cmd.cloud} via=$channel code=${result.code} ${result.message}",
                )
                if (result.message == CloudControlImpl.PIN_REQUIRED ||
                    result.message == CloudControlImpl.SMS_REQUIRED
                ) {
                    emit(HudState())
                } else {
                    emit(_hud.value.copy(failed = true, running = false, subtitle = friendlyMessage(result.message), done = false))
                    delay(1400)
                    emit(HudState())
                }
            }
        }
        result
    }

    /**
     * 后台指令：不显示 HUD、不回落 BLE、**不等回执**。
     * 给预唤醒和主动上传车况用，静默下发不展示进度条。
     *
     * 只等"送到"这一步（三个请求，约一两秒），拿到任务号就返回。
     * 等回执是错的：车端执行完要十几秒，而这类指令没人等结果，
     * 死等只会让下拉刷新一直转，还攥着锁让用户点的控车按不动。
     *
     * [timeoutMs] 只是网络卡死时的兜底，不是给车端留的时间。
     */
    suspend fun submitSilent(
        request: ControlRequest,
        timeoutMs: Long = 10_000,
    ): Outcome<Unit> = mutex.withLock {
        val session = sessions.current() ?: return Outcome.Err("未登录")
        val out = withTimeoutOrNull(timeoutMs) { cloud.execute(session, request, awaitAck = false) }
            ?: Outcome.Err(SILENT_TIMEOUT)
        if (out is Outcome.Ok) gatewayBusyUntil = System.currentTimeMillis() + SILENT_BUSY_MS
        out
    }

    /**
     * 给桌面小组件用的快速通道：近车优先走 BLE 数字钥匙（免 PIN、秒回），
     * 附近扫不到（[bleScanTimeoutMs]）或握手超时立刻回落云端快发（不等车端长轮询），
     * 并把真实结果（含需要 PIN / 短信验证 / 网关忙）返回给小组件做提示或跳转。
     */
    suspend fun submitQuick(
        request: ControlRequest,
        bleTimeoutMs: Long = 6_000,
        bleScanTimeoutMs: Long = 2_500,
        cloudTimeoutMs: Long = 15_000,
    ): Outcome<ControlChannel> = mutex.withLock {
        val session = sessions.current() ?: return Outcome.Err("未登录")
        if (ble.canHandle(request.cmd)) {
            net.neet.zoom.core.common.Diag.i(
                "ctl",
                "quick ble ${request.cmd.cloud} rke=${ble.rkeReady.value} state=${ble.state.value}",
            )
            val bleOut = withTimeoutOrNull(bleTimeoutMs) {
                ble.sendRke(request.cmd, scanTimeoutMs = bleScanTimeoutMs)
            }
            if (bleOut?.isSuccess == true) {
                net.neet.zoom.core.common.Diag.i("ctl", "quick ble ok ${request.cmd.cloud}")
                return Outcome.Ok(ControlChannel.Ble)
            }
            val why = bleOut?.exceptionOrNull()?.message ?: "蓝牙超时"
            net.neet.zoom.core.common.Diag.w("ctl", "quick ble fail ${request.cmd.cloud}: $why → cloud")
        }
        val out = withTimeoutOrNull(cloudTimeoutMs) { cloud.execute(session, request, awaitAck = false) }
            ?: Outcome.Err(SILENT_TIMEOUT)
        when (out) {
            is Outcome.Ok -> {
                gatewayBusyUntil = System.currentTimeMillis() + SILENT_BUSY_MS
                ble.markOnline()
                net.neet.zoom.core.common.Diag.i("ctl", "quick cloud ok ${request.cmd.cloud}")
                Outcome.Ok(ControlChannel.Cloud)
            }
            is Outcome.Err -> {
                net.neet.zoom.core.common.Diag.w("ctl", "quick cloud err ${request.cmd.cloud} code=${out.code} ${out.message}")
                out
            }
        }
    }

    /**
     * 等车端把静默指令跑完再继续。给要连着下发第二条的调用方用——
     * 自动补哨兵、场景链。用户自己点的单条指令不用等：他按的时候网关多半已经空了，
     * 为一个猜测让按钮卡上几秒，比偶尔被顶回来更难受。
     */
    suspend fun awaitGatewayIdle() {
        val wait = gatewayBusyUntil - System.currentTimeMillis()
        if (wait > 0) delay(wait.coerceAtMost(SILENT_BUSY_MS))
    }

    suspend fun sendRiskSms(): Outcome<Unit> {
        val session = sessions.current() ?: return Outcome.Err("未登录")
        return cloud.sendRiskSms(session)
    }

    suspend fun verifyRiskSms(code: String, type: String): Outcome<Unit> {
        val session = sessions.current() ?: return Outcome.Err("未登录")
        return cloud.verifyRiskSms(session, code, type)
    }

    /**
     * 车况轮询成功就说明手机联网、token 也有效，正好是数字钥匙「离线额度」该归零的时机。
     * 挂在这里而不是挂在钥匙下载上：下载有本地缓存短路，不发请求，证明不了联网。
     */
    fun markBleOnline() = ble.markOnline()

    suspend fun connectBle(): Outcome<Unit> = ble.connect()

    suspend fun downloadBleKey(): Outcome<String> = ble.downloadKey()

    suspend fun probeBle() = ble.probeNearby()

    val bleKeyReady: StateFlow<Boolean> = ble.keyReady
    val bleKeyMac: StateFlow<String> = ble.keyMac
    val bleOfflineLeft: StateFlow<Int> = ble.offlineLeft

    /** 界面拿它把长按降级成单击，见 `ControlCmd.confirmVia`。 */
    val bleRkeReady: StateFlow<Boolean> = ble.rkeReady

    fun disconnectBle() = ble.disconnect()

    fun syncBleKey() = ble.syncFromSession()

    private fun emit(state: HudState) {
        _hud.value = state
    }

    private fun titleOf(cmd: ControlCmd, channel: ControlChannel): String =
        cmd.label + if (channel == ControlChannel.Ble) " · 近车蓝牙" else " · 云端控车"

    private fun step(stage: HudStage, channel: ControlChannel): String = when (stage) {
        // 这一段以前写「唤醒车辆」，但这里并没有发唤醒。
        // 预唤醒 `remotePreWakeCtl` 在进 App 时发一次（见 AppViewModel.preWake），不在单条控车链路上。
        HudStage.Wake -> if (channel == ControlChannel.Ble) "查找车辆" else "建立控车会话"
        HudStage.Auth -> if (channel == ControlChannel.Ble) "数字钥匙鉴权" else "PIN · RSA"
        HudStage.Send -> if (channel == ControlChannel.Ble) "GATT 写入 fffd" else "已下发，等待回执"
        HudStage.Ack -> if (channel == ControlChannel.Ble) "notify fffe" else "车辆已执行"
    }

    companion object {
        /** 静默指令没等到回执。不是失败，只是别再等了。 */
        const val SILENT_TIMEOUT = "静默指令超时"

        /**
         * 送到之后还要给车端留多久。通常 `cmdSendTime`→`cmdFinishTime` 是 1~6 秒，
         * 往上取整留一点余量。
         */
        private const val SILENT_BUSY_MS = 8_000L
    }
}
