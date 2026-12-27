package com.suin.seoulcarpoolmeter.meter

import java.text.NumberFormat
import java.time.LocalTime
import java.util.Locale
import kotlin.math.floor

enum class NightTier(val nightPercent: Int) {
    DAY(0), NIGHT20(20), NIGHT40(40)
}

data class FareBreakdown(
    val baseFare: Long,
    val distanceFare: Long,
    val timeFare: Long,
    val surchargeFare: Long,
    val subtotal: Long,
    val totalFare: Long,
    val distanceMeters: Double,
    val slowMillis: Long,
    val elapsedMillis: Long,
    val nightTier: NightTier,
    val outOfSeoul: Boolean,
    val nightPercent: Int,
    val outOfSeoulPercent: Int,
    val totalSurchargePercent: Int,
)

data class FareReceipt(
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val mode: String,
    val breakdown: FareBreakdown,
)

fun formatWon(amount: Long): String =
    NumberFormat.getNumberInstance(Locale.KOREA).format(amount) + "원"

object FareCalculator {
    const val BASE_DISTANCE_M = 1600.0
    const val DISTANCE_UNIT_M = 131.0
    const val TIME_UNIT_MS = 30_000L
    const val SLOW_SPEED_KMH = 15.72
    const val OUT_OF_SEOUL_PERCENT = 20
    const val MAX_SURCHARGE_PERCENT = 60

    fun nightTierFor(time: LocalTime): NightTier = when (time.hour) {
        23, 0, 1 -> NightTier.NIGHT40
        22, 2, 3 -> NightTier.NIGHT20
        else -> NightTier.DAY
    }

    fun baseFareFor(tier: NightTier): Long = when (tier) {
        NightTier.DAY -> 4800L
        NightTier.NIGHT20 -> 5800L
        NightTier.NIGHT40 -> 6700L
    }

    fun unitFareFor(tier: NightTier): Long = when (tier) {
        NightTier.DAY -> 100L
        NightTier.NIGHT20 -> 120L
        NightTier.NIGHT40 -> 140L
    }

    fun roundTo100(value: Double): Long =
        floor(value.coerceAtLeast(0.0) / 100.0 + 0.5).toLong() * 100L

    fun calculate(
        distanceMeters: Double,
        slowMillis: Long,
        elapsedMillis: Long,
        nightTier: NightTier,
        outOfSeoul: Boolean,
    ): FareBreakdown {
        val distance = distanceMeters.takeIf { it.isFinite() && it > 0 } ?: 0.0
        val slow = slowMillis.coerceAtLeast(0L)
        val base = baseFareFor(nightTier)
        val unit = unitFareFor(nightTier)
        val extra = (distance - BASE_DISTANCE_M).coerceAtLeast(0.0)
        val distanceFare = floor(extra / DISTANCE_UNIT_M).toLong() * unit
        val timeFare = (slow / TIME_UNIT_MS) * unit
        val subtotal = base + distanceFare + timeFare
        val outside = if (outOfSeoul) OUT_OF_SEOUL_PERCENT else 0
        val percent = minOf(nightTier.nightPercent + outside, MAX_SURCHARGE_PERCENT)
        val total = roundTo100(subtotal.toDouble() * (100 + percent) / 100.0)
        return FareBreakdown(
            baseFare = base,
            distanceFare = distanceFare,
            timeFare = timeFare,
            surchargeFare = total - subtotal,
            subtotal = subtotal,
            totalFare = total,
            distanceMeters = distance,
            slowMillis = slow,
            elapsedMillis = elapsedMillis.coerceAtLeast(0L),
            nightTier = nightTier,
            outOfSeoul = outOfSeoul,
            nightPercent = nightTier.nightPercent,
            outOfSeoulPercent = outside,
            totalSurchargePercent = percent,
        )
    }
}
