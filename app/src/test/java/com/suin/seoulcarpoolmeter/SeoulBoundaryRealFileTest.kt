package com.suin.seoulcarpoolmeter

import com.suin.seoulcarpoolmeter.meter.SeoulPolygon
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class SeoulBoundaryRealFileTest {

    private lateinit var polygon: SeoulPolygon

    @Before
    fun setUp() {
        val file = File("src/main/assets/seoul_boundary.geojson")

        assumeTrue(
            "서울 경계 GeoJSON 파일이 없어 테스트를 건너뜁니다.",
            file.isFile
        )

        polygon = SeoulPolygon.fromGeoJson(
            file.readText(Charsets.UTF_8)
        )
    }

    @Test
    fun changdong_isInsideSeoul() {
        assertTrue(
            "창동은 서울시내여야 합니다.",
            polygon.contains(37.6559, 127.0408)
        )
    }

    @Test
    fun gangnamStation_isInsideSeoul() {
        assertTrue(
            "강남역은 서울시내여야 합니다.",
            polygon.contains(37.4979, 127.0276)
        )
    }

    @Test
    fun nowonStation_isInsideSeoul() {
        assertTrue(
            "노원역은 서울시내여야 합니다.",
            polygon.contains(37.6553, 127.0612)
        )
    }

    @Test
    fun daejinUniversity_isOutsideSeoul() {
        assertFalse(
            "대진대학교(포천)는 시계외여야 합니다.",
            polygon.contains(37.9130, 127.1460)
        )
    }

    @Test
    fun uijeongbuStation_isOutsideSeoul() {
        assertFalse(
            "의정부역은 시계외여야 합니다.",
            polygon.contains(37.7381, 127.0449)
        )
    }

    @Test
    fun suwonStation_isOutsideSeoul() {
        assertFalse(
            "수원역은 시계외여야 합니다.",
            polygon.contains(37.2658, 127.0002)
        )
    }

    @Test
    fun incheonAirport_isOutsideSeoul() {
        assertFalse(
            "인천국제공항은 시계외여야 합니다.",
            polygon.contains(37.4602, 126.4407)
        )
    }

    @Test
    fun gwangmyeongStation_isOutsideSeoul() {
        assertFalse(
            "광명역은 시계외여야 합니다.",
            polygon.contains(37.4161, 126.8848)
        )
    }
}
