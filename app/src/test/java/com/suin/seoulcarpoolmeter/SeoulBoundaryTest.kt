package com.suin.seoulcarpoolmeter

import com.suin.seoulcarpoolmeter.meter.SeoulPolygon
import org.junit.Assert.*
import org.junit.Test

class SeoulBoundaryTest {
    private val square = """
        [[126.9,37.5],[127.1,37.5],[127.1,37.7],[126.9,37.7],[126.9,37.5]]
    """.trimIndent()

    @Test fun featurePolygon() {
        val shape = SeoulPolygon.fromGeoJson(
            """
            {
              "type":"Feature",
              "properties":{"coordinates":[1,2]},
              "geometry":{"type":"Polygon","coordinates":[$square]}
            }
            """.trimIndent()
        )
        assertTrue(shape.contains(37.6, 127.0))
        assertFalse(shape.contains(37.4, 127.0))
        assertFalse(shape.contains(37.6, 127.2))
        assertFalse(shape.contains(37.8, 127.2))
        assertTrue(shape.contains(37.5, 127.0))
        assertTrue(shape.contains(37.7, 127.1))
    }

    @Test fun holeAndSeparatePolygon() {
        val shape = SeoulPolygon.fromGeoJson(
            """
            {
              "type":"MultiPolygon",
              "coordinates":[
                [
                  $square,
                  [[126.95,37.55],[127.05,37.55],[127.05,37.65],
                   [126.95,37.65],[126.95,37.55]]
                ],
                [[[128,37],[129,37],[129,38],[128,38],[128,37]]]
              ]
            }
            """.trimIndent()
        )
        assertFalse(shape.contains(37.6, 127.0))
        assertTrue(shape.contains(37.52, 127.0))
        assertTrue(shape.contains(37.5, 128.5))
        assertFalse(shape.contains(37.5, 127.5))
    }
}
