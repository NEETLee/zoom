package net.neet.zoom.core.model

/**
 * 首页/能量/守卫共用的车况投影；缺省表示尚未从接口同步，不是演示数据。
 */
data class VehicleSnapshot(
    val socDsp: Int = 0,
    val remainedPowerMile: Int = 0,
    /** 油续航（km）。纯电车服务端返回 `-1`，增程/燃油车返回 `>= 0`。 */
    val remainedOilMile: Int = -1,
    /** 剩余油量百分比（`0..100`）。纯电车或缺省为 `-1`。 */
    val remainingFuel: Int = -1,
    /** 剩余油量浮点兜底字段。 */
    val fuelLeftover: Double = 0.0,
    val totalOdometer: String = "—",
    val preSetChargeSoc: Int = 0,
    val driverDoorLock: Int = 0,
    val passengerDoorLock: Int = 0,
    val leftRearDoorLock: Int = 0,
    val rightRearDoorLock: Int = 0,
    val diverWindow: Int = 0,
    val passengerWindow: Int = 0,
    val leftRearWindow: Int = 0,
    val rightRearWindow: Int = 0,
    val sunroof: Int = 0,
    val trunk: Int = 0,
    val airStatus: Int = 0,
    val airConditioningSetTemperature: String = "",
    val vehicleTemperature: String = "",
    val chargeStatus: Int = 0,
    val acChargeGunConnectionState: Int = 0,
    val engineStatus: Int = 0,
    val validGps: Int = 0,
    val gpsTime: String = "—",
    val address: String = "定位未同步",
    /**
     * 车况返回的 `lat` / `lng` 已是 GCJ-02 坐标系，高德/腾讯可直接使用，给百度用需先转 BD-09。
     */
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val lfSeat: Int = 0,
    val rfSeat: Int = 0,
    /** `driverSeatAirStatus` / `passengerSeatAirStatus`，座椅通风。和加热同一套枚举。 */
    val lfSeatVent: Int = 0,
    val rfSeatVent: Int = 0,
    val wheelHeat: Int = 0,
    val sentry: Int = 0,
    val sentryFromCloud: Boolean = false,
    val sentryAuto: Int = 0,
    val sentryLv: Int = 1,
    val valley: Int = 0,
    val acPlan: Int = 0,
    val acPlanText: String = "",
    val valleyText: String = "",
    val chargeReserveOn: Boolean = false,
    val chargeStartHm: String = "",
    val chargeStopHm: String = "",
    val chargeUntilFull: Boolean = true,
    /** `GET /control/charge-tasks` 成功才为 true。失败不要用 00:00-充满结束 冒充。 */
    val chargeTasksSynced: Boolean = false,
    val batteryHeatSynced: Boolean = false,
    /** `GET /control/air-tasks` 成功才为 true。 */
    val acPlanSynced: Boolean = false,
    val chargeTaskId: String = "",
    val chargeWeeks: String = "1,2,3,4,5,6,7",
    val batteryHeatOn: Boolean = false,
    val batteryHeatHm: String = "",
    val batteryHeatTaskId: String = "",
    val chargePower: String = "",
    val remainChargeTime: String = "",
    val batteryChargeStatus: Int = 0,
    val dcChargeGunConnectionState: Int = 0,
    val frontReqWindLevel: Int = 0,
    val powerStatusFeedBack: Int = 0,
    /**
     * `car/data` 的平铺字段，静止下电时 `vehicleSpeed=0.0`、`accStatus=0`。
     * 只给 [SceneGuard] 用：行驶中开窗、开锁这类会被车端直接拒绝，
     * 有这两个值就能在下发前提示，不用等 32 秒轮询回一句「车辆拒绝」。
     */
    val vehicleSpeed: Double = 0.0,
    val accStatus: Int = 0,
    val airConditioningHairRatings: Int = 0,
    /** 本车开/关都见过 0，airModel 枚举未核实，只回读原始值。 */
    val airConditioningHairDirection: Int = 0,
    val airNestedStatus: Int = 0,
    val frontDefrosterSwitch: Int = 0,
    val rearDefrosterSwitch: Int = 0,
    /** `0`=开，`1`=关。缺省按关，避免首帧误亮。 */
    val airPurifierStatus: Int = IovSignals.Purifier.OFF,
    val acPlanHm: String = "",
    val acPlanTemp: String = "",
    val acPlanTaskId: String = "",
    val acPlanWeeks: String = "1,2,3,4,5,6,7",
    val leftAnteriorWindowDegree: Double = 0.0,
    val rightAnteriorWindowDegree: Double = 0.0,
    val leftRearWindowDegree: Double = 0.0,
    val rightRearWindowDegree: Double = 0.0,
    val energyTrunk: Int = 0,
    val slowChargeRatio: Int? = null,
    val fastChargeRatio: Int? = null,
    val emissionKg: String = "",
    val bleConnected: Boolean = false,
    /** 车辆健康。全部来自 `car/data` 的国标报警位与电池组读数，见 [VehicleHealth]。 */
    val health: VehicleHealth = VehicleHealth(),
    val syncedAt: String = "尚未同步",
    val stale: Boolean = true,
) {
    /**
     * 门锁状态：0=LOCKED，1=UNLOCKED，主驾锁 == 1 时视为未锁。
     */
    val doorsLocked: Boolean
        get() = driverDoorLock != IovSignals.DoorLock.UNLOCKED

    /**
     * 车窗状态：离散值 == 1 或开度 >= 0.02 视为开启。
     */
    val windowsClosed: Boolean
        get() = !windowsOpen

    val windowsOpen: Boolean
        get() = diverWindow == IovSignals.Window.OPEN ||
            passengerWindow == IovSignals.Window.OPEN ||
            leftRearWindow == IovSignals.Window.OPEN ||
            rightRearWindow == IovSignals.Window.OPEN ||
            leftAnteriorWindowDegree >= IovSignals.Window.DEGREE_OPEN ||
            rightAnteriorWindowDegree >= IovSignals.Window.DEGREE_OPEN ||
            leftRearWindowDegree >= IovSignals.Window.DEGREE_OPEN ||
            rightRearWindowDegree >= IovSignals.Window.DEGREE_OPEN

    val sunroofOpen: Boolean
        get() = sunroof == IovSignals.Window.OPEN

    val trunkOpen: Boolean
        get() = trunk == IovSignals.Door.OPEN || energyTrunk in 1..4

    /**
     * 车在动。云端车况最多滞后十几秒且无实时推送，所以这个判据只能挡住
     * **明显**在开的车，挡不住「刚被人开走、云端还是 0」的竞态。别当安全保证用。
     */
    val moving: Boolean
        get() = vehicleSpeed > 0.0

    /** 上电。沿用 [airOn] 里已经在用的 `powerStatusFeedBack in 2..3`，再认一个 ACC。 */
    val poweredOn: Boolean
        get() = powerStatusFeedBack in 2..3 || accStatus == 1

    /**
     * 新能源首页：`frontReqWindLevel != 0`。
     * 空调页 platformType==0 走 `isAirOpen`：上电反馈 2/3 且出风量 > 0。
     * 另认 `airStatus` 与嵌套 `air.status`。
     */
    val airOn: Boolean
        get() = airStatus == 1 ||
            airNestedStatus == 1 ||
            frontReqWindLevel != 0 ||
            (powerStatusFeedBack in 2..3 && airConditioningHairRatings > 0)

    /** 车况回的是 `24.0` 这类浮点串，本车只认整度，展示时去掉假小数；无效占位值返回空串。 */
    val airTempText: String
        get() = normalizeAirTemperature(airConditioningSetTemperature)?.toString().orEmpty()

    val hasFix: Boolean get() = lat != 0.0 && lng != 0.0

    val lfSeatUi: Int get() = IovSignals.Seat.uiLevel(lfSeat)
    val rfSeatUi: Int get() = IovSignals.Seat.uiLevel(rfSeat)
    val lfSeatVentUi: Int get() = IovSignals.Seat.uiLevel(lfSeatVent)
    val rfSeatVentUi: Int get() = IovSignals.Seat.uiLevel(rfSeatVent)
    val airFanUi: Int get() = IovSignals.AirFan.uiLevel(airConditioningHairRatings)
    val frontDefrostOn: Boolean get() = frontDefrosterSwitch == IovSignals.Defrost.ON
    val rearDefrostOn: Boolean get() = rearDefrosterSwitch == IovSignals.Defrost.ON
    val purifierOn: Boolean get() = IovSignals.Purifier.uiOn(airPurifierStatus)

    val healthKnown: Boolean get() = health.synced

    val healthOk: Boolean get() = health.allClear

    /** 充电状态以 `batteryChargeStatus` 字段为准，不是 `chargeStatus`。 */
    val charging: Boolean get() = batteryChargeStatus == IovSignals.Charge.CHARGING

    val gunConnected: Boolean
        get() = acChargeGunConnectionState == IovSignals.Gun.OPEN ||
            dcChargeGunConnectionState == IovSignals.Gun.OPEN ||
            batteryChargeStatus == IovSignals.Charge.CABLE

    val chargeLabel: String
        get() = when {
            charging -> IovSignals.Charge.label(IovSignals.Charge.CHARGING)
            gunConnected && batteryChargeStatus == IovSignals.Charge.UNCHARGED -> "已插枪"
            else -> IovSignals.Charge.label(batteryChargeStatus)
        }

    /** 是否具备燃油系统（增程/燃油）：以服务端返回有效油续航 `remainedOilMile >= 0` 为准。 */
    val hasFuel: Boolean
        get() = remainedOilMile >= 0

    /** 综合续航：增程车为电续航 + 油续航，纯电车保持电续航不变。 */
    val totalRangeMile: Int
        get() = if (hasFuel) {
            remainedPowerMile.coerceAtLeast(0) + remainedOilMile.coerceAtLeast(0)
        } else {
            remainedPowerMile
        }

    /** 剩余油量百分比（增程车有效），没有有效读数时返回 null。 */
    val fuelPercent: Int?
        get() = when {
            !hasFuel -> null
            remainingFuel in 0..100 -> remainingFuel
            fuelLeftover > 0.0 && fuelLeftover <= 100.0 -> fuelLeftover.toInt()
            else -> null
        }

    /** 预约充电窗口文本：无结束时刻显示「充满结束」，未同步时为空。 */
    val chargeWindowText: String
        get() {
            if (!chargeTasksSynced) return ""
            val start = chargeStartHm.ifBlank { "00:00" }
            return if (chargeUntilFull || chargeStopHm.isBlank()) "$start-充满结束"
            else "$start-$chargeStopHm"
        }
}

data class BoundCar(
    val carId: String,
    val vin: String = "",
    val plate: String = "",
    val carName: String = "",
    val seriesName: String = "",
    val isNev: Boolean = true,
)

/** 账号下可切换的车辆条目（来自社区车辆列表，合并个人资料兜底）。 */
data class MemberVehicle(
    val vin: String,
    val seriesName: String = "",
    val modelName: String = "",
    val series: String = "",
    val plate: String = "",
    val isDefault: Boolean = false,
    val isOwner: Boolean = false,
    val isAuthorized: Boolean = false,
) {
    /** 登记车主或钥匙分享授权的车型通常支持远程车控。 */
    val supportsControl: Boolean get() = isOwner || isAuthorized

    val displayTitle: String
        get() = formatModelTitle(
            seriesName = seriesName,
            modelName = modelName,
            series = series,
        ).ifBlank { "未命名车辆" }

    val shortVin: String
        get() = if (vin.length >= 6) "VIN 尾号 ${vin.takeLast(6)}" else vin

    val subtitle: String
        get() = buildList {
            if (plate.isNotBlank()) add(plate)
            if (shortVin.isNotBlank()) add(shortVin)
        }.joinToString(" · ")
}
