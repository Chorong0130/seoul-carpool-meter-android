package com.suin.seoulcarpoolmeter

import com.suin.seoulcarpoolmeter.meter.*
import com.suin.seoulcarpoolmeter.meter.NightTier.*
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class FareCalculatorTest {
    private fun fare(
        meters: Double,
        slow: Long = 0L,
        tier: NightTier = DAY,
        outside: Boolean = false,
    ) = FareCalculator.calculate(meters, slow, 900000L, tier, outside)

    @Test fun distanceSteps() {
        assertEquals(11200L, fare(10000.0).totalFare)
        assertEquals(4800L, fare(1600.0).totalFare)
        assertEquals(4800L, fare(1730.0).totalFare)
        assertEquals(4900L, fare(1731.0).totalFare)
    }

    @Test fun nightRates() {
        assertEquals(5800L, fare(1600.0, tier = NIGHT20).baseFare)
        assertEquals(6700L, fare(1600.0, tier = NIGHT40).baseFare)
        assertEquals(120L, fare(1731.0, tier = NIGHT20).distanceFare)
        assertEquals(140L, fare(0.0, 30000L, NIGHT40).timeFare)
    }

    @Test fun combinedSurcharge() {
        val result = fare(10000.0, 0L, NIGHT40, true)
        assertEquals(15660L, result.subtotal)
        assertEquals(25100L, result.totalFare)
        assertEquals(9440L, result.surchargeFare)
        assertEquals(40, result.nightPercent)
        assertEquals(20, result.outOfSeoulPercent)
        assertEquals(60, result.totalSurchargePercent)
        assertEquals(40, fare(0.0, 0L, NIGHT20, true).totalSurchargePercent)
        assertEquals(20, fare(0.0, outside = true).totalSurchargePercent)
        for (tier in NightTier.entries) {
            for (outside in listOf(false, true)) {
                assertTrue(fare(0.0, 0L, tier, outside).totalSurchargePercent <= 60)
            }
        }
    }

    @Test fun simultaneousCharges() {
        assertEquals(0L, fare(0.0, 29999L).timeFare)
        assertEquals(5000L, fare(1666.7, 60000L).totalFare)
        val engine = MeterEngine()
        repeat(144) { engine.onSimTick(40.0) }
        repeat(6) { engine.onSimTick(10.0, 10) }
        assertEquals(1766.666667, engine.distanceMeters, 0.00001)
        assertEquals(60000L, engine.slowMillis)
        val result = fare(engine.distanceMeters, engine.slowMillis)
        assertEquals(100L, result.distanceFare)
        assertEquals(200L, result.timeFare)
        assertEquals(5100L, result.totalFare)
    }

    @Test fun tierBoundaries() {
        val cases = mapOf(
            "21:59" to DAY, "22:00" to NIGHT20,
            "22:59:59" to NIGHT20, "23:00" to NIGHT40,
            "01:59:59" to NIGHT40, "02:00" to NIGHT20,
            "03:59:59" to NIGHT20, "04:00" to DAY,
        )
        for ((time, tier) in cases) {
            assertEquals(time, tier, FareCalculator.nightTierFor(LocalTime.parse(time)))
        }
    }

    @Test fun rounding() {
        assertEquals(25100L, FareCalculator.roundTo100(25056.0))
        assertEquals(15700L, FareCalculator.roundTo100(15660.0))
        assertEquals(4800L, FareCalculator.roundTo100(4800.0))
        assertEquals(5700L, FareCalculator.roundTo100(5749.0))
        assertEquals(5800L, FareCalculator.roundTo100(5750.0))
    }

    @Test fun negativeInputs() {
        val result = FareCalculator.calculate(-1.0, -1L, -1L, DAY, false)
        assertEquals(0.0, result.distanceMeters, 0.0)
        assertEquals(0L, result.slowMillis)
        assertEquals(0L, result.elapsedMillis)
        assertEquals(4800L, result.totalFare)
    }

    @Test fun driveAndReset() {
        val engine = MeterEngine()
        engine.onLocation(37.6, 127.0, 5f, 1000L, 5f)
        engine.onDriveTick()
        assertEquals(18.0, engine.speedKmh, 0.001)
        engine.onLocation(37.7, 127.0, 5f, 2000L, null)
        assertEquals(0.0, engine.distanceMeters, 0.0)
        engine.onLocation(37.60001, 127.0, 5f, 3000L, -1f)
        assertEquals(1.112, engine.distanceMeters, 0.001)
        assertEquals(2.002, engine.speedKmh, 0.002)
        engine.onDriveTick()
        assertEquals(1000L, engine.slowMillis)
        assertEquals(2000L, engine.elapsedMillis)
        engine.reset()
        assertNull(engine.lastFix)
        engine.onSimTick(15.72)
        assertEquals(0L, engine.slowMillis)
    }
}
