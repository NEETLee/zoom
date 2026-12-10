package net.neet.zoom.core.blekey

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import net.neet.zoom.core.auth.SessionStore
import net.neet.zoom.core.common.Diag
import net.neet.zoom.core.common.Outcome
import net.neet.zoom.core.common.friendlyMessage
import net.neet.zoom.core.model.ControlCmd
import net.neet.zoom.core.network.client.IovClient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import net.neet.zoom.core.network.json.asObj
import net.neet.zoom.core.network.json.dataText
import net.neet.zoom.core.network.json.deepStr
import net.neet.zoom.core.network.json.str
import net.neet.zoom.core.network.json.unwrapData

enum class BleLinkState { Idle, Scanning, Nearby, Connected, Unavailable }

/** 数字钥匙服务使用的 appId，与 IOV 的 `2c918082…` 不同。 */
private const val DK_APP_ID = "com.cma.yuemaxk"

val BleLinkState.nearCar: Boolean
    get() = this == BleLinkState.Nearby || this == BleLinkState.Connected

interface BleKeyGateway {
    val state: StateFlow<BleLinkState>
    val keyReady: StateFlow<Boolean>
    val keyMac: StateFlow<String>
    /**
     * 这条指令该不该先尝试蓝牙。有钥匙、有 RKE 码、额度还在、蓝牙没关即可。
     * **不**要求此刻已经鉴权——走远再回来通道往往是 Idle/Nearby，人已经站在车边了，
     * 还要等 20 秒 probe 才放行的话，点解锁会直接云端要 PIN。
     * 真正连不上由 [sendRke] 失败再回落。
     */
    fun canHandle(cmd: ControlCmd): Boolean
    fun syncFromSession()

    /**
     * 还剩多少次离线控车。为 0 时 [canHandle] 一律为假、控车只能走云端，
     * 界面得能说出这个原因，不然用户只看到「站在车边解锁却要输 PIN」。
     */
    val offlineLeft: StateFlow<Int>

    /**
     * 蓝牙通道整体可用：已鉴权，且离线额度没耗尽。**不含**「这条指令有没有 RKE 码」。
     *
     * 界面要用它把长按降级成单击（见 `ControlCmd.confirmVia`），所以必须是可观察的：
     * [canHandle] 是个瞬时快照，Compose 不会因为它变了而重组。
     */
    val rkeReady: StateFlow<Boolean>

    /** 手机确认联网了一次，把数字钥匙的离线额度加满。 */
    fun markOnline()

    suspend fun downloadKey(): Outcome<String>
    suspend fun connect(): Outcome<Unit>
    suspend fun probeNearby()
    fun disconnect()
    suspend fun sendRke(cmd: ControlCmd, scanTimeoutMs: Long = DEFAULT_SCAN_URGENT_MS): Result<Unit>

    companion object {
        const val DEFAULT_SCAN_URGENT_MS = 8_000L
    }
}

/** BLE 32 位 RKE 控车码，与云端 cmd 字符串独立。 */
private val RKE_CODES: Map<String, Long> = mapOf(
    "unlockCar" to 16908544L,
    "lockCar" to 16908800L,
    "openTrunk" to 16843008L,
    "closeTrunk" to 16843264L,
    "downWindow" to 16974848L,
    "raiseWindow" to 16974592L,
    "searchCar" to 17039616L,
    "openTail" to 17236224L,
    "closeTail" to 17236480L,
    "startEngine" to 17105152L,
    "stopEngine" to 17105408L,
)

/**
 * 云端：register → get-share-record → download-share-key，落盘 MAC 和加密钥匙材料。
 * 近车后按 MAC 扫描 → GATT 鉴权，**只有安全通道建好**才标 Connected，否则锁车继续走云端。
 */
@Singleton
class AndroidBleKeyGateway @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: IovClient,
    private val sessions: SessionStore,
    private val store: BleKeyStore,
    private val link: BleKeyLink,
) : BleKeyGateway {
    private val _state = MutableStateFlow(BleLinkState.Idle)
    override val state: StateFlow<BleLinkState> = _state.asStateFlow()

    private val _keyMac = MutableStateFlow(store.mac(sessions.current()?.carId.orEmpty()))
    override val keyMac: StateFlow<String> = _keyMac.asStateFlow()

    private val _keyReady = MutableStateFlow(_keyMac.value.isNotBlank())
    override val keyReady: StateFlow<Boolean> = _keyReady.asStateFlow()

    private val _offlineLeft = MutableStateFlow(store.offlineCount())
    override val offlineLeft: StateFlow<Int> = _offlineLeft.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val io = Mutex()

    @Volatile
    private var lastAutoProbeAt = 0L

    @Volatile
    private var lastBackgroundProbeAt = 0L

    override val rkeReady: StateFlow<Boolean> =
        combine(_state, link.ready, _offlineLeft) { s, ready, left ->
            s == BleLinkState.Connected && ready && left > 0
        }.stateIn(scope, SharingStarted.Eagerly, false)

    init {
        // GATT 掉线只会把 link.ready 打成 false，[_state] 还停在 Connected——
        // 只有 probeNearby / handshake / disconnect 会动它，而 probe 20 秒才跑一轮。
        // 那段时间里首页写着「近车已连接 · 锁车走数字钥匙」，
        // 解锁却因为旧的 canHandle 看 link.ready 而悄悄走云端去要 PIN。两边必须同步。
        scope.launch {
            combine(_state, link.ready, _offlineLeft) { s, ready, left ->
                "state=$s ready=$ready offline=$left"
            }.collect { Diag.i("ble", it) }
        }
        scope.launch {
            link.ready.collect { ready ->
                if (!ready && _state.value == BleLinkState.Connected) {
                    // 降到 Nearby 而不是 Idle：车还在附近，只是安全通道断了。
                    _state.value = BleLinkState.Nearby
                    // 别干等到下一轮 20s：人还在车边能秒回；人已走远则扫描失败落到 Idle。
                    scheduleReprobe()
                }
            }
        }
    }

    private fun scheduleReprobe() {
        val now = System.currentTimeMillis()
        if (now - lastAutoProbeAt < REPROBE_GAP_MS) return
        lastAutoProbeAt = now
        scope.launch {
            delay(REPROBE_SETTLE_MS)
            if (!link.ready.value && _keyMac.value.isNotBlank()) {
                probeNearby()
            }
        }
    }

    /**
     * 离线控车计数器统计的是**离线**次数，手机一联网即重置。
     *
     * 之前只在 [downloadKey] 真正下载成功那一条路径上重置，可那个方法有缓存短路：
     * 钥匙下过一次之后就永远直接返回，`resetOffline` 再也不会执行。
     * 于是「离线 50 次」变成了「这把钥匙一辈子只能蓝牙控车 50 次」，
     * 用满之后 [sendRke] 每次都失败回落云端，站在车边解锁反而要输 PIN，
     * 而且计数落在盘上，重启 App 也好不了。
     */
    override fun markOnline() {
        if (store.refillOffline()) _offlineLeft.value = store.offlineCount()
    }

    override suspend fun downloadKey(): Outcome<String> {
        val session = sessions.current() ?: return Outcome.Err("未登录")
        if (!session.iovReady) {
            return Outcome.Err("未绑定车辆，无法下载数字钥匙")
        }
        // DK 全程只认 IOV userId（get-detail-by-vin.data.userId）。
        val userId = session.iovUserId
        // 旧版只落了 MAC 没落 cardInfoEnc/dkeyEnc，那种缓存鉴权必失败，得重新下。
        store.mac(session.carId)
            .takeIf { it.isNotBlank() && store.hasKeyMaterial(session.carId) }
            ?.let {
                remember(it)
                return Outcome.Ok(it)
            }
        return runCatching {
            DkCrypto.ensureKey(context)
            val serverKey = serverPublicKey(session.token, session.carId)
            var publicKeyId = registerOrReuse(session.token, userId, serverKey)
            val recordId = shareRecordId(session.token, userId, session.carId, serverKey)
                ?: error("云端没有可下载的数字钥匙记录")
            val shareArgs = {
                mapOf(
                    "userId" to userId,
                    "publicKeyId" to publicKeyId,
                    "recordId" to recordId,
                    "protocolType" to "1",
                )
            }
            val downloaded = try {
                postDk("/app-third/api/dk/key/download-share-key", session.token, serverKey, shareArgs())
            } catch (t: Throwable) {
                if (!isSignError(t)) throw t
                store.clearPublicKeyId(userId)
                publicKeyId = registerOrReuse(session.token, userId, serverKey)
                postDk(
                    "/app-third/api/dk/key/download-share-key",
                    session.token,
                    serverKey,
                    mapOf(
                        "userId" to userId,
                        "publicKeyId" to publicKeyId,
                        "recordId" to recordId,
                        "protocolType" to "1",
                    ),
                )
            }
            val data = unwrapData(downloaded)
            val mac = data.str("bleMac", "mac", "macAddress", "bluetoothMac")
                .ifBlank { data.deepStr("bleMac", "mac", "macAddress") }
            if (mac.isBlank()) error("下载成功但未返回蓝牙 MAC")
            store.saveDownload(session.carId, mac, data.str("keyId"), data.str("cardInfoEnc"), data.str("dkeyEnc"))
            store.resetOffline()
            _offlineLeft.value = store.offlineCount()
            remember(mac)
            mac
        }.fold(
            onSuccess = { Outcome.Ok(it) },
            onFailure = { Outcome.Err(friendlyMessage(it, fallback = "数字钥匙下载失败"), it) },
        )
    }

    override suspend fun connect(): Outcome<Unit> {
        val mac = when (val d = downloadKey()) {
            is Outcome.Ok -> d.value
            is Outcome.Err -> return d
        }
        return io.withLock {
            ensureLinkedLocked(mac, urgent = true)?.let { Outcome.Err(it) } ?: Outcome.Ok(Unit)
        }
    }

    override suspend fun probeNearby() {
        io.withLock {
            val now = System.currentTimeMillis()
            val sinceLast = now - lastBackgroundProbeAt
            if (sinceLast < PROBE_DEBOUNCE_MS) {
                Diag.i("ble", "probe skip duplicate gap=${sinceLast}ms")
                return@withLock
            }
            lastBackgroundProbeAt = now
            probeLocked()
        }
    }

    private suspend fun probeLocked() {
        if (link.connectedTo(_keyMac.value)) {
            _state.value = BleLinkState.Connected
            return
        }
        val mac = _keyMac.value.ifBlank {
            when (val d = downloadKey()) {
                is Outcome.Ok -> d.value
                is Outcome.Err -> {
                    if (_state.value != BleLinkState.Unavailable) _state.value = BleLinkState.Idle
                    return
                }
            }
        }
        if (scanForCar(mac, urgent = false) != null) return
        // 扫到了就顺手把安全通道建起来。之前只标 Nearby 就收手，
        // 所以上车了 zoom 也一直在走云端远控，车端根本没见过钥匙。
        handshake(mac)
    }

    /** 返回 null 表示已鉴权，否则是失败原因。 */
    private suspend fun handshake(mac: String): String? {
        if (link.connectedTo(mac)) {
            _state.value = BleLinkState.Connected
            return null
        }
        val material = keyMaterial() ?: run {
            // 材料坏了只能重新下，留着只会次次鉴权失败。
            sessions.current()?.carId?.let(store::clearDownload)
            return "钥匙材料解密失败，请重新下载数字钥匙"
        }
        val result = link.connect(mac, material)
        _state.value = if (result.isSuccess) BleLinkState.Connected else BleLinkState.Nearby
        if (result.isSuccess) Diag.i("ble", "handshake ok")
        else Diag.w("ble", "handshake fail ${result.exceptionOrNull()?.message}")
        return if (result.isSuccess) null else friendlyMessage(
            result.exceptionOrNull()?.message.orEmpty(),
            result.exceptionOrNull(),
            fallback = "蓝牙钥匙鉴权失败",
        )
    }

    private fun keyMaterial(): DkKeyMaterial? {
        val carId = sessions.current()?.carId.orEmpty()
        if (carId.isBlank()) return null
        val cardInfo = DkCrypto.decryptKeyMaterial(store.cardInfoEnc(carId)) ?: return null
        val dKey = DkCrypto.decryptKeyMaterial(store.dkeyEnc(carId)) ?: return null
        if (cardInfo.size < 16 || dKey.size != 16) return null
        return DkKeyMaterial(
            // cardSEID 与 dk/key/register 注册时使用的 deviceId 保持一致。
            cardSeidHex = dkDeviceId(),
            cardId = cardInfo.copyOfRange(0, 16),
            cardInfo = cardInfo,
            dKey = dKey,
        )
    }

    override fun disconnect() {
        link.close()
        _state.value = BleLinkState.Idle
    }

    /**
     * 通道选择看「能不能尝试」，长按降级仍看 [rkeReady]（必须已经鉴权）。
     * 两处故意分开：走远再回来点解锁，通道该先扫再连，不能因为还没连上就改走云端要 PIN。
     */
    override fun canHandle(cmd: ControlCmd): Boolean =
        rkeCode(cmd) != null &&
            _keyReady.value &&
            _offlineLeft.value > 0 &&
            _state.value != BleLinkState.Unavailable

    override fun syncFromSession() {
        remember(store.mac(sessions.current()?.carId.orEmpty()))
    }

    override suspend fun sendRke(cmd: ControlCmd, scanTimeoutMs: Long): Result<Unit> {
        val code = rkeCode(cmd)
            ?: return Result.failure(IllegalStateException("${cmd.label}没有对应的蓝牙指令"))
        if (store.offlineCount() <= 0) {
            return Result.failure(IllegalStateException("蓝牙钥匙超过离线使用次数，请将手机联网后再使用"))
        }
        return io.withLock {
            Diag.i("ble", "rke ${cmd.cloud} start state=${_state.value} ready=${link.ready.value} scanTimeout=${scanTimeoutMs}ms")
            val first = attemptRke(code, scanTimeoutMs)
            if (first.isSuccess) {
                Diag.i("ble", "rke ${cmd.cloud} ok")
                return@withLock first
            }
            val rejected = first.exceptionOrNull() as? RkeRejected
            if (rejected != null) {
                // 车回了结果码说明链路是好的，千万别断链重连：本车钥匙一断开，
                // 车就当人走了自动落锁，刚解开的门会紧跟着锁上。
                // 刚鉴权完车端常忙着自己的迎宾逻辑，回 code=0，隔一会在同一条连接上补发即可。
                Diag.w("ble", "rke ${cmd.cloud} rejected code=${rejected.code} resend=${REJECT_RESEND_MS}ms")
                delay(REJECT_RESEND_MS)
                val again = attemptRke(code, scanTimeoutMs)
                if (again.isSuccess) Diag.i("ble", "rke ${cmd.cloud} ok after resend")
                else Diag.w("ble", "rke ${cmd.cloud} resend-fail ${again.exceptionOrNull()?.message}")
                return@withLock again
            }
            // 附近根本没有车就不要再扫一轮——远程解锁会白白多等 8 秒。
            // 假活连接、握手抖一下、RKE 超时，才值得拆掉重来。
            if (!worthReconnect(first.exceptionOrNull())) {
                Diag.w("ble", "rke ${cmd.cloud} fail ${first.exceptionOrNull()?.message}")
                return@withLock first
            }
            Diag.w("ble", "rke ${cmd.cloud} retry ${first.exceptionOrNull()?.message}")
            dropLink()
            Diag.i("ble", "rke ${cmd.cloud} retry settle=${RECONNECT_SETTLE_MS}ms")
            delay(RECONNECT_SETTLE_MS)
            val second = attemptRke(code, scanTimeoutMs)
            if (second.isFailure) {
                Diag.w("ble", "rke ${cmd.cloud} retry-fail ${second.exceptionOrNull()?.message}")
                dropLink()
            } else {
                Diag.i("ble", "rke ${cmd.cloud} ok after retry")
            }
            second
        }
    }

    private suspend fun attemptRke(code: Long, scanTimeoutMs: Long): Result<Unit> {
        ensureLinkedLocked(_keyMac.value, urgent = true, scanTimeoutMs = scanTimeoutMs)?.let {
            return Result.failure(IllegalStateException(it))
        }
        return link.sendRke(code).onSuccess {
            store.decrementOffline()
            _offlineLeft.value = store.offlineCount()
        }
    }

    private fun dropLink() {
        link.close()
        if (_state.value == BleLinkState.Connected) _state.value = BleLinkState.Nearby
    }

    private fun worthReconnect(err: Throwable?): Boolean {
        val m = err?.message.orEmpty()
        if (m.isBlank()) return true
        return m.contains("超时") ||
            m.contains("断开") ||
            m.contains("未连接") ||
            m.contains("未鉴权") ||
            m.contains("鉴权失败") ||
            m.contains("GATT") ||
            m.contains("读写特征") ||
            m.contains("通知")
    }

    /**
     * 已鉴权直接过。否则先扫描再握手。Nearby 也扫：刚掉线多半一下能扫到；
     * 人其实已经走远时，8 秒扫不到就该回落，别对空地址 connectGatt 干等 20 秒。
     */
    private suspend fun ensureLinkedLocked(
        macHint: String,
        urgent: Boolean,
        scanTimeoutMs: Long = if (urgent) SCAN_URGENT_MS else SCAN_BACKGROUND_MS,
    ): String? {
        val mac = macHint.ifBlank {
            when (val d = downloadKey()) {
                is Outcome.Ok -> d.value
                is Outcome.Err -> return d.message
            }
        }
        if (link.connectedTo(mac)) {
            _state.value = BleLinkState.Connected
            return null
        }
        scanForCar(mac, urgent, scanTimeoutMs)?.let { return it }
        return handshake(mac)
    }

    /** 返回 null 表示已扫到并标成 Nearby，否则是失败原因。 */
    private suspend fun scanForCar(
        mac: String,
        urgent: Boolean,
        timeoutMs: Long = if (urgent) SCAN_URGENT_MS else SCAN_BACKGROUND_MS,
    ): String? {
        val adapter = try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            manager?.adapter
        } catch (_: SecurityException) {
            _state.value = BleLinkState.Unavailable
            return "没有蓝牙权限"
        }
        if (adapter == null) {
            _state.value = BleLinkState.Unavailable
            return "蓝牙不可用"
        }
        val enabled = try {
            adapter.isEnabled
        } catch (_: SecurityException) {
            _state.value = BleLinkState.Unavailable
            return "没有蓝牙权限"
        }
        if (!enabled) {
            if (_state.value != BleLinkState.Nearby) _state.value = BleLinkState.Idle
            return "蓝牙未开启"
        }
        if (_state.value != BleLinkState.Nearby) _state.value = BleLinkState.Scanning
        val found = scanMac(
            adapter.bluetoothLeScanner,
            mac,
            timeoutMs = timeoutMs,
            lowLatency = urgent,
        )
        if (!found) {
            _state.value = BleLinkState.Idle
            Diag.w("ble", "scan ${if (urgent) "urgent" else "bg"} miss")
            return "附近没有车辆蓝牙"
        }
        _state.value = BleLinkState.Nearby
        Diag.i("ble", "scan ${if (urgent) "urgent" else "bg"} hit")
        return null
    }

    private fun rkeCode(cmd: ControlCmd): Long? = cmd.ble?.let(RKE_CODES::get)

    private fun remember(mac: String) {
        _keyMac.value = mac
        _keyReady.value = mac.isNotBlank()
    }

    private suspend fun serverPublicKey(token: String, carId: String): String {
        val key = client.get(
            "/app-third/api/v2/security/key",
            mapOf("token" to token, "carId" to carId),
        )
        val root = when (key) {
            is Outcome.Ok -> key.value
            is Outcome.Err -> error(key.message)
        }
        val pub = unwrapData(root).str("publicKey", "pubKey").ifBlank { root.dataText() }
        if (pub.isBlank()) error("未拿到数字钥匙服务端公钥")
        return pub
    }

    private suspend fun shareRecordId(
        token: String,
        userId: String,
        carId: String,
        serverKey: String,
    ): String? {
        val share = postDk(
            "/app-third/api/dk/key/get-share-record",
            token,
            serverKey,
            mapOf("appId" to DK_APP_ID, "carId" to carId),
        )
        unwrapData(share).objs("unDownloadInfos")
            .let { infos -> pickShareRecordId(infos, userId) }
            ?.let { return it }
        val query = postDk(
            "/app-third/api/dk/key/query-key",
            token,
            serverKey,
            mapOf(
                "carId" to carId,
                "appId" to DK_APP_ID,
                "deviceId" to dkDeviceId(),
                "userId" to userId,
            ),
        )
        return unwrapData(query).objs("keys")
            .firstNotNullOfOrNull { it.str("recordId").takeIf(String::isNotBlank) }
    }

    private fun pickShareRecordId(infos: List<JsonObject>, userId: String): String? {
        fun valid(row: JsonObject): Boolean {
            val status = row.str("status")
            if (status.isNotBlank() && status != "0" && status != "1") return false
            val end = row.str("endTime")
            if (end.isBlank()) return false
            return runCatching {
                val t = java.time.LocalDateTime.parse(
                    end,
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                )
                !t.isBefore(java.time.LocalDateTime.now())
            }.getOrDefault(false)
        }
        val mine = infos.filter { it.str("sharerUserId") == userId }
        val pool = if (mine.isNotEmpty()) mine else infos
        val fresh = pool.filter { it.str("status") == "0" && valid(it) }
        val chosen = when {
            fresh.isNotEmpty() -> fresh
            else -> pool.filter(::valid).ifEmpty { pool }
        }
        return chosen.maxByOrNull { it.str("startTime") }
            ?.str("recordId")
            ?.takeIf(String::isNotBlank)
    }

    private fun JsonObject.objs(key: String): List<JsonObject> {
        val v = this[key] ?: return emptyList()
        return when (v) {
            is JsonArray -> v.mapNotNull { it.asObj() }
            is JsonObject -> listOf(v)
            else -> emptyList()
        }
    }

    private suspend fun registerOrReuse(token: String, userId: String, serverKey: String): String {
        val fingerprint = DkCrypto.publicKeyFingerprint()
        store.publicKeyId(userId, fingerprint).takeIf { it.isNotBlank() }?.let { return it }
        val root = postDk(
            "/app-third/api/dk/key/register",
            token,
            serverKey,
            mapOf(
                "appId" to DK_APP_ID,
                "userId" to userId,
                "publicKey" to DkCrypto.publicKeyBase64(),
                "algorithm" to "RSA",
                "deviceId" to dkDeviceId(),
            ),
        )
        val id = unwrapData(root).str("publicKeyId", "id").ifBlank { root.dataText() }
        if (id.isBlank()) error("注册公钥未返回 publicKeyId")
        store.savePublicKeyId(userId, fingerprint, id)
        return id
    }

    private suspend fun postDk(
        path: String,
        token: String,
        serverKey: String,
        params: Map<String, String>,
    ): kotlinx.serialization.json.JsonObject {
        val signed = DkCrypto.signedParams(params)
        val json = DkCrypto.compactJson(signed)
        val s = DkCrypto.encryptPkcs1(json, serverKey)
        return when (val r = client.postForm(path, mapOf("token" to token, "s" to s))) {
            is Outcome.Ok -> r.value
            is Outcome.Err -> error(r.message)
        }
    }

    private fun isSignError(t: Throwable): Boolean {
        val msg = t.message.orEmpty()
        return msg.contains("验签") || msg.contains("签名不正确")
    }

    /** 隔离本应用的 deviceId（加应用包名后缀），避免与其他客户端共用 MD5(android_id) 导致公钥冲突。 */
    private fun dkDeviceId(): String {
        val raw = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID,
        ).orEmpty()
        val src = "${raw.ifBlank { "NULL" }}|net.neet.zoom"
        return MessageDigest.getInstance("MD5").digest(src.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun scanMac(
        scanner: android.bluetooth.le.BluetoothLeScanner?,
        mac: String,
        timeoutMs: Long = SCAN_BACKGROUND_MS,
        lowLatency: Boolean = false,
    ): Boolean {
        if (scanner == null || !mac.contains(':')) return false
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val cb = object : ScanCallback() {
                    override fun onScanResult(callbackType: Int, result: ScanResult) {
                        if (result.device?.address.equals(mac, true) && cont.isActive) {
                            val advertised = result.scanRecord?.serviceUuids.orEmpty()
                                .joinToString(",") { it.uuid.toString() }
                            Diag.i(
                                "ble",
                                "scan result mode=${if (lowLatency) "urgent" else "bg"} " +
                                    "rssi=${result.rssi} tx=${result.txPower} " +
                                    "connectable=${result.isConnectable} bond=${result.device.bondState} " +
                                    "advServices=[$advertised]",
                            )
                            runCatching { scanner.stopScan(this) }
                            cont.resume(true)
                        }
                    }

                    override fun onScanFailed(errorCode: Int) {
                        Diag.w(
                            "ble",
                            "scan failed mode=${if (lowLatency) "urgent" else "bg"} code=$errorCode",
                        )
                        if (cont.isActive) cont.resume(false)
                    }
                }
                val filter = ScanFilter.Builder().setDeviceAddress(mac.uppercase()).build()
                val settings = ScanSettings.Builder()
                    .setScanMode(
                        if (lowLatency) ScanSettings.SCAN_MODE_LOW_LATENCY
                        else ScanSettings.SCAN_MODE_BALANCED,
                    )
                    .build()
                Diag.i(
                    "ble",
                    "scan start mode=${if (lowLatency) "urgent" else "bg"} timeout=${timeoutMs}ms",
                )
                runCatching { scanner.startScan(listOf(filter), settings, cb) }
                    .onFailure {
                        Diag.w(
                            "ble",
                            "scan start failed mode=${if (lowLatency) "urgent" else "bg"} " +
                                "${it.javaClass.simpleName}:${it.message.orEmpty()}",
                        )
                        if (cont.isActive) cont.resume(false)
                    }
                cont.invokeOnCancellation { runCatching { scanner.stopScan(cb) } }
            }
        } ?: false
    }

    private companion object {
        const val SCAN_BACKGROUND_MS = 8_000L
        const val SCAN_URGENT_MS = 8_000L
        const val REPROBE_GAP_MS = 3_000L
        const val REPROBE_SETTLE_MS = 400L
        const val PROBE_DEBOUNCE_MS = 1_500L
        const val RECONNECT_SETTLE_MS = 650L
        const val REJECT_RESEND_MS = 500L
    }
}
