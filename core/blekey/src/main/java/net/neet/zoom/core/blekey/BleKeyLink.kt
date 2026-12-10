package net.neet.zoom.core.blekey

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import net.neet.zoom.core.common.Diag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** 车端收到了 RKE 并回了非成功的结果码。链路本身是好的。 */
class RkeRejected(val code: Int) : IllegalStateException("蓝牙控车失败（$code）")

/**
 * 数字钥匙 GATT 通道。
 *
 * 连接顺序不能改：
 * connectGatt(TRANSPORT_LE) → discoverServices → requestMtu(503) → onMtuChanged 里
 * 才去开 fffe 的通知，然后**等车端**发鉴权帧。鉴权成功之前不能算连上。
 */
@Singleton
@SuppressLint("MissingPermission")
class BleKeyLink @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var session: DkAuthSession? = null
    private var mac: String = ""
    private var attemptSequence = 0L

    @Volatile
    private var activeAttempt = 0L

    @Volatile
    private var authGate: CompletableDeferred<Result<Unit>>? = null

    @Volatile
    private var rkeGate: CompletableDeferred<Int>? = null

    @Volatile
    private var lastCloseAt = 0L

    fun connectedTo(address: String): Boolean =
        _ready.value && mac.equals(address, ignoreCase = true)

    /** 建链 + 鉴权。返回成功表示安全通道已建立，可以下发 RKE。 */
    suspend fun connect(address: String, material: DkKeyMaterial): Result<Unit> {
        if (!material.valid()) return Result.failure(IllegalStateException("钥匙材料不完整，需要重新下载"))
        if (connectedTo(address)) return Result.success(Unit)
        val adapter = runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        }.getOrNull() ?: return Result.failure(IllegalStateException("蓝牙不可用"))
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) {
            return Result.failure(IllegalStateException("蓝牙未开启"))
        }
        val device = runCatching { adapter.getRemoteDevice(address.uppercase()) }.getOrNull()
            ?: return Result.failure(IllegalStateException("蓝牙地址非法：$address"))

        // 未配对时先 createBond，配对完成后再 connectGatt。
        if (device.bondState == BluetoothDevice.BOND_NONE && !awaitBond(device)) {
            return Result.failure(IllegalStateException("车辆蓝牙配对未完成"))
        }

        close("replace")
        awaitLinkDown(device)
        mac = address
        session = DkAuthSession(material)
        val gate = CompletableDeferred<Result<Unit>>()
        authGate = gate
        val attempt = ++attemptSequence
        val startedAt = SystemClock.elapsedRealtime()
        activeAttempt = attempt
        Diag.i(
            TAG,
            "connect#$attempt begin bond=${device.bondState} transport=LE phy=1M",
        )
        val created = runCatching {
            device.connectGatt(
                context,
                false,
                callback(attempt, startedAt),
                BluetoothDevice.TRANSPORT_LE,
                BluetoothDevice.PHY_LE_1M_MASK,
            )
        }.getOrNull() ?: run {
            authGate = null
            activeAttempt = 0L
            Diag.w(TAG, "connect#$attempt create failed")
            return Result.failure(IllegalStateException("发起 GATT 连接失败"))
        }
        gatt = created
        Diag.i(TAG, "connect#$attempt issued gatt=${gattId(created)}")
        val result = try {
            withTimeoutOrNull(CONNECT_TIMEOUT_MS) { gate.await() }
        } catch (e: CancellationException) {
            if (authGate === gate) authGate = null
            Diag.w(TAG, "connect#$attempt cancelled elapsed=${elapsed(startedAt)}ms")
            close("connect-cancelled")
            throw e
        }
        if (authGate === gate) authGate = null
        if (result == null) {
            Diag.w(TAG, "connect#$attempt timeout elapsed=${elapsed(startedAt)}ms")
            close("connect-timeout")
            return Result.failure(IllegalStateException("蓝牙钥匙握手超时"))
        }
        if (result.isFailure) {
            Diag.w(
                TAG,
                "connect#$attempt failed elapsed=${elapsed(startedAt)}ms " +
                    "reason=${result.exceptionOrNull()?.message.orEmpty()}",
            )
            close("connect-failed")
        } else {
            Diag.i(TAG, "connect#$attempt ready elapsed=${elapsed(startedAt)}ms")
        }
        return result
    }

    /**
     * 下发一条 RKE，等待车端 `0x71` 回执，单次超时 3 秒。
     *
     * 中距离信号弱时首帧偶发发不到或回执丢，只发一次就判超时会让站在车边的人被迫走云端。
     * 所以**只对超时**补发一次；车端明确拒绝或链路已断开不重试——那两种再发也是白发。
     */
    suspend fun sendRke(code: Long): Result<Unit> {
        val s = session ?: return Result.failure(IllegalStateException("BLE 未连接"))
        if (!s.authed) return Result.failure(IllegalStateException("蓝牙钥匙未鉴权"))
        repeat(RKE_ATTEMPTS) {
            if (!_ready.value) return Result.failure(IllegalStateException("蓝牙连接断开"))
            val gate = CompletableDeferred<Int>()
            rkeGate = gate
            enqueue(s.rkeWrites(code))
            val result = try {
                withTimeoutOrNull(RKE_TIMEOUT_MS) { gate.await() }
            } finally {
                if (rkeGate === gate) rkeGate = null
            }
            when (result) {
                DkAuthSession.RKE_OK -> return Result.success(Unit)
                null -> Unit // 超时，进入下一次补发
                RKE_DISCONNECTED -> return Result.failure(IllegalStateException("蓝牙连接断开"))
                else -> return Result.failure(RkeRejected(result))
            }
        }
        Diag.w(TAG, "rke timeout after $RKE_ATTEMPTS")
        return Result.failure(IllegalStateException("蓝牙控车超时"))
    }

    fun close() {
        close("requested")
    }

    private fun close(reason: String) {
        val oldGatt = gatt
        val oldAttempt = activeAttempt
        activeAttempt = 0L
        _ready.value = false
        session?.reset()
        if (oldGatt != null) {
            lastCloseAt = SystemClock.elapsedRealtime()
            Diag.i(TAG, "close#$oldAttempt reason=$reason gatt=${gattId(oldGatt)}")
        }
        runCatching { oldGatt?.disconnect() }
        runCatching { oldGatt?.close() }
        gatt = null
        writeChar = null
    }

    /**
     * gatt.close() 之后系统并不立刻拆物理链路。这时 connectGatt 会 3ms 就「连上」旧链路，
     * 车端那边的安全通道状态是旧的，服务发现和鉴权都会乱。等系统报 DISCONNECTED 再连。
     *
     * 只在我们自己刚关过链路时等：如果本机其他客户端也连着车，系统会一直报已连接，不能每次都白等。
     */
    private suspend fun awaitLinkDown(device: BluetoothDevice) {
        if (SystemClock.elapsedRealtime() - lastCloseAt > LINK_DOWN_TIMEOUT_MS + RECENT_CLOSE_MS) return
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
        fun linkState() = runCatching { manager.getConnectionState(device, BluetoothProfile.GATT) }
            .getOrDefault(BluetoothProfile.STATE_DISCONNECTED)
        if (linkState() == BluetoothProfile.STATE_DISCONNECTED) return
        val startedAt = SystemClock.elapsedRealtime()
        val down = withTimeoutOrNull(LINK_DOWN_TIMEOUT_MS) {
            while (linkState() != BluetoothProfile.STATE_DISCONNECTED) delay(LINK_DOWN_POLL_MS)
            true
        } ?: false
        Diag.i(TAG, "link-down wait=${elapsed(startedAt)}ms down=$down")
    }

    private suspend fun awaitBond(device: BluetoothDevice): Boolean {
        val gate = CompletableDeferred<Boolean>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val target = intent?.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                if (!target?.address.equals(device.address, ignoreCase = true)) return
                when (target?.bondState) {
                    BluetoothDevice.BOND_BONDED -> gate.complete(true)
                    BluetoothDevice.BOND_NONE -> gate.complete(false)
                    else -> Unit
                }
            }
        }
        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        runCatching { context.registerReceiver(receiver, filter) }
        return try {
            if (!runCatching { device.createBond() }.getOrDefault(false)) return false
            withTimeoutOrNull(BOND_TIMEOUT_MS) { gate.await() } ?: false
        } finally {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    private fun enqueue(frames: List<ByteArray>) {
        if (frames.isEmpty()) return
        scope.launch {
            writeLock.withLock {
                frames.forEach { frame ->
                    writeOnce(frame)
                    delay(WRITE_GAP_MS)
                }
            }
        }
    }

    private fun writeOnce(frame: ByteArray) {
        val g = gatt ?: return
        val ch = writeChar ?: return
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeCharacteristic(ch, frame, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) ==
                    BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                ch.value = frame
                @Suppress("DEPRECATION")
                g.writeCharacteristic(ch)
            }
        }.getOrDefault(false)
        if (!ok) Diag.w(TAG, "写入失败 ${frame.size}B")
    }

    private fun callback(attempt: Long, startedAt: Long) = object : BluetoothGattCallback() {
        /**
         * 物理链路还没断干净时，新 client 一注册系统就会先补一个缓存的 onMtuChanged，
         * 那时服务列表还是空的。只认我们自己 requestMtu 之后的那一次。
         */
        @Volatile
        private var mtuRequested = false

        @Volatile
        private var notifyOpened = false

        private fun active(g: BluetoothGatt, event: String): Boolean {
            val current = activeAttempt == attempt
            if (!current) {
                Diag.w(
                    TAG,
                    "$event#$attempt stale gatt=${gattId(g)} active=$activeAttempt " +
                        "elapsed=${elapsed(startedAt)}ms",
                )
            }
            return current
        }

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            Diag.i(TAG, "onConnectionStateChange status=$status newState=$newState")
            Diag.i(
                TAG,
                "state#$attempt status=$status state=$newState gatt=${gattId(g)} " +
                    "active=${activeAttempt == attempt} elapsed=${elapsed(startedAt)}ms",
            )
            if (!active(g, "state")) {
                if (newState == BluetoothProfile.STATE_DISCONNECTED) runCatching { g.close() }
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    val accepted = runCatching { g.discoverServices() }.getOrDefault(false)
                    Diag.i(
                        TAG,
                        "discover#$attempt accepted=$accepted elapsed=${elapsed(startedAt)}ms",
                    )
                    if (!accepted) {
                        authGate?.complete(
                            Result.failure(IllegalStateException("GATT 服务发现请求未被接受")),
                        )
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    _ready.value = false
                    session?.reset()
                    rkeGate?.complete(RKE_DISCONNECTED)
                    authGate?.complete(
                        Result.failure(
                            IllegalStateException("蓝牙连接断开（GATT status=$status）"),
                        ),
                    )
                    runCatching { g.close() }
                    if (this@BleKeyLink.gatt === g) this@BleKeyLink.gatt = null
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (!active(g, "services")) return
            val summary = serviceSummary(g)
            Diag.i(
                TAG,
                "services#$attempt status=$status $summary elapsed=${elapsed(startedAt)}ms",
            )
            if (status != BluetoothGatt.GATT_SUCCESS) {
                authGate?.complete(
                    Result.failure(IllegalStateException("GATT 服务发现失败（status=$status）")),
                )
                return
            }
            mtuRequested = true
            val accepted = runCatching { g.requestMtu(MTU_REQUEST) }.getOrDefault(false)
            Diag.i(
                TAG,
                "mtu-request#$attempt value=$MTU_REQUEST accepted=$accepted " +
                    "elapsed=${elapsed(startedAt)}ms",
            )
            if (!accepted) {
                authGate?.complete(Result.failure(IllegalStateException("MTU 请求未被接受")))
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            if (!active(g, "mtu")) return
            Diag.i(
                TAG,
                "mtu#$attempt value=$mtu status=$status requested=$mtuRequested " +
                    "elapsed=${elapsed(startedAt)}ms",
            )
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Diag.w(TAG, "MTU 协商失败，按默认 20 走")
            } else {
                session?.mtuSize = mtu - 3
            }
            if (!mtuRequested || notifyOpened) return
            notifyOpened = true
            openNotification(g, attempt, startedAt)
        }

        override fun onServiceChanged(g: BluetoothGatt) {
            Diag.i(
                TAG,
                "service-changed#$attempt active=${activeAttempt == attempt} " +
                    "gatt=${gattId(g)} elapsed=${elapsed(startedAt)}ms",
            )
        }

        override fun onPhyUpdate(g: BluetoothGatt, txPhy: Int, rxPhy: Int, status: Int) {
            if (!active(g, "phy")) return
            Diag.i(
                TAG,
                "phy#$attempt tx=$txPhy rx=$rxPhy status=$status " +
                    "elapsed=${elapsed(startedAt)}ms",
            )
        }

        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (!active(g, "descriptor-write")) return
            Diag.i(
                TAG,
                "descriptor-write#$attempt uuid=${descriptor.uuid} status=$status " +
                    "elapsed=${elapsed(startedAt)}ms",
            )
            if (status != BluetoothGatt.GATT_SUCCESS) {
                authGate?.complete(
                    Result.failure(
                        IllegalStateException("数字钥匙通知开启失败（status=$status）"),
                    ),
                )
            }
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (!active(g, "characteristic-write")) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Diag.w(
                    TAG,
                    "characteristic-write#$attempt uuid=${characteristic.uuid} status=$status " +
                        "elapsed=${elapsed(startedAt)}ms",
                )
            }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (!active(g, "characteristic-changed")) return
            consume(value)
        }

        @Deprecated("API 33 前的回调")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
            if (!active(g, "characteristic-changed")) return
            @Suppress("DEPRECATION")
            characteristic.value?.let(::consume)
        }
    }

    private fun openNotification(g: BluetoothGatt, attempt: Long, startedAt: Long) {
        val service = runCatching { g.getService(SERVICE_UUID) }.getOrNull()
        if (service == null) {
            Diag.w(
                TAG,
                "notify#$attempt service-missing ${serviceSummary(g)} " +
                    "elapsed=${elapsed(startedAt)}ms",
            )
            authGate?.complete(Result.failure(IllegalStateException("未找到数字钥匙 GATT 服务")))
            return
        }
        val write = service.getCharacteristic(WRITE_UUID)
        val notify = service.getCharacteristic(NOTIFY_UUID)
        if (write == null || notify == null) {
            val chars = service.characteristics.orEmpty().joinToString(",") {
                "${it.uuid}[p=${it.properties}]"
            }
            Diag.w(
                TAG,
                "notify#$attempt characteristic-missing write=${write != null} " +
                    "notify=${notify != null} chars=[$chars] elapsed=${elapsed(startedAt)}ms",
            )
            authGate?.complete(Result.failure(IllegalStateException("数字钥匙读写特征缺失")))
            return
        }
        writeChar = write
        val localEnabled = runCatching { g.setCharacteristicNotification(notify, true) }
            .getOrDefault(false)
        val cccd = notify.getDescriptor(CCCD_UUID)
        if (cccd == null) {
            Diag.w(
                TAG,
                "notify#$attempt cccd-missing descriptors=" +
                    "[${notify.descriptors.orEmpty().joinToString(",") { it.uuid.toString() }}] " +
                    "elapsed=${elapsed(startedAt)}ms",
            )
            authGate?.complete(Result.failure(IllegalStateException("通知描述符缺失")))
            return
        }
        val indicate = (notify.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) > 0
        val enable =
            if (indicate) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        val descriptorAccepted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(cccd, enable) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                cccd.value = enable
                @Suppress("DEPRECATION")
                g.writeDescriptor(cccd)
            }
        }.getOrDefault(false)
        Diag.i(
            TAG,
            "notify#$attempt local=$localEnabled descriptor=$descriptorAccepted " +
                "mode=${if (indicate) "indicate" else "notify"} props=${notify.properties} " +
                "elapsed=${elapsed(startedAt)}ms",
        )
        if (!localEnabled || !descriptorAccepted) {
            authGate?.complete(Result.failure(IllegalStateException("数字钥匙通知请求未被接受")))
        }
    }

    private fun consume(value: ByteArray) {
        val s = session ?: return
        val reaction = runCatching { s.onData(value) }.getOrElse {
            Diag.e(TAG, "解析车端数据失败", it)
            return
        }
        enqueue(reaction.writes)
        reaction.events.forEach { event ->
            when (event) {
                is DkEvent.AuthSuccess -> {
                    _ready.value = true
                    Diag.i(TAG, "auth ok")
                    authGate?.complete(Result.success(Unit))
                }
                is DkEvent.AuthFail -> {
                    _ready.value = false
                    Diag.w(TAG, "auth fail ${event.reason}")
                    authGate?.complete(Result.failure(IllegalStateException(event.reason)))
                }
                is DkEvent.RkeResult -> {
                    Diag.i(TAG, "rke code=${event.code}")
                    rkeGate?.complete(event.code)
                }
            }
        }
    }

    private companion object {
        const val TAG = "BleKeyLink"

        val SERVICE_UUID: UUID = UUID.fromString("0000fff5-0000-1000-8000-00805f9b34fb")
        val WRITE_UUID: UUID = UUID.fromString("0000fffd-0000-1000-8000-00805f9b34fb")
        val NOTIFY_UUID: UUID = UUID.fromString("0000fffe-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        const val MTU_REQUEST = 503
        const val CONNECT_TIMEOUT_MS = 20_000L
        const val BOND_TIMEOUT_MS = 30_000L
        const val LINK_DOWN_TIMEOUT_MS = 2_000L
        const val LINK_DOWN_POLL_MS = 100L
        const val RECENT_CLOSE_MS = 1_000L
        const val RKE_TIMEOUT_MS = 3_000L
        /** 单次超时补发一次。中距离偶发丢帧靠这一次兜回来，最坏多等一个 [RKE_TIMEOUT_MS]。 */
        const val RKE_ATTEMPTS = 2
        const val WRITE_GAP_MS = 100L
        const val RKE_DISCONNECTED = 101
    }

    private fun gattId(g: BluetoothGatt): String =
        Integer.toHexString(System.identityHashCode(g))

    private fun elapsed(startedAt: Long): Long =
        SystemClock.elapsedRealtime() - startedAt

    private fun serviceSummary(g: BluetoothGatt): String {
        val services = runCatching { g.services.orEmpty() }.getOrDefault(emptyList())
        val uuids = services.joinToString(",") { it.uuid.toString() }
        return "count=${services.size} expected=${services.any { it.uuid == SERVICE_UUID }} uuids=[$uuids]"
    }
}
