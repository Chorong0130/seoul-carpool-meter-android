package com.suin.seoulcarpoolmeter.meter

import kotlin.math.*

class MeterEngine {
    var distanceMeters = 0.0
        private set
    var elapsedMillis = 0L
        private set
    var slowMillis = 0L
        private set
    var speedKmh = 0.0
        private set

    data class Fix(val lat: Double, val lon: Double, val time: Long)

    var lastFix: Fix? = null
        private set

    fun onLocation(
        lat: Double,
        lon: Double,
        accuracyMeters: Float,
        timestampMillis: Long,
        speedFromLocationMps: Float?,
    ) {
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return
        if (!accuracyMeters.isFinite() || accuracyMeters < 0f) return
        val previous = lastFix
        var derivedSpeed = 0.0
        if (previous != null) {
            val dt = timestampMillis - previous.time
            if (dt <= 0L) return
            val meters = haversineMeters(previous.lat, previous.lon, lat, lon)
            if (meters > 300.0 && dt < 5000L) return
            distanceMeters += meters
            derivedSpeed = meters * 3600.0 / dt
        }
        speedKmh = speedFromLocationMps
            ?.takeIf { it.isFinite() && it >= 0f }
            ?.let { it * 3.6 } ?: derivedSpeed
        lastFix = Fix(lat, lon, timestampMillis)
    }

    fun onDriveTick(tickMillis: Long = 1000L) {
        if (tickMillis <= 0L) return
        elapsedMillis += tickMillis
        if (speedKmh < FareCalculator.SLOW_SPEED_KMH) slowMillis += tickMillis
    }

    fun onSimTick(speedKmh: Double, multiplier: Int = 1) {
        if (multiplier <= 0 || !speedKmh.isFinite()) return
        this.speedKmh = speedKmh.coerceAtLeast(0.0)
        val virtualMs = 1000L * multiplier
        distanceMeters += this.speedKmh * (virtualMs / 3600000.0) * 1000.0
        onDriveTick(virtualMs)
    }

    fun reset() {
        distanceMeters = 0.0
        elapsedMillis = 0L
        slowMillis = 0L
        speedKmh = 0.0
        lastFix = null
    }

    companion object {
        fun haversineMeters(
            lat1: Double, lon1: Double, lat2: Double, lon2: Double,
        ): Double {
            val dy = Math.toRadians(lat2 - lat1)
            val dx = Math.toRadians(lon2 - lon1)
            val a = sin(dy / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dx / 2).pow(2)
            return 2 * 6371000.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        }
    }
}
