package net.neet.zoom.core.control

import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.neet.zoom.core.auth.SessionStore
import net.neet.zoom.core.auth.VdpMqttClient
import net.neet.zoom.core.common.Diag
import net.neet.zoom.core.common.Outcome
import net.neet.zoom.core.model.ConfirmLevel
import net.neet.zoom.core.model.ControlCmd
import net.neet.zoom.core.model.ControlRequest
import net.neet.zoom.core.model.HudStage
import net.neet.zoom.core.model.Session
import net.neet.zoom.core.network.client.IovClient
import net.neet.zoom.core.network.crypto.RsaSafe
import net.neet.zoom.core.network.json.str
import net.neet.zoom.core.network.json.strAny
import net.neet.zoom.core.network.json.unwrapData
import net.neet.zoom.core.network.json.unwrapDeep
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 云端远控主流程（双模式）：
 * - 普通版（`netLinkCar=1`）：`createPinVerifyCode → security/key → RSA 加密 POST v4/execute → 轮询回执`
 * - 激光版（`netLinkCar=0`）：`security/key → RSA 加密 POST v2/vot-pin/check-pin → VDP MQTT commands/req → 等待 commands/res`
 * 首次请求可传空 PIN；服务端返回 code=3 时再引导用户输入 PIN。
 */
@Singleton
class CloudControlImpl @Inject constructor(
    private val client: IovClient,
    private val store: SessionStore,
    private val mqtt: VdpMqttClient,
) : CloudControl {
    override suspend fun execute(
        session: Session,
        request: ControlRequest,
        onStage: (HudStage) -> Unit,
        awaitAck: Boolean,
    ): Outcome<Unit> {
        if (session.token.isBlank() || session.carId.isBlank()) {
            return Outcome.Err("未绑定车辆，无法下发")
        }
        val pin = request.pin?.filter(Char::isDigit).orEmpty()
        if (request.cmd.level == ConfirmLevel.Pin && pin.length != 6) {
            return Outcome.Err(PIN_REQUIRED)
        }
        if (session.useMqttCondition) {
            return executeMqtt(session, request, pin, onStage, awaitAck)
        }
        onStage(HudStage.Auth)
        Diag.i(
            "cloud",
            "exec ${request.cmd.cloud} hasPin=${pin.length == 6} awaitAck=$awaitAck",
        )
        val sent = sendV4(session, request, pin)
        val taskId = when (sent) {
            is Outcome.Ok -> sent.value
            is Outcome.Err -> return sent
        }
        if (taskId.isBlank()) return Outcome.Err("服务未返回任务号")
        onStage(HudStage.Send)
        if (!awaitAck) return Outcome.Ok(Unit)
        return pollResult(session, taskId)
    }

    private suspend fun executeMqtt(
        session: Session,
        request: ControlRequest,
        pin: String,
        onStage: (HudStage) -> Unit,
        awaitAck: Boolean,
    ): Outcome<Unit> {
        if (request.cmd == ControlCmd.UpCarCondition) {
            onStage(HudStage.Send)
            return mqtt.requestPropertyReload(session)
        }
        val spec = toMqttSpec(request)
            ?: return Outcome.Err("当前车型暂不支持此远程指令")
        onStage(HudStage.Auth)
        val airTempNote = spec.params["airTemperature"]?.let { " airTemp=$it" }.orEmpty()
        Diag.i(
            "cloud",
            "exec-mqtt ${request.cmd.cloud} -> ${spec.serviceCode}/${spec.commandCode}$airTempNote hasPin=${pin.length == 6} awaitAck=$awaitAck",
        )
        if (spec.needPinCheck) {
            val checked = checkMqttPin(session, request.cmd.cloud, pin)
            if (checked is Outcome.Err) return checked
        }
        onStage(HudStage.Send)
        return mqtt.sendCommand(
            session = session,
            serviceCode = spec.serviceCode,
            commandCode = spec.commandCode,
            commandName = spec.commandName,
            params = spec.params,
            awaitAck = awaitAck,
        )
    }

    private suspend fun checkMqttPin(session: Session, cmdType: String, pin: String): Outcome<Unit> {
        val verifyCode = if (pin.length == 6) {
            val verify = client.postForm(
                "/app-third/api/control/createPinVerifyCode",
                mapOf("token" to latestToken(session), "carId" to session.carId),
            )
            when (verify) {
                is Outcome.Ok -> unwrapData(verify.value).str("pinVerifyCode", "verifyCode", "data")
                    .ifBlank { verify.value.str("data") }
                is Outcome.Err -> return mapControlUnitErr(verify)
            }
        } else {
            ""
        }
        val key = client.get(
            "/app-third/api/v2/security/key",
            mapOf("token" to latestToken(session), "carId" to session.carId, "mobile" to session.mobile),
        )
        val pub = when (key) {
            is Outcome.Ok -> unwrapData(key.value).str("publicKey", "pubKey", "data")
                .ifBlank { key.value.str("data") }
            is Outcome.Err -> return mapControlUnitErr(key)
        }
        if (pub.isBlank()) return Outcome.Err("未拿到控车公钥")
        val payload = buildJsonObject {
            put("deviceId", store.deviceId())
            put("type", cmdType)
            if (pin.length == 6) {
                put("pin", pin)
                if (verifyCode.isNotBlank()) put("pinVerifyCode", verifyCode)
            }
        }.toString()
        val encrypted = runCatching { RsaSafe.encrypt(payload, pub) }
            .getOrElse { return Outcome.Err("控车鉴权加密失败", it) }
        val r = client.postForm(
            "/app-third/api/v2/vot-pin/check-pin",
            mapOf(
                "s" to encrypted,
                "carId" to session.carId,
                "token" to latestToken(session),
                "isNev" to "0",
            ),
        )
        return when (r) {
            is Outcome.Ok -> Outcome.Ok(Unit)
            is Outcome.Err -> mapControlUnitErr(r)
        }
    }

    private data class MqttCmdSpec(
        val serviceCode: String,
        val commandCode: String,
        val commandName: String,
        val params: JsonObject,
        val needPinCheck: Boolean = true,
    )

    private fun toMqttSpec(request: ControlRequest): MqttCmdSpec? {
        val args = request.args
        return when (request.cmd) {
            ControlCmd.OpenAir -> {
                val defrost = args["frontDefrostStatus"]
                if (!defrost.isNullOrBlank()) {
                    val defrostVal = defrost.toIntOrNull() ?: 0
                    MqttCmdSpec(
                        serviceCode = "AC_Service",
                        commandCode = "OpenAir",
                        commandName = "打开空调",
                        params = buildJsonObject {
                            put("cmdOverTime", 180)
                            put("airRunTime", 0)
                            put("airMode", 0)
                            put("airOption", 0)
                            put("airTemperature", 250)
                            put("airWind", 0)
                            put("frontDefrostStatus", defrostVal)
                        },
                    )
                } else {
                    val temp = (args["temperature"]?.toIntOrNull() ?: 25).coerceIn(18, 32)
                    val supp = args["airTempSupplement"]?.toIntOrNull() ?: 0
                    MqttCmdSpec(
                        serviceCode = "AC_Service",
                        commandCode = "OpenAir",
                        commandName = "打开空调",
                        params = buildJsonObject {
                            put("cmdOverTime", 180)
                            put("airRunTime", 0)
                            put("airMode", 0)
                            put("airOption", 0)
                            put("airTemperature", temp * 10 + supp)
                            put("airWind", 0)
                            put("frontDefrostStatus", 0)
                        },
                    )
                }
            }
            ControlCmd.CloseAir -> MqttCmdSpec(
                serviceCode = "AC_Service",
                commandCode = "CloseAir",
                commandName = "远程关闭空调",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                },
                needPinCheck = false,
            )
            ControlCmd.LockDoor -> MqttCmdSpec(
                serviceCode = "THU_Service",
                commandCode = "DoorLockControl",
                commandName = "远程解闭锁",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                    put("doorLock", 0)
                },
            )
            ControlCmd.UnLockDoor -> MqttCmdSpec(
                serviceCode = "THU_Service",
                commandCode = "DoorLockControl",
                commandName = "远程解闭锁",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                    put("doorLock", 1)
                },
            )
            ControlCmd.CloseWindow -> MqttCmdSpec(
                serviceCode = "BDC_Service",
                commandCode = "CloseWindow",
                commandName = "关闭车窗",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                },
            )
            ControlCmd.OpenWindow, ControlCmd.WindowSlit -> MqttCmdSpec(
                serviceCode = "BDC_Service",
                commandCode = "OpenWindow",
                commandName = "远程打开车窗",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                    put("windowControl", if (request.cmd == ControlCmd.WindowSlit) 2 else 1)
                },
            )
            ControlCmd.RemoteSearchCar, ControlCmd.FlashLight, ControlCmd.Whistle -> MqttCmdSpec(
                serviceCode = "BDC_Service",
                commandCode = "RemoteSearchCar",
                commandName = "远程寻车（闪灯鸣笛）",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                },
                needPinCheck = false,
            )
            ControlCmd.RearDefrostCtl -> MqttCmdSpec(
                serviceCode = "THU_Service",
                commandCode = "RearDefrostCtl",
                commandName = "后除霜远程控制",
                params = buildJsonObject {
                    put("openOrClose", args["openOrClose"]?.toIntOrNull() ?: 1)
                },
            )
            ControlCmd.SeatHeating, ControlCmd.SeatVentilation -> MqttCmdSpec(
                serviceCode = "BDC_Service",
                commandCode = "SeatHeating",
                commandName = "座椅通风加热控制",
                params = buildJsonObject {
                    put("SeatStatus", if (request.cmd == ControlCmd.SeatVentilation) 2 else 1)
                    put("lfSeatStatus", args["lfSeatStatus"]?.toIntOrNull() ?: 0)
                    put("rfSeatStatus", args["rfSeatStatus"]?.toIntOrNull() ?: 0)
                    put("HeatingOrVentilationRunTime", 0)
                    put("cmdOverTime", 180)
                },
            )
            ControlCmd.UnlockChargingGun -> MqttCmdSpec(
                serviceCode = "BMS_Service",
                commandCode = "ControlElectronicLock",
                commandName = "远程控制电子枪",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                },
            )
            ControlCmd.RemotePreWake -> MqttCmdSpec(
                serviceCode = "THU_Service",
                commandCode = "remotePreWakeCtl",
                commandName = "远程预唤醒",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                },
                needPinCheck = false,
            )
            ControlCmd.SetSentryMode -> MqttCmdSpec(
                serviceCode = "ActSenMode",
                commandCode = "Cnr_ActSenMoInfoSet",
                commandName = "主动哨兵模式开关设置",
                params = buildJsonObject {
                    put("cmdOverTime", 180)
                    args["sendSentryModeSwitchSts"]?.toIntOrNull()?.let { put("sendSentryModeSwitchSts", it) }
                    args["sendSentryModeSensitivity"]?.toIntOrNull()?.let { put("sendSentryModeSensitivity", it) }
                },
            )
            else -> null
        }
    }

    private fun mapControlUnitErr(err: Outcome.Err): Outcome<Unit> = when (val mapped = mapControlErr(err)) {
        is Outcome.Ok -> Outcome.Ok(Unit)
        is Outcome.Err -> mapped
    }

    override suspend fun sendRiskSms(session: Session): Outcome<Unit> {
        if (session.token.isBlank() || session.carId.isBlank()) {
            return Outcome.Err("未绑定车辆")
        }
        if (session.mobile.isBlank()) return Outcome.Err("没有手机号，无法发验证码")
        return when (
            val r = client.postForm(
                "/app-third/api/code/sms",
                mapOf(
                    "token" to latestToken(session),
                    "carId" to session.carId,
                    "mobile" to session.mobile,
                ),
            )
        ) {
            is Outcome.Ok -> Outcome.Ok(Unit)
            is Outcome.Err -> r
        }
    }

    override suspend fun verifyRiskSms(session: Session, code: String, type: String): Outcome<Unit> {
        val sms = code.filter(Char::isDigit)
        if (sms.length != 6) return Outcome.Err("请输入 6 位短信验证码")
        val key = client.get(
            "/app-third/api/v2/security/key",
            mapOf("token" to latestToken(session), "carId" to session.carId, "mobile" to session.mobile),
        )
        val pub = when (key) {
            is Outcome.Ok -> unwrapData(key.value).str("publicKey", "pubKey", "data")
                .ifBlank { key.value.str("data") }
            is Outcome.Err -> return key
        }
        if (pub.isBlank()) return Outcome.Err("未拿到控车公钥")
        val device = runCatching { RsaSafe.encrypt(store.deviceId(), pub) }
            .getOrElse { return Outcome.Err("设备号加密失败", it) }
        return when (
            val r = client.postForm(
                "/app-third/api/v4/control/auth",
                mapOf(
                    "token" to latestToken(session),
                    "carId" to session.carId,
                    "verifyCode" to sms,
                    "deviceId" to device,
                    "type" to type,
                ),
            )
        ) {
            is Outcome.Ok -> Outcome.Ok(Unit)
            is Outcome.Err -> r
        }
    }

    private suspend fun sendV4(session: Session, request: ControlRequest, pin: String): Outcome<String> {
        val verify = client.postForm(
            "/app-third/api/control/createPinVerifyCode",
            mapOf("token" to latestToken(session), "carId" to session.carId),
        )
        val verifyCode = when (verify) {
            is Outcome.Ok -> unwrapData(verify.value).str("pinVerifyCode", "verifyCode", "data")
                .ifBlank { verify.value.str("data") }
            is Outcome.Err -> return mapControlErr(verify)
        }
        val key = client.get(
            "/app-third/api/v2/security/key",
            mapOf("token" to latestToken(session), "carId" to session.carId, "mobile" to session.mobile),
        )
        val pub = when (key) {
            is Outcome.Ok -> unwrapData(key.value).str("publicKey", "pubKey", "data")
                .ifBlank { key.value.str("data") }
            is Outcome.Err -> return mapControlErr(key)
        }
        if (pub.isBlank()) return Outcome.Err("未拿到控车公钥")
        val payload = buildJsonObject {
            put("cmd", request.cmd.cloud)
            put("type", request.cmd.cloud)
            put("pin", pin)
            put("deviceId", store.deviceId())
            if (verifyCode.isNotBlank()) put("pinVerifyCode", verifyCode)
            ENCRYPT_KEYS.forEach { k ->
                request.args[k]?.let { put(k, it) }
            }
        }.toString()
        val encrypted = runCatching { RsaSafe.encrypt(payload, pub) }
            .getOrElse { return Outcome.Err("PIN 加密失败", it) }
        val fields = linkedMapOf(
            "s" to encrypted,
            "carId" to session.carId,
            "token" to latestToken(session),
            // 网关要求固定传 "0"
            "isNev" to "0",
        )
        request.args.forEach { (k, v) ->
            if (k !in ENCRYPT_KEYS && k !in LOCAL_ONLY_KEYS) fields.putIfAbsent(k, v)
        }
        return when (val r = client.postForm("/app-third/api/v4/control/execute", fields)) {
            is Outcome.Ok -> Outcome.Ok(taskIdOf(r.value))
            is Outcome.Err -> mapControlErr(r)
        }
    }

    private suspend fun pollResult(session: Session, taskId: String): Outcome<Unit> {
        repeat(40) {
            delay(800)
            val r = client.postForm(
                "/app-third/api/control-result/get-control-result",
                mapOf("token" to latestToken(session), "carId" to session.carId, "id" to taskId),
            )
            val root = (r as? Outcome.Ok)?.value ?: return@repeat
            val data = unwrapDeep(root)
            val handle = data.strAny("handleStatus")
            val msg = data.strAny("handleStatusDesc", "msg", "message", "errorMsg", "resultMsg")
                .ifBlank { root.str("msg", "message") }
            when (handle.lowercase()) {
                "completed", "success", "ok" -> return Outcome.Ok(Unit)
                "runfailure", "failure", "fail", "failed" -> {
                    if (msg.contains("已处于") && msg.contains("目标状态")) return Outcome.Ok(Unit)
                    return Outcome.Err(msg.ifBlank { "车辆拒绝" })
                }
                "runing", "running", "initialized", "init", "" -> Unit
            }
        }
        return Outcome.Err("车辆可能未联网或休眠")
    }

    private fun mapControlErr(err: Outcome.Err): Outcome<String> {
        val code = err.code
        val m = err.message
        return when {
            code == "1004" || code == "1005" ->
                Outcome.Err(SMS_REQUIRED, code = if (code == "1005") "1005" else "1004")
            code == "3" || needsPin(m) -> Outcome.Err(PIN_REQUIRED)
            code == "5" -> Outcome.Err("尚未设置控车 PIN，请先在官方 App 里设置")
            m.contains("短信") -> Outcome.Err(SMS_REQUIRED, code = "1004")
            else -> err
        }
    }

    /** 前一步触发 `TokenRefreshInterceptor` 换票后，后续请求直接拿最新票，避免连续撞 `46000`。 */
    private fun latestToken(session: Session): String =
        store.current()?.takeIf { it.carId == session.carId }?.token?.takeIf(String::isNotBlank)
            ?: session.token

    private fun taskIdOf(root: kotlinx.serialization.json.JsonObject): String {
        val data = unwrapData(root)
        return data.str("taskId", "id", "controlId")
    }

    private fun needsPin(message: String): Boolean {
        val m = message.lowercase()
        return m.contains("pin") ||
            m.contains("鉴权") ||
            m.contains("控车码") ||
            m.contains("密码")
    }

    companion object {
        const val PIN_REQUIRED = "需要控车 PIN"
        const val SMS_REQUIRED = "需要短信验证"

        /**
         * 网关当下不收这条：车端还在跑上一条，或者这条被限频
         * （实测过 "15分钟内已下发与预备唤醒"）。`msg` 是中文原话，直接透传给用户。
         * 这类失败过一会儿再发就好，值得重试；其它错误码不要照抄这个行为。
         */
        const val BUSY_CODE = "4000"
        private val ENCRYPT_KEYS = setOf("wifiPassword", "appId", "random", "timestamp")
        private val LOCAL_ONLY_KEYS = setOf("sts", "lv", "lf", "rf", "v")
    }
}
