package net.neet.zoom.core.auth

import android.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.neet.zoom.core.common.Diag
import net.neet.zoom.core.common.Outcome
import net.neet.zoom.core.model.Session
import net.neet.zoom.core.network.client.IovClient
import net.neet.zoom.core.network.json.IovJson
import net.neet.zoom.core.network.json.asObj
import net.neet.zoom.core.network.json.str
import net.neet.zoom.core.network.json.unwrapData
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 新一代车型（如 EZ-60 激光版 `J90K-26CY2`）的 VDP MQTT 车况通道。
 *
 * 认证全部走动态签发，不依赖任何静态密钥或内置证书：
 * 1. `POST /cm-apigw/vot-connect-conf-center/api/device/getConnConf` 取 Broker 与主题列表
 * 2. `POST /cm-apigw/vot-connect-auth-center/api/auth/getAuthTokenByUserId` 取动态 `authToken`
 * 3. 单向 TLS 连接 Broker，发 `$vdp/<userId>/loginout/req` 握手
 * 4. 发 `$vdp/<did>/properties/get/req` 拉取全量 `car_condition`，并合并持续上报的 `properties/report`
 */
@Singleton
class VdpMqttClient @Inject constructor(
    private val iov: IovClient,
    private val store: SessionStore,
) {
    private val lock = Mutex()
    private val seq = AtomicInteger(100)
    private val stateLock = Any()

    private var mqtt: MqttClient? = null
    private var activeCarId: String = ""
    private var activeUserId: String = ""
    private var activeConfig: ConnConfig? = null
    private var sessionSecretKey: String = ""

    private val mergedParams = LinkedHashMap<String, JsonElement>()
    private var loginWaiter: CompletableDeferred<LoginAck>? = null
    private var conditionWaiter: CompletableDeferred<Unit>? = null
    private val cmdWaiters = LinkedHashMap<String, CompletableDeferred<CmdAck>>()

    private data class ConnConfig(
        val brokerUri: String,
        val loginPub: String,
        val loginSub: String,
        val propGetPub: String,
        val propDid: String,
        val propSubs: List<String>,
        val cmdPub: String,
        val cmdSubs: List<String>,
        val eventDownPub: String,
    )

    private data class LoginAck(
        val ok: Boolean,
        val code: String,
        val msg: String,
        val secretKey: String,
    )

    private data class CmdAck(
        val ok: Boolean,
        val code: String,
        val msg: String,
    )

    /**
     * 通过 VDP MQTT 拉取当前车辆的车况属性字典。
     * 返回的 [JsonObject] 与旧 HTTP `car/data` 的 `data` 字段同结构，可直接交给 `mapCondition`。
     */
    suspend fun fetchCondition(session: Session): Outcome<JsonObject> = lock.withLock {
        if (!session.iovReady) {
            return@withLock Outcome.Err("未绑定车辆")
        }
        val conf = when (val ensured = ensureConnectedLocked(session)) {
            is Outcome.Ok -> ensured.value
            is Outcome.Err -> return@withLock ensured
        }
        val hadCache = synchronized(stateLock) { mergedParams.isNotEmpty() }
        val waiter = CompletableDeferred<Unit>()
        synchronized(stateLock) { conditionWaiter = waiter }

        val sent = publishPropertyGet(conf)
        if (!sent) {
            closeLocked()
            return@withLock Outcome.Err("MQTT 发送车况请求失败")
        }

        val timeoutMs = if (hadCache) 2_500L else 6_000L
        val received = withTimeoutOrNull(timeoutMs) { waiter.await() } != null
        synchronized(stateLock) {
            if (conditionWaiter === waiter) conditionWaiter = null
        }

        val snapshot = synchronized(stateLock) {
            if (mergedParams.isEmpty()) null else JsonObject(LinkedHashMap(mergedParams))
        }
        if (snapshot != null) {
            Diag.i("mqtt", "condition ok fresh=$received fields=${snapshot.size}")
            Outcome.Ok(snapshot)
        } else {
            Diag.w("mqtt", "condition timeout fields=0")
            Outcome.Err("暂未收到车辆实时车况")
        }
    }

    /** 切换车辆或退出登录时主动断开并清掉上一台车的属性缓存。 */
    suspend fun disconnect() = lock.withLock {
        closeLocked()
    }

    /**
     * 通过 VDP MQTT `$vdp/<did>/commands/req` 下发远程控车指令，并等待 `$vdp/<did>/commands/res` 回执。
     * 只在连接与发布阶段持锁，等待车端执行时不阻塞车况拉取。
     */
    suspend fun sendCommand(
        session: Session,
        serviceCode: String,
        commandCode: String,
        commandName: String,
        params: JsonObject,
        awaitAck: Boolean = true,
        timeoutMs: Long = 25_000L,
    ): Outcome<Unit> {
        if (!session.iovReady) return Outcome.Err("未绑定车辆")
        val waiter = CompletableDeferred<CmdAck>()
        val reqId = lock.withLock {
            val conf = when (val ensured = ensureConnectedLocked(session)) {
                is Outcome.Ok -> ensured.value
                is Outcome.Err -> return ensured
            }
            if (conf.cmdPub.isBlank()) {
                return Outcome.Err("当前车辆未配置远程控车通道")
            }
            val client = mqtt ?: return Outcome.Err("车联网通道未连接")
            if (!client.isConnected) return Outcome.Err("车联网通道已断开")
            val key = synchronized(stateLock) { sessionSecretKey }
            if (key.isBlank()) return Outcome.Err("车联网会话密钥无效")
            val now = System.currentTimeMillis()
            val id = "${conf.propDid}_${now}${nextSeq()}"
            val sersPlain = buildJsonArray {
                add(
                    buildJsonObject {
                        put("command_code", commandCode)
                        put("command_name", commandName)
                        put("order", 0)
                        put("params", params)
                        put("service_code", serviceCode)
                    },
                )
            }.toString()
            val encrypted = runCatching { encryptSers(sersPlain, key, id) }.getOrElse { t ->
                Diag.w("mqtt", "encrypt cmd fail ${t.javaClass.simpleName}")
                return Outcome.Err("控车指令加密失败")
            }
            val payload = buildJsonObject {
                put("did", conf.propDid)
                put("dt", now)
                put("e", 1)
                put("mt", "commands")
                put("r", id)
                put("sers", encrypted)
                put("tf", 0)
                put("v", "1.0.0")
                put("z", "gzip")
            }.toString()
            if (awaitAck) {
                synchronized(stateLock) { cmdWaiters[id] = waiter }
            }
            val sent = publishRaw(client, conf.cmdPub, payload)
            if (!sent) {
                synchronized(stateLock) { cmdWaiters.remove(id) }
                closeLocked()
                return Outcome.Err("发送控车指令失败")
            }
            Diag.i("mqtt", "cmd pub $serviceCode/$commandCode r=$id")
            id
        }
        if (!awaitAck) return Outcome.Ok(Unit)
        val ack = try {
            withTimeoutOrNull(timeoutMs) { waiter.await() }
        } finally {
            synchronized(stateLock) { cmdWaiters.remove(reqId) }
        }
        return when {
            ack == null -> {
                Diag.w("mqtt", "cmd timeout $serviceCode/$commandCode")
                Outcome.Err("车辆响应超时，请稍后再试")
            }
            ack.ok -> Outcome.Ok(Unit)
            else -> Outcome.Err(ack.msg.ifBlank { "车辆拒绝执行（${ack.code}）" }, code = ack.code)
        }
    }

    /** 触发车端主动刷新上报车况（`$vdp/<did>/events/down` `PropertyLoadEvent`）。 */
    suspend fun requestPropertyReload(session: Session): Outcome<Unit> = lock.withLock {
        if (!session.iovReady) return@withLock Outcome.Err("未绑定车辆")
        val conf = when (val ensured = ensureConnectedLocked(session)) {
            is Outcome.Ok -> ensured.value
            is Outcome.Err -> return@withLock ensured
        }
        if (conf.eventDownPub.isBlank()) return@withLock Outcome.Ok(Unit)
        val client = mqtt ?: return@withLock Outcome.Err("车联网通道未连接")
        if (!client.isConnected) return@withLock Outcome.Err("车联网通道已断开")
        val key = synchronized(stateLock) { sessionSecretKey }
        if (key.isBlank()) return@withLock Outcome.Err("车联网会话密钥无效")
        val now = System.currentTimeMillis()
        val id = "${conf.propDid}_${now}${nextSeq()}"
        val sersPlain = buildJsonArray {
            add(
                buildJsonObject {
                    put("event_code", "PropertyLoadEvent")
                    put("params", buildJsonObject {})
                    put("service_code", "common_service")
                },
            )
        }.toString()
        val encrypted = runCatching { encryptSers(sersPlain, key, id) }.getOrElse {
            return@withLock Outcome.Err("事件报文加密失败")
        }
        val payload = buildJsonObject {
            put("did", conf.propDid)
            put("dt", now)
            put("e", 1)
            put("mt", "events")
            put("r", id)
            put("sers", encrypted)
            put("tf", 1)
            put("v", "1.0.0")
            put("z", "gzip")
        }.toString()
        if (publishRaw(client, conf.eventDownPub, payload)) {
            Diag.i("mqtt", "event pub PropertyLoadEvent")
            Outcome.Ok(Unit)
        } else {
            Outcome.Err("刷新车况通知发送失败")
        }
    }

    private suspend fun ensureConnectedLocked(session: Session): Outcome<ConnConfig> {
        val current = mqtt
        val existingConf = activeConfig
        if (current != null &&
            current.isConnected &&
            existingConf != null &&
            activeCarId == session.carId &&
            activeUserId == session.iovUserId
        ) {
            return Outcome.Ok(existingConf)
        }
        closeLocked()

        val conf = when (val r = fetchConnConf(session)) {
            is Outcome.Ok -> r.value
            is Outcome.Err -> return r
        }
        val authToken = when (val r = fetchAuthToken(session)) {
            is Outcome.Ok -> r.value
            is Outcome.Err -> return r
        }

        val clientId = "${session.iovUserId}_${store.deviceId()}_phoneCtrl"
        val userName = session.iovUserId
        val connected = connectMqttCancellable(conf, clientId, userName, authToken)
        val client = connected.getOrElse { t ->
            Diag.w("mqtt", "connect failed ${t.javaClass.simpleName}: ${t.message}")
            return Outcome.Err("连接车联网通道失败")
        }
        mqtt = client
        activeCarId = session.carId
        activeUserId = session.iovUserId
        activeConfig = conf
        Diag.i("mqtt", "connected broker=${conf.brokerUri} subs=${conf.propSubs.size}")

        val ackWaiter = CompletableDeferred<LoginAck>()
        synchronized(stateLock) { loginWaiter = ackWaiter }
        val loginSent = publishLogin(client, session.iovUserId, conf.loginPub)
        if (!loginSent) {
            closeLocked()
            return Outcome.Err("车联网通道握手失败")
        }
        val ack = withTimeoutOrNull(4_500L) { ackWaiter.await() }
        synchronized(stateLock) {
            if (loginWaiter === ackWaiter) loginWaiter = null
        }
        if (ack == null) {
            Diag.w("mqtt", "loginout timeout")
            closeLocked()
            return Outcome.Err("车联网通道握手超时")
        } else if (!ack.ok || ack.secretKey.isBlank()) {
            Diag.w("mqtt", "loginout err code=${ack.code} hasKey=${ack.secretKey.isNotBlank()} msg=${ack.msg}")
            closeLocked()
            return Outcome.Err(ack.msg.ifBlank { "车联网通道鉴权失败" })
        } else {
            synchronized(stateLock) { sessionSecretKey = ack.secretKey }
            Diag.i("mqtt", "loginout ok code=${ack.code}")
        }
        return Outcome.Ok(conf)
    }

    /**
     * Paho 同步 `connect()` / `subscribe()` 不响应协程取消；外部超时（如小组件快发）取消时，
     * 必须立即强制断链并解除协程挂起，避免死攥着 `VdpMqttClient.lock` 和 `VehicleController.mutex`。
     */
    private suspend fun connectMqttCancellable(
        conf: ConnConfig,
        clientId: String,
        userName: String,
        authToken: String,
    ): Result<MqttClient> = suspendCancellableCoroutine { cont ->
        val holder = AtomicReference<MqttClient?>(null)
        val executor = Executors.newSingleThreadExecutor()
        val future = executor.submit {
            val result = runCatching {
                val c = MqttClient(conf.brokerUri, clientId, MemoryPersistence()).apply {
                    timeToWait = 8_000L
                }
                holder.set(c)
                if (!cont.isActive) {
                    runCatching { c.close(true) }
                    error("cancelled")
                }
                c.setCallback(callback)
                val opts = MqttConnectOptions().apply {
                    isCleanSession = false
                    connectionTimeout = 8
                    keepAliveInterval = 45
                    isAutomaticReconnect = false
                    this.userName = userName
                    password = authToken.toCharArray()
                }
                c.connect(opts)
                if (!cont.isActive) {
                    runCatching { c.disconnectForcibly(0, 0, false) }
                    runCatching { c.close(true) }
                    error("cancelled")
                }
                val topics = buildList {
                    add(conf.loginSub)
                    addAll(conf.propSubs)
                    addAll(conf.cmdSubs)
                }.distinct()
                val qos = IntArray(topics.size) { 1 }
                c.subscribe(topics.toTypedArray(), qos)
                c
            }
            if (cont.isActive) {
                cont.resume(result)
            } else {
                result.getOrNull()?.let { c ->
                    runCatching { c.disconnectForcibly(0, 0, false) }
                    runCatching { c.close(true) }
                }
            }
            executor.shutdown()
        }
        cont.invokeOnCancellation {
            future.cancel(true)
            val c = holder.get()
            if (c != null) {
                Thread {
                    runCatching { c.disconnectForcibly(0, 0, false) }
                    runCatching { c.close(true) }
                }.start()
            }
            executor.shutdownNow()
        }
    }

    private suspend fun fetchConnConf(session: Session): Outcome<ConnConfig> {
        val now = System.currentTimeMillis()
        val token = latestToken(session)
        val body = buildJsonObject {
            put("token", token)
            put("userId", session.iovUserId)
            put("deviceId", session.iovUserId)
            put("deviceType", 1)
            put("confTimestamp", 0)
            put("deviceTimestamp", now.toString())
            put("carId", session.carId)
        }.toString()
        val r = iov.postJson(
            "/cm-apigw/vot-connect-conf-center/api/device/getConnConf",
            body,
            headers = mapOf("X-VCS-User-Token" to token),
        )
        val root = when (r) {
            is Outcome.Ok -> r.value
            is Outcome.Err -> return r
        }
        val data = unwrapData(root)
        val infos = data["mqttConnectionInfos"] as? JsonArray
            ?: return Outcome.Err("未获取到 MQTT 连接配置")
        val first = infos.firstOrNull()?.asObj()
            ?: return Outcome.Err("MQTT 连接配置为空")
        val cluster = (first["clusterInfos"] as? JsonArray)?.firstOrNull()?.asObj()
            ?: return Outcome.Err("MQTT 节点信息为空")
        val brokerUrl = cluster.str("brokerUrl").trim().trimEnd('/')
        val brokerPort = cluster.str("brokerPort").trim()
        if (brokerUrl.isBlank() || brokerPort.isBlank()) {
            return Outcome.Err("MQTT 地址无效")
        }
        val topicInfos = first["topicInfos"] as? JsonArray
            ?: return Outcome.Err("MQTT 主题配置为空")

        var loginPub = ""
        var loginSub = ""
        val propPubs = mutableListOf<String>()
        val propSubs = mutableListOf<String>()
        val cmdPubs = mutableListOf<String>()
        val cmdSubs = mutableListOf<String>()
        val eventDownPubs = mutableListOf<String>()

        topicInfos.forEach { el ->
            val o = el.asObj() ?: return@forEach
            val type = o.str("msgType")
            val pubs = (o["pubTopics"] as? JsonArray).orEmpty().mapNotNull { it.asStringOrNull() }
            val subs = (o["subTopics"] as? JsonArray).orEmpty().mapNotNull { it.asStringOrNull() }
            when (type) {
                "loginout" -> {
                    if (loginPub.isBlank()) loginPub = pubs.firstOrNull().orEmpty()
                    if (loginSub.isBlank()) loginSub = subs.firstOrNull().orEmpty()
                }
                "properties" -> {
                    propPubs += pubs.filter { it.endsWith("/properties/get/req") }
                    propSubs += subs.filter {
                        it.endsWith("/properties/get/res") || it.endsWith("/properties/report")
                    }
                }
                "commands" -> {
                    cmdPubs += pubs.filter { it.endsWith("/commands/req") }
                    cmdSubs += subs.filter { it.endsWith("/commands/res") }
                }
                "events" -> {
                    eventDownPubs += pubs.filter { it.endsWith("/events/down") }
                }
            }
        }
        if (loginPub.isBlank()) loginPub = "\$vdp/${session.iovUserId}/loginout/req"
        if (loginSub.isBlank()) loginSub = "\$vdp/${session.iovUserId}/loginout/res"

        val chosenPub = propPubs.firstOrNull { didOf(it).startsWith("2000") }
            ?: propPubs.firstOrNull { didOf(it).startsWith("4000") }
            ?: propPubs.firstOrNull()
            ?: return Outcome.Err("未找到车辆属性主题")
        val did = didOf(chosenPub)
        if (did.isBlank()) return Outcome.Err("车辆设备号为空")
        val chosenCmdPub = cmdPubs.firstOrNull { didOf(it) == did }
            ?: cmdPubs.firstOrNull { didOf(it).startsWith("2000") }
            ?: cmdPubs.firstOrNull()
            ?: "\$vdp/$did/commands/req"
        val chosenEventDown = eventDownPubs.firstOrNull { didOf(it) == did }
            ?: eventDownPubs.firstOrNull { didOf(it).startsWith("2000") }
            ?: eventDownPubs.firstOrNull()
            ?: "\$vdp/$did/events/down"

        return Outcome.Ok(
            ConnConfig(
                brokerUri = "$brokerUrl:$brokerPort",
                loginPub = loginPub,
                loginSub = loginSub,
                propGetPub = chosenPub,
                propDid = did,
                propSubs = propSubs.distinct(),
                cmdPub = chosenCmdPub,
                cmdSubs = cmdSubs.distinct().ifEmpty { listOf("\$vdp/$did/commands/res") },
                eventDownPub = chosenEventDown,
            ),
        )
    }

    private suspend fun fetchAuthToken(session: Session): Outcome<String> {
        val token = latestToken(session)
        val body = buildJsonObject {
            put("token", token)
            put("userId", session.iovUserId)
        }.toString()
        val r = iov.postJson(
            "/cm-apigw/vot-connect-auth-center/api/auth/getAuthTokenByUserId",
            body,
            headers = mapOf("X-VCS-User-Token" to token),
        )
        return when (r) {
            is Outcome.Ok -> {
                val auth = unwrapData(r.value).str("authToken", "token")
                if (auth.isBlank()) Outcome.Err("未获取到 MQTT 鉴权票") else Outcome.Ok(auth)
            }
            is Outcome.Err -> r
        }
    }

    private fun latestToken(session: Session): String =
        store.current()?.takeIf { it.carId == session.carId }?.token?.takeIf(String::isNotBlank)
            ?: session.token

    private suspend fun publishLogin(client: MqttClient, userId: String, topic: String): Boolean {
        val now = System.currentTimeMillis()
        val reqId = "${userId}_${now}${nextSeq()}"
        val payload = buildJsonObject {
            put("did", userId)
            put("r", reqId)
            put("v", "v1.0.0")
            put("mt", "loginout")
            put("z", "unzip")
            put("a", 0)
            put("e", 0)
            put("tf", 0)
            put("dt", now)
            put(
                "sers",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("service_code", "login")
                            put(
                                "params",
                                buildJsonObject {
                                    put("encryptEnable", 1)
                                    put("zipType", "gzip")
                                    put("ts", now)
                                },
                            )
                        },
                    )
                },
            )
        }.toString()
        return publishRaw(client, topic, payload)
    }

    private suspend fun publishPropertyGet(conf: ConnConfig): Boolean {
        val client = mqtt ?: return false
        if (!client.isConnected) return false
        val key = synchronized(stateLock) { sessionSecretKey }
        if (key.isBlank()) return false
        val now = System.currentTimeMillis()
        val reqId = "${conf.propDid}_${now}${nextSeq()}"
        val sersPlain = buildJsonArray {
            add(
                buildJsonObject {
                    put("params", buildJsonObject {})
                    put("service_code", "car_condition")
                },
            )
        }.toString()
        val encrypted = runCatching { encryptSers(sersPlain, key, reqId) }.getOrElse { t ->
            Diag.w("mqtt", "encrypt sers fail ${t.javaClass.simpleName}")
            return false
        }
        val payload = buildJsonObject {
            put("did", conf.propDid)
            put("dt", now)
            put("e", 1)
            put("mt", "properties")
            put("r", reqId)
            put("sers", encrypted)
            put("tf", 0)
            put("v", "1.0.0")
            put("z", "gzip")
        }.toString()
        return publishRaw(client, conf.propGetPub, payload)
    }

    private suspend fun publishRaw(client: MqttClient, topic: String, json: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val msg = MqttMessage(json.toByteArray(Charsets.UTF_8)).apply {
                    qos = 0
                    isRetained = false
                }
                client.publish(topic, msg)
                true
            }.getOrElse { t ->
                Diag.w("mqtt", "publish fail ${t.javaClass.simpleName}")
                false
            }
        }

    private val callback = object : MqttCallback {
        override fun connectionLost(cause: Throwable?) {
            Diag.w("mqtt", "connection lost ${cause?.javaClass?.simpleName.orEmpty()}")
        }

        override fun messageArrived(topic: String?, message: MqttMessage?) {
            val t = topic.orEmpty()
            val text = message?.payload?.toString(Charsets.UTF_8).orEmpty()
            if (text.isBlank()) return
            val root = runCatching { IovJson.parseToJsonElement(text).asObj() }.getOrNull() ?: return
            when {
                t.endsWith("/loginout/res") -> handleLoginRes(root)
                t.endsWith("/properties/get/res") || t.endsWith("/properties/report") -> handlePropertyMessage(t, root)
                t.endsWith("/commands/res") -> handleCommandRes(root)
            }
        }

        override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
    }

    private fun handleLoginRes(root: JsonObject) {
        val rs = (root["rs"] as? JsonArray)?.firstOrNull()?.asObj()
        val code = rs?.str("code").orEmpty()
        val ok = rs?.get("success")?.toString() == "true" || code == "000000" || code == "0"
        val msg = rs?.str("msg").orEmpty()
        val key = rs?.get("data")?.asObj()?.str("secretKey").orEmpty()
            .ifBlank { rs?.get("params")?.asObj()?.str("secretKey").orEmpty() }
        synchronized(stateLock) {
            loginWaiter?.complete(LoginAck(ok = ok, code = code, msg = msg, secretKey = key))
        }
    }

    private fun handlePropertyMessage(topic: String, root: JsonObject) {
        val kind = if (topic.endsWith("/report")) "report" else "get/res"
        val fromRs = decodeArrayField(root, "rs")
        val fromSers = decodeArrayField(root, "sers")
        val items = buildList {
            if (fromRs != null) addAll(fromRs)
            if (fromSers != null) addAll(fromSers)
        }
        if (items.isEmpty()) {
            Diag.w(
                "mqtt",
                "prop $kind empty e=${root.str("e")} z=${root.str("z")} rsType=${root["rs"]?.javaClass?.simpleName} sersType=${root["sers"]?.javaClass?.simpleName}",
            )
            return
        }
        var updated = 0
        synchronized(stateLock) {
            items.forEach { el ->
                val item = el.asObj() ?: return@forEach
                val sc = item.str("service_code")
                if (sc.isNotBlank() && sc != "car_condition") return@forEach
                val params = item["params"]?.asObj() ?: item["data"]?.asObj() ?: return@forEach
                params.forEach { (k, v) ->
                    if (v !is JsonNull) {
                        mergedParams[k] = v
                        updated++
                    }
                }
            }
            if (updated > 0) {
                conditionWaiter?.complete(Unit)
            }
        }
        if (updated > 0) {
            Diag.i("mqtt", "prop $kind merged=$updated total=${synchronized(stateLock) { mergedParams.size }}")
        }
    }

    private fun handleCommandRes(root: JsonObject) {
        val outerReqId = root.str("r")
        val rs = decodeArrayField(root, "rs") ?: return
        rs.forEach { el ->
            val item = el.asObj() ?: return@forEach
            val reqId = item.str("service_req_id").ifBlank { outerReqId }
            val code = item.str("code")
            val msg = item.str("msg")
            val ok = item["success"]?.toString() == "true" || code == "200" || code == "0" || code == "000000"
            Diag.i("mqtt", "cmd res ${item.str("service_code")}/${item.str("command_code")} code=$code ok=$ok msg=$msg")
            val waiter = synchronized(stateLock) {
                cmdWaiters.remove(reqId) ?: cmdWaiters.remove(outerReqId)
            }
            waiter?.complete(CmdAck(ok = ok, code = code, msg = msg))
        }
    }

    private fun decodeArrayField(root: JsonObject, field: String): JsonArray? {
        val el = root[field] ?: return null
        if (el is JsonArray) return el
        val raw = (el as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: return null
        val encrypted = root.str("e") == "1"
        val gzipped = root.str("z").equals("gzip", ignoreCase = true)
        val reqId = root.str("r")
        val key = synchronized(stateLock) { sessionSecretKey }
        val text = runCatching {
            val plainBytes = if (encrypted) {
                if (key.isBlank() || reqId.isBlank()) return null
                decryptAesCbc(Base64.decode(raw, Base64.DEFAULT), key, reqId)
            } else {
                raw.toByteArray(Charsets.UTF_8)
            }
            val finalBytes = if (gzipped) gunzipFlexible(plainBytes) else plainBytes
            finalBytes.toString(Charsets.UTF_8)
        }.getOrElse { t ->
            Diag.w("mqtt", "decrypt $field fail ${t.javaClass.simpleName}")
            return null
        }
        return runCatching { IovJson.parseToJsonElement(text) as? JsonArray }.getOrNull()
    }

    private fun encryptSers(plainJson: String, secretKey: String, reqId: String): String {
        val gz = gzip(plainJson.toByteArray(Charsets.UTF_8))
        val gzB64 = Base64.encodeToString(gz, Base64.CRLF).toByteArray(Charsets.UTF_8)
        val cipherBytes = encryptAesCbc(gzB64, secretKey, reqId)
        return Base64.encodeToString(cipherBytes, Base64.CRLF)
    }

    private fun encryptAesCbc(plain: ByteArray, secretKey: String, reqId: String): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val keySpec = SecretKeySpec(secretKey.toByteArray(Charsets.UTF_8), "AES")
        val ivSpec = IvParameterSpec(md5(reqId))
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
        return cipher.doFinal(plain)
    }

    private fun decryptAesCbc(cipherBytes: ByteArray, secretKey: String, reqId: String): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val keySpec = SecretKeySpec(secretKey.toByteArray(Charsets.UTF_8), "AES")
        val ivSpec = IvParameterSpec(md5(reqId))
        cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
        return cipher.doFinal(cipherBytes)
    }

    private fun md5(input: String): ByteArray =
        MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))

    private fun gzip(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    private fun gunzipFlexible(data: ByteArray): ByteArray {
        val raw = if (data.size >= 2 && data[0] == 0x1f.toByte() && data[1] == 0x8b.toByte()) {
            data
        } else {
            Base64.decode(data, Base64.DEFAULT)
        }
        return GZIPInputStream(ByteArrayInputStream(raw)).use { it.readBytes() }
    }

    private suspend fun closeLocked() {
        val c = mqtt
        mqtt = null
        activeCarId = ""
        activeUserId = ""
        activeConfig = null
        synchronized(stateLock) {
            sessionSecretKey = ""
            mergedParams.clear()
            loginWaiter?.cancel()
            loginWaiter = null
            conditionWaiter?.cancel()
            conditionWaiter = null
            cmdWaiters.values.forEach { it.cancel() }
            cmdWaiters.clear()
        }
        if (c != null) {
            withContext(Dispatchers.IO) {
                runCatching { if (c.isConnected) c.disconnectForcibly(500, 500) }
                runCatching { c.close(true) }
            }
        }
    }

    private fun didOf(topic: String): String {
        val parts = topic.split("/")
        return if (parts.size >= 3 && parts[0] == "\$vdp") parts[1] else ""
    }

    private fun nextSeq(): Int = seq.updateAndGet { if (it >= 999) 100 else it + 1 }

    private fun JsonElement.asStringOrNull(): String? =
        (this as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
}
