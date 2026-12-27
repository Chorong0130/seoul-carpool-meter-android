package com.suin.seoulcarpoolmeter

import android.app.Application
import com.suin.seoulcarpoolmeter.core.MeterCore
import com.suin.seoulcarpoolmeter.meter.SeoulBoundary

class CarpoolMeterApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching {
            assets.open("seoul_boundary.geojson").bufferedReader(Charsets.UTF_8).use {
                SeoulBoundary.loadFromGeoJson(it.readText())
            }
        }
        MeterCore.init(this)
    }
}
