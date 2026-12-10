package net.neet.zoom.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.neet.zoom.BuildConfig
import net.neet.zoom.core.auth.AuthRepository
import net.neet.zoom.core.auth.MemberDayRepository
import net.neet.zoom.core.auth.PointsRepository
import net.neet.zoom.core.auth.SignInRepository
import net.neet.zoom.core.auth.VehicleRepository
import net.neet.zoom.core.blekey.BleLinkState
import net.neet.zoom.core.bt.PileAuth
import net.neet.zoom.core.bt.PileState
import net.neet.zoom.core.common.Diag
import net.neet.zoom.core.common.Outcome
import net.neet.zoom.core.common.friendlyMessage
import net.neet.zoom.core.control.CloudControlImpl
import net.neet.zoom.core.control.VehicleController
import net.neet.zoom.core.model.AlertItem
import net.neet.zoom.core.model.AlertRule
import net.neet.zoom.core.model.Appearance
import net.neet.zoom.core.model.CarFeatures
import net.neet.zoom.core.model.ChargePlan
import net.neet.zoom.core.model.ConfirmLevel
import net.neet.zoom.core.model.ControlCmd
import net.neet.zoom.core.model.ControlRequest
import net.neet.zoom.core.model.CustomScene
import net.neet.zoom.core.model.HudState
import net.neet.zoom.core.model.MemberDayWatch
import net.neet.zoom.core.model.MemberVehicle
import net.neet.zoom.core.model.PaintId
import net.neet.zoom.core.model.Scene
import net.neet.zoom.core.model.SceneRun
import net.neet.zoom.core.model.Session
import net.neet.zoom.core.model.SignUiState
import net.neet.zoom.core.model.ThemeMode
import net.neet.zoom.core.model.Trip
import net.neet.zoom.core.model.VehicleSnapshot
import net.neet.zoom.core.model.batteryHeatArgs
import net.neet.zoom.core.model.openAirArgs
import net.neet.zoom.core.model.reserveChargeArgs
import net.neet.zoom.data.AlertStore
import net.neet.zoom.data.AppShortcuts
import net.neet.zoom.data.AppearanceStore
import net.neet.zoom.data.MemberDayNotifier
import net.neet.zoom.data.SceneStore
import net.neet.zoom.data.SettingsMirror
import net.neet.zoom.data.TripStore
import net.neet.zoom.ui.manual.ManualWebHolder
import net.neet.zoom.widget.WidgetSnapshot
import net.neet.zoom.widget.pushWidgetSnapshot
import javax.inject.Inject

enum class ToastKind { Info, Ok, Fail }

data class ToastItem(val id: Long, val message: String, val kind: ToastKind = ToastKind.Info)

data class AppUiState(
    val session: Session? = null,
    /** 本车功能开关。界面显隐都看它，本车没有的能力不要露出来。 */
    val features: CarFeatures = CarFeatures.Empty,
    val appearance: Appearance = Appearance(),
    val vehicle: VehicleSnapshot = VehicleSnapshot(),
    val ble: BleLinkState = BleLinkState.Idle,
    val bleKeyReady: Boolean = false,
    val bleKeyMac: String = "",
    /** 数字钥匙还剩几次离线控车。0 表示只能走云端，控车会要 PIN。 */
    val bleOfflineLeft: Int = 0,
    /** 蓝牙通道可用。为真时高风险指令的长按降级成单击，见 `ControlCmd.confirmVia`。 */
    val bleRke: Boolean = false,
    val pile: PileState = PileState(),
    val hud: HudState = HudState(),
    val toasts: List<ToastItem> = emptyList(),
    val pinPending: ControlRequest? = null,
    val pinTitle: String = "",
    val pinSub: String = "",
    val authIsSms: Boolean = false,
    val smsType: String = "0",
    val sheet: SheetContent? = null,
    val refreshing: Boolean = false,
    val sceneRun: SceneRun? = null,
    val alerts: List<AlertItem> = emptyList(),
    val alertRules: Set<AlertRule> = emptySet(),
    val chargePlan: ChargePlan = ChargePlan(),
    val customScenes: List<CustomScene> = emptyList(),
    val trips: List<Trip> = emptyList(),
    val reportNoteSeen: Boolean = false,
    val sign: SignUiState = SignUiState(),
    /** 品牌积分余额，没拉到过就是 null，界面不显示。 */
    val points: Long? = null,
    val memberDay: MemberDayWatch = MemberDayWatch(),
    val memberDayOffer: MemberDayWatch? = null,
    val memberDayNotify: Boolean = true,
    val vehicles: List<MemberVehicle> = emptyList(),
    val vehiclesLoading: Boolean = false,
    val switchingVin: String = "",
    /** 当前车辆的本地自定义昵称（按 VIN 独立保存）；为空时退回「我的爱车」。 */
    val carNickname: String = "",
)

sealed interface SheetContent {
    data object Health : SheetContent
    data object Paint : SheetContent
}

@HiltViewModel
class AppViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val vehicleRepo: VehicleRepository,
    private val signIn: SignInRepository,
    private val points: PointsRepository,
    private val memberDay: MemberDayRepository,
    private val memberDayNotifier: MemberDayNotifier,
    private val controller: VehicleController,
    private val appearanceStore: AppearanceStore,
    private val shortcuts: AppShortcuts,
    private val pileAuth: PileAuth,
    private val alertStore: AlertStore,
    private val sceneStore: SceneStore,
    private val tripStore: TripStore,
    private val toaster: Toaster,
    // 只为了让它在启动时被构造：卸载重装后会自动把用户设置补回来。
    @Suppress("unused") private val settingsMirror: SettingsMirror,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(
        AppUiState(
            appearance = appearanceStore.state.value,
            session = auth.session.value,
            vehicle = VehicleSnapshot(
                sentryAuto = if (appearanceStore.sentryAuto()) 1 else 0,
                sentryLv = appearanceStore.sentryLv(),
            ),
            chargePlan = appearanceStore.chargePlan(),
            memberDayNotify = appearanceStore.memberDayNotify(),
            carNickname = appearanceStore.carNickname(auth.session.value?.vin),
        ),
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var poll: Job? = null
    private var memberDayJob: Job? = null
    private var bleJob: Job? = null
    private var toastSeq = 0L
    private var sampledApis = false
    private val sync = VehicleSync(
        viewModelScope, _state, vehicleRepo, controller, appearanceStore, alertStore, tripStore, appContext, ::toast,
    )
    private val scenes = SceneRunner(viewModelScope, _state, controller, vehicleRepo, sync, ::enrich, ::toast)

    init {
        viewModelScope.launch {
            auth.session.collectLatest { session ->
                val switching = _state.value.switchingVin.isNotBlank()
                _state.update {
                    it.copy(
                        session = session,
                        features = session?.features ?: CarFeatures.Empty,
                        carNickname = appearanceStore.carNickname(session?.vin),
                    )
                }
                controller.syncBleKey()
                if (session != null) {
                    // 切换车辆时由 switchVehicle 清理旧连接和状态后统一重启轮询，避免竞态把新拉到的数据冲掉。
                    if (!switching) startPoll()
                } else {
                    poll?.cancel()
                    stopDigitalKey()
                    sync.reset()
                    _state.update {
                        it.copy(
                            vehicle = VehicleSnapshot(
                                sentryAuto = if (appearanceStore.sentryAuto()) 1 else 0,
                                sentryLv = appearanceStore.sentryLv(),
                            ),
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            appearanceStore.state.collectLatest { app ->
                _state.update { it.copy(appearance = app) }
                shortcuts.sync(app.paint)
            }
        }
        viewModelScope.launch {
            sceneStore.scenes.collectLatest { list ->
                _state.update { it.copy(customScenes = list) }
            }
        }
        viewModelScope.launch {
            tripStore.trips.collectLatest { list ->
                _state.update { it.copy(trips = list) }
            }
        }
        viewModelScope.launch {
            tripStore.reportNoteSeen.collectLatest { seen ->
                _state.update { it.copy(reportNoteSeen = seen) }
            }
        }
        viewModelScope.launch {
            toaster.events.collect { (msg, kind) -> toast(msg, kind) }
        }
        viewModelScope.launch {
            controller.hud.collectLatest { hud -> _state.update { it.copy(hud = hud) } }
        }
        viewModelScope.launch {
            var connected = false
            controller.bleState.collect { ble ->
                val dropped = connected && ble != BleLinkState.Connected
                connected = ble == BleLinkState.Connected
                _state.update { it.copy(ble = ble, vehicle = it.vehicle.copy(bleConnected = connected)) }
                if (dropped) {
                    // 中距离偶发掉线别拍板；走远自动锁是几秒之后的事。
                    viewModelScope.launch {
                        delay(WALK_AWAY_LOCK_MS)
                        if (_state.value.ble != BleLinkState.Connected) sync.markWalkAwayLocked()
                    }
                }
            }
        }
        viewModelScope.launch {
            controller.bleKeyReady.collectLatest { ready -> _state.update { it.copy(bleKeyReady = ready) } }
        }
        viewModelScope.launch {
            controller.bleKeyMac.collectLatest { mac -> _state.update { it.copy(bleKeyMac = mac) } }
        }
        viewModelScope.launch {
            controller.bleOfflineLeft.collectLatest { n -> _state.update { it.copy(bleOfflineLeft = n) } }
        }
        viewModelScope.launch {
            controller.bleRkeReady.collectLatest { on -> _state.update { it.copy(bleRke = on) } }
        }
        viewModelScope.launch {
            pileAuth.state.collectLatest { pile -> _state.update { it.copy(pile = pile) } }
        }
        viewModelScope.launch {
            alertStore.items.collectLatest { items -> _state.update { it.copy(alerts = items) } }
        }
        viewModelScope.launch {
            alertStore.enabled.collectLatest { rules -> _state.update { it.copy(alertRules = rules) } }
        }
        viewModelScope.launch {
            signIn.state.collectLatest { sign -> _state.update { it.copy(sign = sign) } }
        }
        viewModelScope.launch {
            points.points.collectLatest { p -> _state.update { it.copy(points = p) } }
        }
        viewModelScope.launch {
            memberDay.watch.collectLatest { watch -> _state.update { it.copy(memberDay = watch) } }
        }
    }

    fun setAlertRule(rule: AlertRule, on: Boolean) = alertStore.setRule(rule, on)

    fun clearAlerts() {
        alertStore.clear()
        toast("提醒记录已清空")
    }

    fun retryDigitalKey() {
        viewModelScope.launch {
            when (val r = controller.connectBle()) {
                is Outcome.Ok -> toast("数字钥匙已就绪", ToastKind.Ok)
                is Outcome.Err -> toast(r.message, ToastKind.Fail)
            }
        }
    }

    /** 拉取账号名下的所有车辆（车主车 + 钥匙分享授权车），供设置页手动切换。 */
    fun loadVehicles(force: Boolean = false) {
        if (_state.value.vehiclesLoading) return
        if (!force && _state.value.vehicles.isNotEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(vehiclesLoading = true) }
            when (val r = auth.fetchMemberVehicles()) {
                is Outcome.Ok -> _state.update { it.copy(vehicles = r.value, vehiclesLoading = false) }
                is Outcome.Err -> {
                    _state.update { it.copy(vehiclesLoading = false) }
                    if (force) toast(r.message, ToastKind.Fail)
                }
            }
        }
    }

    /** 切换到目标车辆：先校验该车能否拿到车控详情，通过后再切会话并重置旧车状态。 */
    fun switchVehicle(vehicle: MemberVehicle, onDone: () -> Unit = {}) {
        if (_state.value.switchingVin.isNotBlank()) return
        val cur = _state.value.session
        if (cur != null && vehicle.vin.equals(cur.vin, ignoreCase = true) && cur.carId.isNotBlank()) {
            toast("已经是当前车辆")
            onDone()
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(switchingVin = vehicle.vin) }
            when (val r = auth.switchVehicle(vehicle)) {
                is Outcome.Ok -> {
                    poll?.cancel()
                    controller.disconnectBle()
                    vehicleRepo.disconnectMqtt()
                    sync.reset()
                    _state.update {
                        it.copy(
                            session = r.value,
                            features = r.value.features,
                            carNickname = appearanceStore.carNickname(r.value.vin),
                            switchingVin = "",
                            vehicle = VehicleSnapshot(
                                sentryAuto = if (appearanceStore.sentryAuto()) 1 else 0,
                                sentryLv = appearanceStore.sentryLv(),
                            ),
                        )
                    }
                    startPoll()
                    toast("已切换到 ${r.value.displaySeries.ifBlank { vehicle.displayTitle }}", ToastKind.Ok)
                    onDone()
                }
                is Outcome.Err -> {
                    _state.update { it.copy(switchingVin = "") }
                    toast(r.message, ToastKind.Fail)
                }
            }
        }
    }

    /** 保存当前车辆的本地自定义昵称；留空恢复默认「我的爱车」。 */
    fun setCarNickname(nickname: String) {
        val vin = _state.value.session?.vin
        val trimmed = nickname.trim()
        appearanceStore.setCarNickname(vin, trimmed)
        _state.update { it.copy(carNickname = trimmed) }
        toast(if (trimmed.isBlank()) "已恢复默认名称" else "已保存车辆昵称", ToastKind.Ok)
    }

    fun startDigitalKey() {
        bleJob?.cancel()
        bleJob = viewModelScope.launch {
            while (true) {
                val carId = _state.value.session?.carId.orEmpty()
                if (carId.isBlank()) {
                    delay(1_000)
                    continue
                }
                when (val d = controller.downloadBleKey()) {
                    is Outcome.Ok -> controller.probeBle()
                    is Outcome.Err -> Unit
                }
                delay(20_000)
            }
        }
    }

    fun onForeground() = sync.onForeground()

    fun onBackground() {
        sync.onBackground()
        // 退后台停掉 20s 定时探车，防止系统冻结进程时把 BleKeyGateway.io 锁卡在扫描里、
        // 阻塞后续从桌面小组件发起的蓝牙控车；保留已建立的 GATT 链路不断开。
        pauseDigitalKey()
    }

    /**
     * 首页锁钮按「显示态」取反。显示态不可信时（刚回前台、车况还是开车路上那份）
     * 先现读一次：车门其实已经是目标态，就只更新界面、不发指令——
     * 显示「已锁」实际没锁时，原来会照着旧状态发出解锁。
     * 读不到就照原样发，不能让按钮因为网络慢变成没反应。
     */
    fun toggleLock(cmd: ControlCmd) {
        if (sync.lockTrusted()) {
            requestControl(cmd)
            return
        }
        viewModelScope.launch {
            val fresh = sync.fresh(LOCK_CONFIRM_MS)
            val wantLocked = cmd == ControlCmd.LockDoor
            if (fresh != null && fresh.doorsLocked == wantLocked) {
                Diag.i("ui", "lock toggle skip ${cmd.cloud}: car already ${if (wantLocked) "L" else "U"}")
                toast(if (wantLocked) "车门已经锁好了" else "车门其实没锁，已刷新状态", ToastKind.Info)
                return@launch
            }
            Diag.i("ui", "lock toggle confirmed ${cmd.cloud} fresh=${fresh != null}")
            requestControl(cmd)
        }
    }

    /** 回到前台立刻扫一轮。走远再回来打开 App 时，别干等 20 秒 probe。 */
    fun pokeDigitalKey() {
        if (_state.value.session?.carId.isNullOrBlank()) return
        viewModelScope.launch { controller.probeBle() }
    }

    /** 回前台补打一次签到，顺手刷新积分（签到会加分）。已签过会立刻返回。 */
    fun pokeSign() {
        if (_state.value.session?.loggedIn != true) return
        viewModelScope.launch {
            signIn.ensureToday()
            runCatching { points.refresh() }
        }
    }

    /** 回前台看一眼有没有新的会员日。有新的就弹窗，不靠 toast。 */
    fun pokeMemberDay() {
        val notify = _state.value.memberDayNotify
        if (BuildConfig.DEBUG) {
            if (notify) _state.update { it.copy(memberDayOffer = debugMemberDayOffer(it.memberDay)) }
            return
        }
        if (_state.value.session?.loggedIn != true) return
        if (memberDayJob?.isActive == true) return
        // 关了提醒也照常探一次：「我的」页那行「第 N 期可报名」靠它更新。
        memberDayJob = viewModelScope.launch {
            val r = memberDay.probe()
            if (r is Outcome.Ok && (r.value.watch.entered || r.value.watch.enrollEnded)) memberDayNotifier.withdraw()
            if (!notify || r !is Outcome.Ok) return@launch
            if (r.value.offer) {
                _state.update { it.copy(memberDayOffer = r.value.watch) }
            } else if (r.value.alert) {
                memberDayNotifier.send(r.value.watch)
            }
        }
    }

    fun setMemberDayNotify(on: Boolean) {
        appearanceStore.setMemberDayNotify(on)
        if (!on) memberDayNotifier.withdraw()
        _state.update { it.copy(memberDayNotify = on, memberDayOffer = if (on) it.memberDayOffer else null) }
        toast(if (on) "有新一期会员日时会提醒你" else "已关闭会员日提醒")
    }

    fun dismissMemberDayOffer() {
        val offer = _state.value.memberDayOffer ?: return
        memberDay.dismissOffer(offer)
        _state.update { it.copy(memberDayOffer = null) }
    }

    fun pauseDigitalKey() {
        bleJob?.cancel()
        bleJob = null
    }

    fun stopDigitalKey() {
        bleJob?.cancel()
        bleJob = null
        controller.disconnectBle()
    }

    fun setPilePin(pin: String) = pileAuth.setPin(pin)

    fun setPileRemember() = pileAuth.setRemember(!_state.value.pile.rememberPin)

    fun scanPile() = pileAuth.startScan()

    fun pairPile(address: String) {
        viewModelScope.launch {
            toast(pileAuth.pair(address))
        }
    }

    fun toast(message: String, kind: ToastKind = ToastKind.Info) {
        val shown = friendlyMessage(message)
        val id = ++toastSeq
        _state.update { it.copy(toasts = it.toasts + ToastItem(id, shown, kind)) }
        viewModelScope.launch {
            delay(2400)
            _state.update { s -> s.copy(toasts = s.toasts.filterNot { it.id == id }) }
        }
    }

    fun setTheme(mode: ThemeMode) = appearanceStore.setTheme(mode)
    fun setPaint(id: PaintId) = appearanceStore.setPaint(id)

    fun logout() {
        stopDigitalKey()
        signIn.reset()
        points.clear()
        _state.update { it.copy(vehicles = emptyList(), vehiclesLoading = false, switchingVin = "") }
        auth.logout()
        // 桌面小组件读的是本地缓存，不清就会一直显示上一个账号的电量。
        viewModelScope.launch(Dispatchers.IO) {
            vehicleRepo.disconnectMqtt()
            pushWidgetSnapshot(appContext, WidgetSnapshot.Data())
        }
        ManualWebHolder.release()
        _state.update { it.copy(memberDayOffer = null) }
        toast("已退出登录")
    }

    fun requestControl(cmd: ControlCmd, args: Map<String, String> = emptyMap()) {
        val v = _state.value
        Diag.i(
            "ui",
            "tap ${cmd.cloud} uiLock=${if (v.vehicle.doorsLocked) "L" else "U"} " +
                "ble=${v.ble} rke=${v.bleRke} stale=${v.vehicle.stale}",
        )
        val filled = ControlRequest(cmd, enrich(cmd, args))
        when (cmd.level) {
            ConfirmLevel.Tap -> dispatch(filled)
            ConfirmLevel.Hold -> dispatch(filled)
            ConfirmLevel.Pin -> _state.update {
                it.copy(
                    pinPending = filled,
                    pinTitle = "输入控车 PIN",
                    pinSub = cmd.label,
                )
            }
        }
    }

    fun toggleChargeReserve() {
        val v = _state.value.vehicle
        if (v.chargeReserveOn) {
            requestControl(ControlCmd.CancelReserve, v.reserveChargeArgs(enable = false))
        } else {
            requestControl(ControlCmd.ReserveCharge, v.reserveChargeArgs(enable = true))
        }
    }

    fun saveChargeWindow(startHm: String, stopHm: String, untilFull: Boolean) {
        val v = _state.value.vehicle
        requestControl(
            ControlCmd.ReserveCharge,
            v.reserveChargeArgs(enable = true, startHm = startHm, stopHm = stopHm, untilFull = untilFull),
        )
    }

    fun toggleBatteryHeat() {
        val v = _state.value.vehicle
        if (v.batteryHeatOn) {
            requestControl(ControlCmd.CancelReserveBatteryHeating, v.batteryHeatArgs(enable = false))
        } else {
            requestControl(ControlCmd.ReservationBatteryHeating, v.batteryHeatArgs(enable = true))
        }
    }

    fun saveHeatTime(hm: String) {
        val v = _state.value.vehicle
        requestControl(ControlCmd.ReservationBatteryHeating, v.batteryHeatArgs(enable = true, hm = hm))
    }

    fun saveChargePlan(plan: ChargePlan) {
        appearanceStore.setChargePlan(plan)
        _state.update { it.copy(chargePlan = plan) }
        toast(if (plan.ready) "已保存，电费按估算显示" else "已保存")
    }

    /** 成功提示为「交流充电枪已解锁」。 */
    fun unlockChargingGun() {
        if (!_state.value.features.chargeGunUnlock) return
        dispatch(ControlRequest(ControlCmd.UnlockChargingGun), successToast = "交流充电枪已解锁")
    }

    fun confirmPin(pin: String) {
        val pending = _state.value.pinPending ?: return
        val sms = _state.value.authIsSms
        val type = _state.value.smsType
        _state.update { it.copy(pinPending = null, authIsSms = false) }
        if (sms) {
            viewModelScope.launch {
                when (val r = controller.verifyRiskSms(pin, type)) {
                    is Outcome.Ok -> {
                        toast("验证通过，正在下发", ToastKind.Ok)
                        dispatch(pending)
                    }
                    is Outcome.Err -> toast(r.message, ToastKind.Fail)
                }
            }
        } else {
            dispatch(pending.copy(pin = pin))
        }
    }

    fun dismissPin() = _state.update { it.copy(pinPending = null, authIsSms = false) }

    fun resendSms() {
        viewModelScope.launch {
            when (val r = controller.sendRiskSms()) {
                is Outcome.Ok -> toast("验证码已发送", ToastKind.Ok)
                is Outcome.Err -> toast(r.message, ToastKind.Fail)
            }
        }
    }

    fun openSheet(sheet: SheetContent) = _state.update { it.copy(sheet = sheet) }
    fun closeSheet() = _state.update { it.copy(sheet = null) }

    fun setSentryAuto(on: Boolean) {
        appearanceStore.setSentryAuto(on)
        _state.update { it.copy(vehicle = it.vehicle.copy(sentryAuto = if (on) 1 else 0)) }
        toast(if (on) "锁车后将自动开启哨兵" else "已关闭自动哨兵")
    }

    fun setSentryLv(lv: Int) {
        appearanceStore.setSentryLv(lv)
        _state.update { it.copy(vehicle = it.vehicle.copy(sentryLv = lv)) }
        if (_state.value.vehicle.sentry == 1) {
            dispatch(
                ControlRequest(
                    ControlCmd.SetSentryMode,
                    enrich(
                        ControlCmd.SetSentryMode,
                        mapOf("sts" to "1", "lv" to lv.toString()),
                    ),
                ),
                successToast = "灵敏度${listOf("低", "中", "高")[lv.coerceIn(0, 2)]}",
            )
        }
    }

    fun runScene(scene: Scene) = scenes.run(scene)

    fun dismissReportNote() = tripStore.markReportNoteSeen()

    fun clearTrips() {
        tripStore.clear()
        toast("行程记录已清空")
    }

    fun customScene(id: String): CustomScene? = _state.value.customScenes.firstOrNull { it.id == id }

    fun saveCustomScene(scene: CustomScene) {
        val withId = if (scene.id.isBlank()) scene.copy(id = sceneStore.newId()) else scene
        sceneStore.save(withId)
        toast("已保存「${withId.name}」", ToastKind.Ok)
    }

    fun deleteCustomScene(id: String) {
        sceneStore.delete(id)
        toast("场景已删除")
    }

    fun cancelScene() = scenes.cancel()

    fun refreshNow() = sync.refreshNow()

    /**
     * 仅在进入 App 时发一次预唤醒，不放在单条控车前，避免每次操作多两次 RSA 往返。
     */
    private suspend fun preWake() {
        val session = _state.value.session ?: return
        if (!session.iovReady || !session.features.remoteWakeUp) return
        // 进 App 就发这一条，用户不知道它存在。所以更不能让它把控车锁占住——
        // 曾经它在车休眠时攥着锁等满 32 秒回执，表现出来就是"刚打开 App 点什么都没反应"。
        controller.submitSilent(ControlRequest(ControlCmd.RemotePreWake))
    }

    private fun dispatch(request: ControlRequest, successToast: String? = "${request.cmd.label} 已下发") {
        viewModelScope.launch {
            when (val r = controller.submit(request)) {
                is Outcome.Ok -> {
                    sync.applied(request)
                    if (!successToast.isNullOrBlank()) toast(successToast, ToastKind.Ok)
                    // 必须排在 sync.settle() 前面：它一上来就发 UpCarCondition，
                    // 那条要占着 TBox 十几秒，补发的哨兵会被网关顶回「上一个指令还没完成」。
                    followUpLockSentry(request)
                    sync.settle()
                }
                is Outcome.Err -> escalate(request, r)
            }
        }
    }

    /**
     * 控车失败的收口。PIN 和短信不算失败，是服务端要求补一次验证：
     * 得把这条指令挂起来弹框，只 toast 一句「需要控车 PIN」用户没有任何出路。
     */
    private fun escalate(request: ControlRequest, err: Outcome.Err, prefix: String = "") {
        when {
            err.message == CloudControlImpl.PIN_REQUIRED -> {
                Diag.w("ui", "pin required ${request.cmd.cloud}")
                _state.update {
                    it.copy(
                        pinPending = request,
                        pinTitle = "输入控车 PIN",
                        pinSub = request.cmd.label,
                        authIsSms = false,
                    )
                }
            }
            err.message == CloudControlImpl.SMS_REQUIRED -> {
                Diag.w("ui", "sms required ${request.cmd.cloud} code=${err.code}")
                val type = if (err.code == "1005") "1" else "0"
                _state.update {
                    it.copy(
                        pinPending = request,
                        pinTitle = "短信验证",
                        pinSub = if (type == "1") {
                            "因安全策略升级，本次操作需短信验证"
                        } else {
                            "官方风控要求短信验证，验证码将发到登录手机"
                        },
                        authIsSms = true,
                        smsType = type,
                    )
                }
                viewModelScope.launch {
                    when (val sms = controller.sendRiskSms()) {
                        is Outcome.Ok -> toast("验证码已发送", ToastKind.Ok)
                        is Outcome.Err -> toast(sms.message, ToastKind.Fail)
                    }
                }
            }
            else -> toast(prefix + err.message, ToastKind.Fail)
        }
    }

    /**
     * 锁车回执成功后补一条哨兵。**调用点必须在 [VehicleSync.settle] 之前**——
     * 网关一次只认一条在途指令，被 `UpCarCondition` 挡在前面就会回
     * 「上一个指令还没完成」，表现出来就是锁车成功、哨兵自己失败。
     *
     * 光排在 [VehicleSync.settle] 前面还不够：进 App 发的预唤醒、之前一次下拉刷新捅的主动上传
     * 都是「送到就返回」，用户按锁车时车端可能还在跑那一条。所以先等
     * [VehicleController.awaitGatewayIdle]，再被顶回来还要重试——
     * 这条没人盯着，多花十几秒也比弹一句失败强。
     *
     * 判断「哨兵已经开着」不能看界面上那份：本车上电开走时自己会退出哨兵，
     * App 在后台常拉不到车况，开完车回来界面上还是出发前的「哨兵开」，
     * 于是锁完车这里直接跳过，随后车况一刷新哨兵显示关——看上去像 App 把哨兵关了。
     * 所以先现读一次；读不到就照发，重复开哨兵是无害的。
     */
    private suspend fun followUpLockSentry(request: ControlRequest) {
        if (request.cmd != ControlCmd.LockDoor) return
        if (_state.value.vehicle.sentryAuto != 1) return
        val fresh = sync.fresh(SENTRY_CONFIRM_MS)
        if (fresh?.sentry == 1) {
            Diag.i("ui", "auto sentry skip: already on")
            return
        }
        Diag.i("ui", "auto sentry send fresh=${fresh != null}")
        val v = _state.value.vehicle
        val sentry = ControlRequest(
            ControlCmd.SetSentryMode,
            enrich(
                ControlCmd.SetSentryMode,
                mapOf("sts" to "1", "lv" to v.sentryLv.toString()),
            ),
        )
        repeat(SENTRY_TRIES) { attempt ->
            controller.awaitGatewayIdle()
            // 留给车端的喘息：锁车走蓝牙时云端根本不知道发生过什么，
            // 走云端时回执已经是 Completed，所以不用等满一条指令的执行时间。
            delay(SENTRY_GAP_MS)
            when (val r = controller.submit(sentry)) {
                is Outcome.Ok -> {
                    sync.applied(sentry)
                    toast("锁车回执成功，哨兵已自动开启", ToastKind.Ok)
                    return
                }
                is Outcome.Err -> {
                    if (r.code != CloudControlImpl.BUSY_CODE || attempt == SENTRY_TRIES - 1) {
                        // 报错要说清是哪一步挂了：锁车明明成功了，
                        // 光一句「车辆拒绝」会以为车没锁上。
                        escalate(sentry, r, prefix = "自动开哨兵失败：")
                        return
                    }
                    delay(SENTRY_RETRY_MS)
                }
            }
        }
    }

    private fun enrich(cmd: ControlCmd, args: Map<String, String>): Map<String, String> {
        val v = _state.value.vehicle
        val out = args.toMutableMap()
        when (cmd) {
            ControlCmd.OpenAir -> return v.openAirArgs(out)
            ControlCmd.SteeringWheelHeating -> {
                if (out["steeringWheelHeating"].isNullOrBlank()) {
                    out["steeringWheelHeating"] = if (v.wheelHeat == 1) "1" else "0"
                }
            }
            // 座椅控制每次只下发被修改的那一侧，避免连带覆盖另一侧档位。
            ControlCmd.SeatHeating, ControlCmd.SeatVentilation -> {
                if (out["lfSeatStatus"].isNullOrBlank() && out["lf"] != null) out["lfSeatStatus"] = out["lf"].orEmpty()
                if (out["rfSeatStatus"].isNullOrBlank() && out["rf"] != null) out["rfSeatStatus"] = out["rf"].orEmpty()
                out.remove("lf")
                out.remove("rf")
            }
            ControlCmd.SetSentryMode -> {
                val sts = out["sts"] ?: out["sendSentryModeSwitchSts"] ?: if (v.sentry == 1) "0" else "1"
                val lv = out["lv"] ?: out["sendSentryModeSensitivity"] ?: v.sentryLv.toString()
                out["sendSentryModeSwitchSts"] = sts
                out["sendSentryModeSensitivity"] = lv
                out.remove("sts")
                out.remove("lv")
            }
            else -> Unit
        }
        return out
    }

    private fun startPoll() {
        poll?.cancel()
        poll = viewModelScope.launch {
            if (!sampledApis) {
                sampledApis = true
                runCatching { auth.recordReferenceApis() }
            }
            // 积分要等资料补齐 memberId、签到加完分再拉。
            launch {
                runCatching { auth.syncProfile() }
                runCatching { signIn.ensureToday() }
                runCatching { points.refresh() }
            }
            warmUp()
            launch { ensureDigitalKeySilent() }
            launch { preWake() }
            sync.pollLoop()
        }
    }

    /**
     * 冷启动第一次连云端十有八九是撞上网络还没就绪：刚亮屏、Wi-Fi 正在切、飞行模式刚关。
     * 这种失败过几秒自己就好了，弹一句「请稍后重试」纯属白吓用户一跳，
     * 所以这几轮退避重试一声不吭。真断网也不用兜底喊话——
     * 后面 30 秒一次的轮询照常报，那时候才是"确实连不上"。
     */
    private suspend fun warmUp() {
        var wait = WARMUP_BACKOFF_MS
        repeat(WARMUP_TRIES) { i ->
            val last = i == WARMUP_TRIES - 1
            // 绑定失败不一定是网络问题，最后一次得说一声：carId 为空时 [pull] 直接跳过，
            // 不出声用户就只能对着一张空首页猜。
            ensureBound(quiet = !last)
            if (sync.pull(quiet = true)) return
            if (!last) {
                delay(wait)
                wait *= 2
            }
        }
    }

    private suspend fun ensureDigitalKeySilent() {
        if (_state.value.session?.carId.isNullOrBlank()) return
        when (controller.downloadBleKey()) {
            is Outcome.Ok -> Unit
            is Outcome.Err -> Unit
        }
    }

    private suspend fun ensureBound(quiet: Boolean = false) {
        val session = _state.value.session ?: return
        // 只看 IOV 身份齐不齐。之前用「userId 里有没有 `-`」猜，本车 IOV id 恰好没横杠，判断永远为假。
        if (session.carId.isNotBlank() && session.iovUserId.isNotBlank()) return
        when (val r = auth.completeBinding()) {
            is Outcome.Ok -> Unit
            is Outcome.Err -> if (!quiet) toast(r.message, ToastKind.Fail)
        }
    }

    companion object {
        /** 锁车与补发哨兵之间的间隔，见 [followUpLockSentry]。 */
        private const val SENTRY_GAP_MS = 760L

        /** 被网关顶回来后重试几次。每次失败 HUD 会红一下，所以别多。 */
        private const val SENTRY_TRIES = 3

        /** 重试前再多等一会儿：顶回来说明车端上一条比预估的久。 */
        private const val SENTRY_RETRY_MS = 6_000L

        /** 锁车后确认哨兵现状最多等多久。后面本来就要等网关空闲，可以宽一点。 */
        private const val SENTRY_CONFIRM_MS = 4_000L

        /** 锁钮现读车况最多等多久。按钮在转圈，太久就照原样发。 */
        private const val LOCK_CONFIRM_MS = 2_500L

        /** 冷启动静默重试几次，见 [warmUp]。够覆盖开屏那阵子网络还没上来。 */
        private const val WARMUP_TRIES = 4

        /** 首次重试的间隔，之后翻倍：2s、4s、8s。 */
        private const val WARMUP_BACKOFF_MS = 2_000L

        /** GATT 掉线后等多久还没连上，就按走远自动锁来显示。短于监督超时，避开中距离假掉线。 */
        private const val WALK_AWAY_LOCK_MS = 5_000L
    }
}

private fun debugMemberDayOffer(watch: MemberDayWatch): MemberDayWatch {
    val base = watch.takeIf { it.period > 0 } ?: MemberDayWatch(
        period = 17,
        id = "preview",
        title = "悦马星空会员日丨第17期",
    )
    return base.copy(
        canEnter = true,
        entered = false,
        enrollPending = false,
        enrollEnded = false,
    )
}
