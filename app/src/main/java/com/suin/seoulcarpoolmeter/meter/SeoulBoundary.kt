package com.suin.seoulcarpoolmeter.meter

import kotlin.math.abs

private typealias Ring = List<SeoulPolygon.GeoPoint>

class SeoulPolygon private constructor(private val polygons: List<List<Ring>>) {
    data class GeoPoint(val lon: Double, val lat: Double)

    fun contains(lat: Double, lon: Double): Boolean = polygons.any { rings ->
        inside(rings.first(), lat, lon) &&
            (1 until rings.size).none { inside(rings[it], lat, lon) }
    }

    private fun inside(ring: Ring, y: Double, x: Double): Boolean {
        var hit = false
        var a = ring.last()
        for (b in ring) {
            val dx = b.lon - a.lon
            val dy = b.lat - a.lat
            val cross = (x - a.lon) * dy - (y - a.lat) * dx
            if (abs(cross) <= 1e-12 &&
                x in minOf(a.lon, b.lon)..maxOf(a.lon, b.lon) &&
                y in minOf(a.lat, b.lat)..maxOf(a.lat, b.lat)
            ) return true
            if ((a.lat > y) != (b.lat > y) &&
                x < a.lon + (y - a.lat) * dx / dy
            ) hit = !hit
            a = b
        }
        return hit
    }

    companion object {
        fun fromGeoJson(json: String): SeoulPolygon {
            val root = GeoReader(json).read() as? Map<*, *> ?: error("잘못된 GeoJSON")
            val geometry = if (root["type"] == "Feature") {
                root["geometry"] as? Map<*, *> ?: error("geometry 누락")
            } else root
            val coords = array(geometry["coordinates"])
            val polygons = when (geometry["type"]) {
                "Polygon" -> listOf(polygon(coords))
                "MultiPolygon" -> coords.map { polygon(array(it)) }
                else -> error("지원하지 않는 도형")
            }
            return SeoulPolygon(polygons)
        }

        private fun array(value: Any?): List<*> {
            require(value is List<*> && value.isNotEmpty())
            return value
        }

        private fun polygon(rows: List<*>): List<Ring> = rows.map { row ->
            val points = array(row).map { value ->
                val pair = array(value)
                require(pair.size >= 2)
                val lon = pair[0] as? Double ?: error("경도 누락")
                val lat = pair[1] as? Double ?: error("위도 누락")
                require(lon in -180.0..180.0 && lat in -90.0..90.0)
                GeoPoint(lon, lat)
            }
            require(points.size >= 4 && points.first() == points.last())
            points.dropLast(1)
        }
    }
}

// GeoJSON의 객체와 배열 구조를 유지해 properties와 geometry를 구분한다.
private class GeoReader(source: String) {
    private val tokens = Regex(""" "(?:\\.|[^"\\])*"|[{}\[\],:]|[^\s{}\[\],:"]+""".trim())
        .findAll(source.removePrefix("\uFEFF")).map { it.value }.toList()
    private var index = 0

    fun read(): Any? {
        val result = value()
        require(index == tokens.size)
        return result
    }

    private fun accept(token: String): Boolean {
        if (tokens.getOrNull(index) != token) return false
        index++
        return true
    }

    private fun value(): Any? {
        val token = tokens.getOrNull(index++) ?: error("입력 종료")
        return when (token) {
            "{" -> {
                val fields = mutableMapOf<String, Any?>()
                if (!accept("}")) {
                    do {
                        val key = tokens[index++]
                        require(key.startsWith('"') && accept(":"))
                        fields[key.removeSurrounding("\"")] = value()
                    } while (accept(","))
                    require(accept("}"))
                }
                fields
            }
            "[" -> {
                val items = mutableListOf<Any?>()
                if (!accept("]")) {
                    do {
                        items.add(value())
                    } while (accept(","))
                    require(accept("]"))
                }
                items
            }
            "null" -> null
            "true", "false" -> token.toBoolean()
            else -> if (token.startsWith('"')) token.removeSurrounding("\"") else token.toDouble()
        }
    }
}

object SeoulBoundary {
    @Volatile private var polygon: SeoulPolygon? = null

    fun loadFromGeoJson(json: String) {
        polygon = SeoulPolygon.fromGeoJson(json)
    }

    fun isLoaded(): Boolean = polygon != null

    fun isInsideSeoul(lat: Double, lon: Double): Boolean =
        polygon?.contains(lat, lon) ?: true
}
