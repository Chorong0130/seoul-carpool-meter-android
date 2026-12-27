package com.suin.seoulcarpoolmeter.core

import android.content.*
import android.media.*
import android.os.*
import androidx.core.content.ContextCompat
import com.suin.seoulcarpoolmeter.meter.*
import com.suin.seoulcarpoolmeter.service.MeterService
import kotlinx.coroutines.flow.*
import java.time.LocalTime

enum class MeterMode { IDLE, DRIVE, SIM }

private val zero = FareCalculator.calculate(0.0, 0, 0, NightTier.DAY, false)
    .copy(baseFare = 0, subtotal = 0, totalFare = 0)

data class MeterUiState(
    val mode: MeterMode = MeterMode.IDLE,
    val running: Boolean = false,
    val breakdown: FareBreakdown = zero,
    val speedKmh: Double = 0.0,
    val nightTier: NightTier = NightTier.DAY,
    val outOfSeoul: Boolean = false,
    val outOfSeoulOverride: Boolean = false,
    val gpsWaiting: Boolean = false,
    val simSpeedKmh: Double = 40.0,
    val simMultiplier: Int = 1,
    val simNightOverride: NightTier? = null,
    val simOutOfSeoul: Boolean = false,
    val startedAtMillis: Long = 0L,
    val receipt: FareReceipt? = null,
    val errorMessage: String? = null
)

object MeterCore {
    private val data = MutableStateFlow(MeterUiState())
    val state = data.asStateFlow()
    private lateinit var app: Context
    private val engine = MeterEngine()
    private val handler = Handler(Looper.getMainLooper())
    private var tone: ToneGenerator? = null
    private var lastEffect = -120L
    private val tick = object : Runnable {
        override fun run() {
            val s = data.value
            if (!s.running) return
            if (s.mode == MeterMode.SIM) engine.onSimTick(s.simSpeedKmh, s.simMultiplier)
            else engine.onDriveTick()
            refresh(s)
            handler.postDelayed(this, 1000)
        }
    }

    fun init(context: Context) {
        app = context.applicationContext
        MeterSettings.init(app)
        data.value = MeterUiState(outOfSeoulOverride = MeterSettings.outOfSeoulOverride.value)
    }

    fun startDrive(context: Context) = start(context, MeterMode.DRIVE)
    fun startSim(context: Context) = start(context, MeterMode.SIM)

    private fun start(context: Context, mode: MeterMode) {
        if (data.value.running) return
        engine.reset()
        release()
        val drive = mode == MeterMode.DRIVE
        refresh(data.value.copy(mode = mode, running = true, gpsWaiting = drive,
            receipt = null, errorMessage = null, startedAtMillis = System.currentTimeMillis()), false)
        handler.postDelayed(tick, 1000)
        val action = if (drive) MeterService.ACTION_START_DRIVE else MeterService.ACTION_START_SIM
        try {
            ContextCompat.startForegroundService(context, Intent(context, MeterService::class.java).setAction(action))
        } catch (_: RuntimeException) {
            serviceError("서비스를 시작할 수 없습니다")
        }
    }

    private fun refresh(s: MeterUiState, feedback: Boolean = true) {
        if (!s.running) {
            data.value = s
            return
        }
        val sim = s.mode == MeterMode.SIM
        val now = FareCalculator.nightTierFor(LocalTime.now())
        val tier = if (sim) s.simNightOverride ?: now else now
        val fix = engine.lastFix
        val outside = if (sim) s.simOutOfSeoul else s.outOfSeoulOverride ||
            (fix != null && !SeoulBoundary.isInsideSeoul(fix.lat, fix.lon))
        val fare = FareCalculator.calculate(engine.distanceMeters, engine.slowMillis,
            engine.elapsedMillis, tier, outside)
        data.value = s.copy(breakdown = fare, nightTier = tier, outOfSeoul = outside,
            gpsWaiting = !sim && fix == null, speedKmh = if (sim) s.simSpeedKmh else engine.speedKmh)
        if (feedback && fare.totalFare > s.breakdown.totalFare) effect()
    }

    fun onLocation(lat: Double, lon: Double, accuracy: Float, timeMs: Long, speedMps: Float?) {
        if (data.value.mode != MeterMode.DRIVE) return
        engine.onLocation(lat, lon, accuracy, timeMs, speedMps)
        refresh(data.value)
    }

    @Suppress("DEPRECATION")
    private fun effect() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastEffect < 120) return
        lastEffect = now
        if (MeterSettings.soundEnabled.value) runCatching {
            if (tone == null) tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 35)
        }
        if (MeterSettings.hapticEnabled.value) runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= 31)
                app.getSystemService(VibratorManager::class.java)?.defaultVibrator
            else app.getSystemService(Vibrator::class.java)
            vibrator?.vibrate(VibrationEffect.createOneShot(20L, 128))
        }
    }

    private fun release() {
        handler.removeCallbacks(tick)
        tone?.release()
        tone = null
        lastEffect = -120L
    }

    fun serviceError(message: String) {
        if (data.value.mode == MeterMode.SIM) {
            data.value = data.value.copy(errorMessage = "시뮬레이션은 화면에서 실행 중입니다. 백그라운드 유지가 제한됩니다.")
        } else {
            release()
            engine.reset()
            data.value = idle().copy(errorMessage = message)
        }
    }

    private fun idle() = data.value.copy(mode = MeterMode.IDLE, running = false,
        breakdown = zero, speedKmh = 0.0, nightTier = NightTier.DAY, outOfSeoul = false,
        gpsWaiting = false, startedAtMillis = 0L, errorMessage = null)

    fun stop(context: Context) {
        val s = data.value
        if (!s.running) return
        release()
        val mode = if (s.mode == MeterMode.SIM) "시뮬레이션" else "실주행"
        data.value = idle().copy(receipt = FareReceipt(s.startedAtMillis,
            System.currentTimeMillis(), mode, s.breakdown))
        engine.reset()
        context.stopService(Intent(context, MeterService::class.java))
    }

    fun resetReceipt() { data.value = data.value.copy(receipt = null) }
    fun setSimSpeedKmh(kmh: Double) {
        if (kmh.isFinite()) refresh(data.value.copy(simSpeedKmh = kmh.coerceAtLeast(0.0)))
    }
    fun setSimMultiplier(m: Int) {
        if (m in listOf(1, 4, 10)) data.value = data.value.copy(simMultiplier = m)
    }
    fun setSimNightOverride(tier: NightTier?) = refresh(data.value.copy(simNightOverride = tier))
    fun setSimOutOfSeoul(v: Boolean) = refresh(data.value.copy(simOutOfSeoul = v))
    fun setOutOfSeoulOverride(v: Boolean) {
        MeterSettings.set(MeterSettings.outOfSeoulOverride, v)
        refresh(data.value.copy(outOfSeoulOverride = v))
    }
}
