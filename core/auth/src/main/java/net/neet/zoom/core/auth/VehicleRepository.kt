package net.neet.zoom.core.auth

import android.content.Context
import android.location.Geocoder
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import net.neet.zoom.core.common.Diag
import net.neet.zoom.core.common.Outcome
import net.neet.zoom.core.model.EngineReading
import net.neet.zoom.core.model.HealthFault
import net.neet.zoom.core.model.HealthFlag
import net.neet.zoom.core.model.IovSignals
import net.neet.zoom.core.model.PackReading
import net.neet.zoom.core.model.Session
import net.neet.zoom.core.model.TyreReading
import net.neet.zoom.core.model.VehicleHealth
import net.neet.zoom.core.model.VehicleSnapshot
import net.neet.zoom.core.model.hmOf
import net.neet.zoom.core.model.normalizeAirTemperature
import net.neet.zoom.core.model.splitAirTemperature
import net.neet.zoom.core.model.weeksLabel
import net.neet.zoom.core.network.client.IovClient
import net.neet.zoom.core.network.json.bool
import net.neet.zoom.core.network.json.dataList
import net.neet.zoom.core.network.json.deepDouble
import net.neet.zoom.core.network.json.deepInt
import net.neet.zoom.core.network.json.deepStr
import net.neet.zoom.core.network.json.int
import net.neet.zoom.core.network.json.obj
import net.neet.zoom.core.network.json.str
import net.neet.zoom.core.network.json.strAny
import net.neet.zoom.core.network.json.unwrapData
import net.neet.zoom.core.network.json.unwrapDeep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VehicleRepository @Inject constructor(
    private val client: IovClient,
    private val store: SessionStore,
    private val mqtt: VdpMqttClient,
    @ApplicationContext private val context: Context,
) {
    @Volatile
    private var cachedGeoKey: String = ""

    @Volatile
    private var cachedGeoAddr: String = ""

    suspend fun disconnectMqtt() = mqtt.disconnect()

    /**
     * 车况和定位、三条预约任务互不依赖，一起发。
     * 老款车走 HTTP `car/data`；激光版（`J90K-26CY2` / `netLinkCar=0`）或 HTTP 返回「尚无车况信息」时
     * 自动走 VDP MQTT 通道。
     */
    suspend fun refresh(): Outcome<VehicleSnapshot> = coroutineScope {
        val session = store.current() ?: return@coroutineScope Outcome.Err("未登录")
        if (session.token.isBlank() || session.carId.isBlank()) {
            return@coroutineScope Outcome.Err("未绑定车辆")
        }
        if (session.useMqttCondition) {
            val snapshot = when (val m = mqtt.fetchCondition(session)) {
                is Outcome.Ok -> mapCondition(m.value, fromMqtt = true)
                is Outcome.Err -> return@coroutineScope m
            }
            return@coroutineScope Outcome.Ok(snapshot.withGeocodedAddressIfNeeded())
        }
        val location = async { fetchLocation(session) }
        val tasks = async { fetchTasks(session) }
        val httpRes = client.postForm(
            "/app-third/api/car/data",
            mapOf(
                "carId" to session.carId,
                "token" to session.token,
                "keys" to "*",
                // 网关要求固定传 "0"
                "isNev" to "0",
            ),
        )
        val snapshot = when (httpRes) {
            is Outcome.Ok -> mapCondition(httpRes.value, fromMqtt = false)
            is Outcome.Err -> {
                if (httpRes.code == "1" && session.iovReady) {
                    Diag.i("car", "http car/data code=1 fallback to mqtt")
                    when (val m = mqtt.fetchCondition(session)) {
                        is Outcome.Ok -> mapCondition(m.value, fromMqtt = true)
                        is Outcome.Err -> {
                            location.cancel()
                            tasks.cancel()
                            return@coroutineScope m
                        }
                    }
                } else {
                    location.cancel()
                    tasks.cancel()
                    return@coroutineScope httpRes
                }
            }
        }
        val merged = snapshot.withLocation(location.await()).withBatteryTasks(tasks.await())
        Outcome.Ok(merged.withGeocodedAddressIfNeeded())
    }

    private suspend fun fetchLocation(session: Session): Outcome<JsonObject> = client.get(
        "/app-third/api/car/location",
        mapOf("token" to session.token, "carId" to session.carId, "mapType" to "GCJ02"),
    )

    private fun VehicleSnapshot.withLocation(loc: Outcome<JsonObject>): VehicleSnapshot {
        val snapshot = this
        val data = unwrapData((loc as? Outcome.Ok)?.value ?: return snapshot)
        val address = data.deepStr("address", "addr")
        val gpsTime = data.deepStr("gpsTime")
        val valid = data.deepInt("validGps")
        val lat = data.deepDouble("lat", "latitude")
        val lng = data.deepDouble("lng", "longitude")
        if (address.isBlank() && gpsTime.isBlank()) return snapshot
        return snapshot.copy(
            address = address.ifBlank { snapshot.address },
            gpsTime = gpsTime.ifBlank { snapshot.gpsTime },
            validGps = if (data.containsKey("validGps") || data.deepStr("validGps").isNotBlank()) valid else snapshot.validGps,
            lat = if (lat != 0.0) lat else snapshot.lat,
            lng = if (lng != 0.0) lng else snapshot.lng,
        )
    }

    private suspend fun VehicleSnapshot.withGeocodedAddressIfNeeded(): VehicleSnapshot {
        if (!hasFix || (address.isNotBlank() && address != "定位未同步")) return this
        val key = "%.3f,%.3f".format(Locale.US, lat, lng)
        if (key == cachedGeoKey && cachedGeoAddr.isNotBlank()) {
            return copy(address = cachedGeoAddr, validGps = 1)
        }
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                val list = Geocoder(context, Locale.CHINA).getFromLocation(lat, lng, 1)
                val first = list?.firstOrNull() ?: return@runCatching ""
                val full = first.getAddressLine(0).orEmpty().trim()
                if (full.isNotBlank()) full
                else listOfNotNull(first.adminArea, first.locality, first.subLocality, first.thoroughfare, first.featureName)
                    .joinToString("")
            }.getOrDefault("")
        }
        if (resolved.isNotBlank()) {
            cachedGeoKey = key
            cachedGeoAddr = resolved
            return copy(address = resolved, validGps = 1)
        }
        return copy(validGps = 1)
    }

    private fun mapCondition(root: JsonObject, fromMqtt: Boolean = false): VehicleSnapshot {
        val d = unwrapDeep(root)
        val milg = d.obj("resiMilgInfo")
        val remain = d.deepStr("remainedPowerMile", "remainPowerMile", "remainMile")
            .toFloatOrNull()?.toInt()
            ?: milg?.strAny("vcuResiMilg", "resiMilg")?.toFloatOrNull()?.toInt()
            ?: d.deepInt("remainPower", "remainedPowerMile")
        val oilMile = d.deepStr("remainedOilMile", "remainOilMile")
            .toFloatOrNull()?.toInt()
            ?: -1
        val remainingFuel = d.deepStr("remainingFuel")
            .toFloatOrNull()?.toInt()
            ?: -1
        val fuelLeftover = d.deepDouble("fuelLeftover")
        val soc = d.deepInt("socDsp", default = d.str("soc").toFloatOrNull()?.toInt() ?: 0)
        val wheelRaw = d.deepStr("steeringWheelHeating", "wheelHeat")
        val wheelOn = when (wheelRaw) {
            "0" -> 1
            "1" -> 0
            else -> d.deepInt("steeringWheelHeating", "wheelHeat")
        }
        // 门锁状态：0=LOCKED，1=UNLOCKED。首页以主驾锁为准同步到四门。
        val driverLock = d.deepInt("driverDoorLock", "leftFrontDoorLock")
        val lockSts = if (driverLock == 1) 1 else 0
        val validGpsRaw = d.deepStr("validGps", "mValidGps")
        val lat = d.deepDouble("lat", "latitude")
        val lng = d.deepDouble("lng", "longitude")
        val validGps = when {
            validGpsRaw.equals("true", true) -> 1
            validGpsRaw.equals("false", true) -> 0
            lat != 0.0 && lng != 0.0 -> 1
            else -> d.deepInt("validGps", "mValidGps")
        }
        val frontWind = d.deepInt("frontReqWindLevel")
        val hairRatings = d.deepInt("airConditioningHairRatings")
        // MQTT 通道静止关空调时 `airStatus` 也会报 1，仅按出风档位判断开关，避免误亮。
        val airSts = if (fromMqtt) {
            if (frontWind != 0 || hairRatings > 0) 1 else 0
        } else {
            d.deepInt("airStatus")
        }
        val drvWin = if (fromMqtt) {
            d.deepInt("diverWindowMQTT", "diverWindow", "driverWindow", "leftFrontWindow")
        } else {
            d.deepInt("diverWindow", "driverWindow", "leftFrontWindow", "diverWindowMQTT")
        }
        val psgWin = if (fromMqtt) {
            d.deepInt("passengerWindowMQTT", "passengerWindow")
        } else {
            d.deepInt("passengerWindow", "passengerWindowMQTT")
        }
        val lrWin = if (fromMqtt) {
            d.deepInt("leftRearWindowMQTT", "leftRearWindow")
        } else {
            d.deepInt("leftRearWindow", "leftRearWindowMQTT")
        }
        val rrWin = if (fromMqtt) {
            d.deepInt("rightRearWindowMQTT", "rightRearWindow")
        } else {
            d.deepInt("rightRearWindow", "rightRearWindowMQTT")
        }
        // MQTT 通道车窗开度为 0..100 百分比且关闭态可能带 0.5~2 的微抖，以 *WindowMQTT 离散位为准。
        fun mqttWinDeg(win: Int, key: String): Double =
            if (!fromMqtt) d.deepDouble(key)
            else if (win == IovSignals.Window.OPEN) (d.deepDouble(key) / 100.0).coerceIn(0.0, 1.0)
            else 0.0
        val rawAirTemp = d.deepStr("airConditioningSetTemperature", "airTemp")
            .ifBlank { d.obj("air")?.str("temperature").orEmpty() }
        if (rawAirTemp.isNotBlank() && normalizeAirTemperature(rawAirTemp) == null) {
            Diag.w("car", "airTemp out-of-range raw=$rawAirTemp fromMqtt=$fromMqtt")
        }
        return VehicleSnapshot(
            socDsp = soc,
            remainedPowerMile = remain,
            remainedOilMile = oilMile,
            remainingFuel = remainingFuel,
            fuelLeftover = fuelLeftover,
            totalOdometer = d.deepStr("totalOdometer", "odometer", "totalOdo").ifBlank { "—" },
            preSetChargeSoc = d.deepStr("preSetChargeSoc").toIntOrNull()
                ?: d.deepInt("preSetChargeSoc"),
            driverDoorLock = lockSts,
            passengerDoorLock = lockSts,
            leftRearDoorLock = lockSts,
            rightRearDoorLock = lockSts,
            diverWindow = drvWin,
            passengerWindow = psgWin,
            leftRearWindow = lrWin,
            rightRearWindow = rrWin,
            sunroof = d.deepInt("sunroof"),
            trunk = d.deepInt("trunk"),
            energyTrunk = d.deepInt("energytrunk", "energyTrunk"),
            airStatus = airSts,
            airNestedStatus = d.obj("air")?.int("status") ?: 0,
            airConditioningSetTemperature = rawAirTemp,
            vehicleTemperature = d.deepStr("vehicleTemperature", "insideTemp"),
            frontReqWindLevel = frontWind,
            powerStatusFeedBack = d.deepInt("powerStatusFeedBack", "BCM_PowerStatusFeedback"),
            vehicleSpeed = d.deepDouble("vehicleSpeed", "speed"),
            accStatus = d.deepInt("accStatus"),
            airConditioningHairRatings = hairRatings,
            airConditioningHairDirection = d.deepInt("airConditioningHairDirection"),
            frontDefrosterSwitch = d.deepInt("frontDefrosterSwitch", "frontDefrostStatus"),
            rearDefrosterSwitch = d.deepInt("rearDefrosterSwitch"),
            airPurifierStatus = d.deepStr("airPurifierStatus").toIntOrNull()
                ?: IovSignals.Purifier.OFF,
            batteryChargeStatus = d.deepInt("batteryChargeStatus"),
            chargeStatus = d.deepInt("batteryChargeStatus", "chargeStatus"),
            acChargeGunConnectionState = d.deepInt(
                "acChargeGunConnectionState",
                "chargeGunConnectionState",
                "gunConnectionState",
            ),
            dcChargeGunConnectionState = d.deepInt("dcDhargeGunConnectionState", "dcChargeGunConnectionState"),
            engineStatus = d.deepInt("engineStatus"),
            validGps = validGps,
            gpsTime = d.deepStr("gpsTime").ifBlank { "—" },
            address = d.deepStr("address", "addr").ifBlank { "定位未同步" },
            lat = lat,
            lng = lng,
            lfSeat = d.deepInt("driverSeatHeatStatus", "lfSeatStatus", "lfSeat"),
            rfSeat = d.deepInt("passengerSeatHeatStatus", "rfSeatStatus", "rfSeat"),
            lfSeatVent = d.deepInt("driverSeatAirStatus", "lfSeatAirStatus"),
            rfSeatVent = d.deepInt("passengerSeatAirStatus", "rfSeatAirStatus"),
            wheelHeat = wheelOn,
            sentry = if (
                IovSignals.Sentry.uiOn(
                    switchSts = d.deepInt("sentryModeSwitchSts"),
                    activeSts = d.deepInt("sentryModeActiveSts"),
                )
            ) IovSignals.Sentry.ON else IovSignals.Sentry.OFF,
            sentryFromCloud = listOf(
                "sentryModeSwitchSts",
                "sentryModeActiveSts",
                "sentry",
                "sentryMode",
                "sentinelMode",
                "sentryStatus",
            ).any { d.containsKey(it) },
            sentryLv = d.deepInt("SentryModeSensitivity", "sentryLv", "sentryLevel", "sentinelLv", default = 1),
            valley = d.deepInt("valley", "reserveCharge"),
            acPlan = d.deepInt("acPlan", "reserveAir"),
            chargeStartHm = hmOf(d.deepStr("chargeStarttime")),
            chargeStopHm = hmOf(d.deepStr("chargeStoptime")),
            chargeUntilFull = hmOf(d.deepStr("chargeStoptime")).isBlank(),
            chargeReserveOn = d.deepStr("chargeReservationStatus") == "1" ||
                d.deepInt("chargeReservationStatus") == 1,
            chargePower = IovSignals.Charge.powerLabel(
                IovSignals.Charge.powerKw(
                    chargeVoltage = d.deepDouble("chargeVoltageVal"),
                    chargeCurrent = d.deepDouble("chargeCurrentVal"),
                    acExternal = d.deepDouble("acPowerExternalVal"),
                ),
            ),
            remainChargeTime = IovSignals.Charge.remainLabel(d.deepInt("chargDeltMins")),
            leftAnteriorWindowDegree = mqttWinDeg(drvWin, "leftAnteriorWindowDegree"),
            rightAnteriorWindowDegree = mqttWinDeg(psgWin, "rightAnteriorWindowDegree"),
            leftRearWindowDegree = mqttWinDeg(lrWin, "leftRearWindowDegree"),
            rightRearWindowDegree = mqttWinDeg(rrWin, "rightRearWindowDegree"),
            health = mapHealth(
                d,
                hasFuel = oilMile >= 0 || remainingFuel > 0 || fuelLeftover > 0.0,
            ),
            stale = false,
            syncedAt = now(),
        )
    }

    private class Tasks(
        val charged: Outcome<JsonObject>,
        val heated: Outcome<JsonObject>,
        val aired: Outcome<JsonObject>,
    )

    private suspend fun fetchTasks(session: Session): Tasks = coroutineScope {
        val q = mapOf(
            "token" to session.token,
            "carId" to session.carId,
            "isNev" to "0",
        )
        val charged = async { client.get("/app-third/api/control/charge-tasks", q) }
        val heated = async { client.get("/app-third/api/control/battery-heating-tasks", q) }
        // 预约空调任务列表可能有多条，只取第一条展示在界面上。
        val aired = async { client.get("/app-third/api/control/air-tasks", q) }
        Tasks(charged.await(), heated.await(), aired.await())
    }

    private fun VehicleSnapshot.withBatteryTasks(tasks: Tasks): VehicleSnapshot {
        val charged = tasks.charged
        val heated = tasks.heated
        val aired = tasks.aired
        var out = this
        when (val r = charged) {
            is Outcome.Ok -> {
                val task = r.value.dataList().firstOrNull()
                out = if (task != null) {
                    out.mergeChargeTask(task).copy(chargeTasksSynced = true)
                } else {
                    out.copy(
                        chargeTasksSynced = true,
                        chargeReserveOn = false,
                        chargeStartHm = "",
                        chargeStopHm = "",
                        chargeUntilFull = true,
                        valleyText = "",
                    )
                }
            }
            is Outcome.Err -> out = out.copy(chargeTasksSynced = false)
        }
        when (val r = heated) {
            is Outcome.Ok -> {
                val task = r.value.dataList().firstOrNull()
                out = if (task != null) {
                    out.mergeHeatTask(task).copy(batteryHeatSynced = true)
                } else {
                    out.copy(batteryHeatSynced = true, batteryHeatOn = false, batteryHeatHm = "")
                }
            }
            is Outcome.Err -> out = out.copy(batteryHeatSynced = false)
        }
        when (val r = aired) {
            is Outcome.Ok -> {
                val task = r.value.dataList().firstOrNull()
                out = if (task != null) {
                    out.mergeAirTask(task).copy(acPlanSynced = true)
                } else {
                    out.copy(acPlanSynced = true, acPlan = 0, acPlanText = "", acPlanTaskId = "")
                }
            }
            is Outcome.Err -> out = out.copy(acPlanSynced = false)
        }
        return out
    }

    private fun VehicleSnapshot.mergeChargeTask(task: JsonObject): VehicleSnapshot {
        val start = hmOf(task.str("timeHour")).ifBlank { hmOf(task.str("startTime")) }
        val stop = hmOf(task.str("endTimeHour")).ifBlank { hmOf(task.str("stopTime")) }
        val untilFull = stop.isBlank()
        val window = if (untilFull) "${start.ifBlank { "00:00" }}-充满结束" else "${start.ifBlank { "00:00" }}-$stop"
        return copy(
            chargeReserveOn = task.bool("active"),
            chargeStartHm = start,
            chargeStopHm = stop,
            chargeUntilFull = untilFull,
            chargeTaskId = task.str("taskId", "id"),
            chargeWeeks = task.str("weeks").ifBlank { "1,2,3,4,5,6,7" },
            valley = if (task.bool("active")) 1 else 0,
            valleyText = window,
        )
    }

    /** 空调预约字段：`active/taskId/airTemperature/airTempSupplement/timeHour/weeks`。 */
    private fun VehicleSnapshot.mergeAirTask(task: JsonObject): VehicleSnapshot {
        val hm = hmOf(task.str("timeHour"))
        val weeks = task.str("weeks")
        val temp = splitAirTemperature(task.str("airTemperature")).first
        val on = task.bool("active")
        return copy(
            acPlan = if (on) 1 else 0,
            acPlanHm = hm,
            acPlanTemp = temp,
            acPlanTaskId = task.str("taskId", "id"),
            acPlanWeeks = weeks,
            acPlanText = if (hm.isBlank()) "" else "$hm · ${weeksLabel(weeks)} · $temp°",
        )
    }

    private fun VehicleSnapshot.mergeHeatTask(task: JsonObject): VehicleSnapshot {
        val hm = hmOf(task.str("timeHour")).ifBlank { hmOf(task.str("stopTime")) }
        return copy(
            batteryHeatOn = task.bool("active"),
            batteryHeatHm = hm,
            batteryHeatTaskId = task.str("taskId", "id"),
        )
    }

    /**
     * 健康数据直接从车况里取，不再单独请求。
     * `qy-cell-manage/fault-info` 在当前网关返回 404。
     */
    private fun mapHealth(d: JsonObject, hasFuel: Boolean = false): VehicleHealth {
        val gbAlarm = decodeGbAlarm(d.deepStr("alarmData"))
        val gbExtremum = decodeGbExtremum(d.deepStr("maxMinValue"))
        val gbPackVolt = decodeGbPackVoltage(d.deepStr("nevChargeSystemVoltageDtoList"))

        val flatAlarmMap = ALARM_FLAGS.mapNotNull { (key, label) ->
            val raw = d.deepStr(key)
            if (raw.isBlank()) null else key to HealthFlag(label, key, raw.toIntOrNull() ?: d.deepInt(key))
        }.toMap()
        val alarms = if (gbAlarm != null) {
            val merged = LinkedHashMap<String, HealthFlag>()
            gbAlarm.alarms.forEach { merged[it.key] = it }
            flatAlarmMap.forEach { (k, v) -> merged[k] = v }
            merged.values.toList()
        } else {
            flatAlarmMap.values.toList()
        }

        val flatFaults = FAULT_GROUPS.mapNotNull { (label, keys) ->
            if (!hasFuel && label == FAULT_ENGINE) return@mapNotNull null
            val count = d.deepStr(keys.first)
            if (count.isBlank()) null
            else HealthFault(label, count.toIntOrNull() ?: 0, d.deepStr(keys.second))
        }
        val faults = flatFaults.ifEmpty {
            gbAlarm?.faults.orEmpty().filter { hasFuel || it.label != FAULT_ENGINE }
        }

        val tyres = TYRES.mapNotNull { (label, keys) ->
            val kpa = d.deepStr(keys.first)
            if (kpa.isBlank()) null
            else TyreReading(label, kpa.toFloatOrNull()?.toInt() ?: 0, d.deepInt(keys.second) != 0)
        }
        val flatCellMax = d.deepDouble("maxVoltageBattery")
        val flatCellMin = d.deepDouble("minVoltageBattery")
        val flatTempMax = d.deepStr("maxTemperatureValue").toIntOrNull()
        val flatTempMin = d.deepStr("minTemperatureValue").toIntOrNull()
        val flatTotalVolt = d.deepDouble("totalVoltage")
        val flatTotalCurr = d.deepStr("totalCurrent").toDoubleOrNull()
        val pack = PackReading(
            cellMaxVolt = if (flatCellMax > 0.0) flatCellMax else gbExtremum?.cellMaxVolt ?: 0.0,
            cellMinVolt = if (flatCellMin > 0.0) flatCellMin else gbExtremum?.cellMinVolt ?: 0.0,
            tempMax = flatTempMax ?: gbExtremum?.tempMax ?: 0,
            tempMin = flatTempMin ?: gbExtremum?.tempMin ?: 0,
            insulationKohm = d.deepInt("insulateResistance"),
            totalVolt = if (flatTotalVolt > 0.0) flatTotalVolt else gbPackVolt?.first ?: 0.0,
            totalCurrent = flatTotalCurr ?: gbPackVolt?.second ?: 0.0,
            auxVolt = d.deepDouble("batteryVoltage"),
        )
        val engine = if (hasFuel) {
            val rpm = d.deepStr("engineSpeed").toFloatOrNull()?.toInt() ?: 0
            val running = d.deepInt("engineStatus") == 1 || rpm > 0
            val runKm = d.deepStr("engineRunMileage").toFloatOrNull()?.toInt() ?: 0
            val waterTemp = d.deepStr("engineWaterTemp").toDoubleOrNull()
            val fuel100 = d.deepStr("fuelConsumption100km").toDoubleOrNull() ?: 0.0
            EngineReading(
                running = running,
                rpm = rpm,
                runMileageKm = runKm,
                waterTempC = waterTemp,
                fuelPer100Km = fuel100,
            ).takeIf { it.hasData }
        } else {
            null
        }
        val level = d.deepStr("maxAlarmLevel").toIntOrNull()
            ?: gbAlarm?.maxLevel
            ?: VehicleHealth.INVALID
        return VehicleHealth(
            synced = alarms.isNotEmpty() || tyres.isNotEmpty() || pack.hasData || engine != null,
            maxAlarmLevel = level,
            alarms = alarms,
            faults = faults,
            tyres = tyres,
            pack = pack.takeIf { it.hasData },
            engine = engine,
            maintainKm = d.deepInt("maintainMileageRemaind"),
            maintainDays = d.deepInt("leaveMaintainDay"),
        )
    }

    private data class GbAlarmParsed(
        val maxLevel: Int,
        val alarms: List<HealthFlag>,
        val faults: List<HealthFault>,
    )

    private data class GbExtremumParsed(
        val cellMaxVolt: Double,
        val cellMinVolt: Double,
        val tempMax: Int,
        val tempMin: Int,
    )

    /** 解码 MQTT 车况里的 GB/T 32960.3 报警数据（`alarmData` Base64）。 */
    private fun decodeGbAlarm(b64: String): GbAlarmParsed? {
        if (b64.isBlank()) return null
        val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: return null
        if (bytes.size < 5) return null
        val maxLevel = bytes[0].toInt() and 0xFF
        val bits = ((bytes[1].toInt() and 0xFF) shl 24) or
            ((bytes[2].toInt() and 0xFF) shl 16) or
            ((bytes[3].toInt() and 0xFF) shl 8) or
            (bytes[4].toInt() and 0xFF)
        val alarms = GB_ALARM_BITS.map { (bit, key, label) ->
            HealthFlag(label = label, key = key, raw = (bits ushr bit) and 1)
        }
        val faultLabels = listOf("动力电池", "驱动电机", FAULT_ENGINE, "其他")
        val faults = mutableListOf<HealthFault>()
        var pos = 5
        for (label in faultLabels) {
            if (pos >= bytes.size) break
            val cnt = bytes[pos++].toInt() and 0xFF
            if (cnt >= 0xFE) {
                faults += HealthFault(label, 0, "")
                continue
            }
            val codes = mutableListOf<String>()
            repeat(cnt) {
                if (pos + 4 <= bytes.size) {
                    val code = ((bytes[pos].toInt() and 0xFF) shl 24) or
                        ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                        ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                        (bytes[pos + 3].toInt() and 0xFF)
                    codes += "0x%08X".format(Locale.US, code)
                    pos += 4
                }
            }
            faults += HealthFault(label, cnt, codes.joinToString(", "))
        }
        return GbAlarmParsed(maxLevel = maxLevel, alarms = alarms, faults = faults)
    }

    /** 解码 MQTT 车况里的 GB/T 32960.3 极值数据（`maxMinValue` Base64，14 字节）。 */
    private fun decodeGbExtremum(b64: String): GbExtremumParsed? {
        if (b64.isBlank()) return null
        val b = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: return null
        if (b.size < 14) return null
        val maxMv = u16(b, 2)
        val minMv = u16(b, 6)
        val maxT = b[10].toInt() and 0xFF
        val minT = b[13].toInt() and 0xFF
        val cellMax = if (maxMv in 1..0xFFFD) maxMv / 1000.0 else 0.0
        val cellMin = if (minMv in 1..0xFFFD) minMv / 1000.0 else 0.0
        val tMax = if (maxT < 0xFE) maxT - 40 else 0
        val tMin = if (minT < 0xFE) minT - 40 else 0
        if (cellMax <= 0.0 && cellMin <= 0.0 && tMax == 0 && tMin == 0) return null
        return GbExtremumParsed(cellMaxVolt = cellMax, cellMinVolt = cellMin, tempMax = tMax, tempMin = tMin)
    }

    /** 解码 MQTT 车况里的 GB/T 32960.3 单体电压包头（`nevChargeSystemVoltageDtoList`）取总压/总流。 */
    private fun decodeGbPackVoltage(b64: String): Pair<Double, Double>? {
        if (b64.isBlank()) return null
        val b = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: return null
        if (b.size < 6 || (b[0].toInt() and 0xFF) < 1) return null
        val rawV = u16(b, 2)
        val rawI = u16(b, 4)
        val volt = if (rawV in 1..0xFFFD) rawV / 10.0 else 0.0
        val curr = if (rawI in 0..0xFFFD) (rawI - 10_000) / 10.0 else 0.0
        if (volt <= 0.0) return null
        return volt to curr
    }

    private fun u16(b: ByteArray, offset: Int): Int =
        ((b[offset].toInt() and 0xFF) shl 8) or (b[offset + 1].toInt() and 0xFF)

    private fun now(): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    private companion object {
        /** GB/T 32960.3 报警标志位，`0` = 正常。字段名以车况样本为准。 */
        val ALARM_FLAGS = listOf(
            "batteryAlarm" to "电池高温报警",
            "temperatureDifferenceAlarm" to "温度差异报警",
            "batteryConsistencyDifferenceAlarm" to "单体一致性差报警",
            "insulationAlarm" to "绝缘报警",
            "socLowAlarm" to "SOC 低报警",
            "socHighAlarm" to "SOC 过高报警",
            "socJumpAlarm" to "SOC 跳变报警",
            "singleBatteryOverVoltageAlarm" to "单体过压报警",
            "singleBatteryUnderVoltageAlarm" to "单体欠压报警",
            "batteryVoltageError" to "电池电压异常",
            "vehicleStorageDeviceOvervoltageAlarm" to "储能装置过压报警",
            "vehicleStorageDeviceUndervoltageAlarm" to "储能装置欠压报警",
            "vehiclePureDeviceTypeOvercharge" to "储能装置过充报警",
            "rechargeableStorageDeviceMismatchAlarm" to "储能系统不匹配报警",
            "driveMotorTemperatureAlarm" to "驱动电机温度报警",
            "driveMotorControllerTemperatureAlarm" to "电机控制器温度报警",
            "dcdcStatusAlarm" to "DC-DC 状态报警",
            "dcdcTemperatureAlarm" to "DC-DC 温度报警",
            "highVoltageInterlockStateAlarm" to "高压互锁报警",
            "brakeSystemAlarm" to "制动系统报警",
        )

        /** GB/T 32960.3 表 17 通用报警标志位位序（bit 0..18）。 */
        val GB_ALARM_BITS = listOf(
            Triple(0, "temperatureDifferenceAlarm", "温度差异报警"),
            Triple(1, "batteryAlarm", "电池高温报警"),
            Triple(2, "vehicleStorageDeviceOvervoltageAlarm", "储能装置过压报警"),
            Triple(3, "vehicleStorageDeviceUndervoltageAlarm", "储能装置欠压报警"),
            Triple(4, "socLowAlarm", "SOC 低报警"),
            Triple(5, "singleBatteryOverVoltageAlarm", "单体过压报警"),
            Triple(6, "singleBatteryUnderVoltageAlarm", "单体欠压报警"),
            Triple(7, "socHighAlarm", "SOC 过高报警"),
            Triple(8, "socJumpAlarm", "SOC 跳变报警"),
            Triple(9, "rechargeableStorageDeviceMismatchAlarm", "储能系统不匹配报警"),
            Triple(10, "batteryConsistencyDifferenceAlarm", "单体一致性差报警"),
            Triple(11, "insulationAlarm", "绝缘报警"),
            Triple(12, "dcdcTemperatureAlarm", "DC-DC 温度报警"),
            Triple(13, "brakeSystemAlarm", "制动系统报警"),
            Triple(14, "dcdcStatusAlarm", "DC-DC 状态报警"),
            Triple(15, "driveMotorControllerTemperatureAlarm", "电机控制器温度报警"),
            Triple(16, "highVoltageInterlockStateAlarm", "高压互锁报警"),
            Triple(17, "driveMotorTemperatureAlarm", "驱动电机温度报警"),
            Triple(18, "vehiclePureDeviceTypeOvercharge", "储能装置过充报警"),
        )

        const val FAULT_ENGINE = "发动机"

        val FAULT_GROUPS = listOf(
            "动力电池" to ("rechargeableStorageDevicesFaultCount" to "rechargeableStorageDevicesFaultCodes"),
            "驱动电机" to ("driveMotorFaultCount" to "driveMotorFaultCodes"),
            FAULT_ENGINE to ("engineFaultCount" to "engineFaultCodes"),
            "其他" to ("otherFaultCount" to "otherFaultCodes"),
        )

        val TYRES = listOf(
            "左前" to ("lfTyrePressure" to "lfPressureWarning"),
            "右前" to ("rfTyrePressure" to "rfPressureWarning"),
            "左后" to ("lrTyrePressure" to "lrPressureWarning"),
            "右后" to ("rrTyrePressure" to "rrPressureWarning"),
        )
    }
}
