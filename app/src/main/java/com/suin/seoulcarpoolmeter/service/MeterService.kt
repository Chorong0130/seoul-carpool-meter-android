package com.suin.seoulcarpoolmeter.service

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.content.pm.ServiceInfo
import android.location.*
import android.os.*
import androidx.core.app.*
import com.suin.seoulcarpoolmeter.*
import com.suin.seoulcarpoolmeter.core.*
import com.suin.seoulcarpoolmeter.receipt.*

class MeterService : Service() {
    companion object {
        const val ACTION_START_DRIVE = "com.suin.seoulcarpoolmeter.DRIVE"
        const val ACTION_START_SIM = "com.suin.seoulcarpoolmeter.SIM"
        private const val CHANNEL = "meter_ongoing"
        private const val ID = 101
    }

    private val handler = Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(LocationManager::class.java)!! }
    private val listener = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            MeterCore.onLocation(l.latitude, l.longitude, l.accuracy, l.time,
                if (l.hasSpeed()) l.speed else null)
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Legacy")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private val update = object : Runnable {
        @SuppressLint("MissingPermission")
        override fun run() {
            if (!MeterCore.state.value.running) return
            if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(POST_NOTIFICATIONS) == PERMISSION_GRANTED)
                runCatching { NotificationManagerCompat.from(this@MeterService).notify(ID, notification()) }
            handler.postDelayed(this, 1000)
        }
    }

    private fun notification(): Notification {
        val s = MeterCore.state.value
        val b = s.breakdown
        val mode = if (s.mode == MeterMode.SIM) "시뮬레이션" else "실주행"
        val text = "$mode · ₩${money(b.totalFare)} · ${km(b.distanceMeters)}km · ${clock(b.elapsedMillis)}"
        val info = (if (s.gpsWaiting) "GPS 대기 · " else "") +
            (if (s.speedKmh < 15.72) "저속병산 · " else "") + surcharge(b)
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_meter).setContentTitle("서울 카풀 미터기")
            .setContentText("$text · $info").setContentIntent(pending)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\n$info"))
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).build()
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val drive = intent?.action == ACTION_START_DRIVE
        if (!MeterCore.state.value.running || (!drive && intent?.action != ACTION_START_SIM)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (drive && checkSelfPermission(ACCESS_FINE_LOCATION) != PERMISSION_GRANTED)
            return fail("위치 권한이 필요합니다")
        val channel = NotificationChannel(CHANNEL, "운행 상태", NotificationManager.IMPORTANCE_LOW)
        channel.setSound(null, null)
        channel.enableVibration(false)
        getSystemService(NotificationManager::class.java)!!.createNotificationChannel(channel)
        try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            ServiceCompat.startForeground(this, ID, notification(), type)
            handler.removeCallbacks(update)
            manager.removeUpdates(listener)
            if (drive) {
                val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                    .filter { it in manager.allProviders }
                val active = providers.filter {
                    runCatching { manager.requestLocationUpdates(it, 1000L, 0f, listener, mainLooper) }.isSuccess
                }
                if (active.isEmpty()) return fail("위치 서비스를 사용할 수 없습니다")
                active.mapNotNull { manager.getLastKnownLocation(it) }
                    .maxByOrNull { it.time }?.let { listener.onLocationChanged(it) }
            }
            handler.postDelayed(update, 1000)
        } catch (_: RuntimeException) {
            return fail("위치 권한과 기기 위치 설정을 확인해 주세요")
        }
        return START_NOT_STICKY
    }

    private fun fail(message: String): Int {
        MeterCore.serviceError(message)
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(update)
        runCatching { manager.removeUpdates(listener) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null
}
