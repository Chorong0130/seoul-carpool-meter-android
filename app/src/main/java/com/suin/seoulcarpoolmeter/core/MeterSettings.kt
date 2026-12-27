package com.suin.seoulcarpoolmeter.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

object MeterSettings {
    private lateinit var prefs: SharedPreferences
    val keepScreenOn = MutableStateFlow(true)
    val soundEnabled = MutableStateFlow(true)
    val hapticEnabled = MutableStateFlow(true)
    val outOfSeoulOverride = MutableStateFlow(false)
    private val flags = mapOf(
        "keepScreenOn" to keepScreenOn,
        "soundEnabled" to soundEnabled,
        "hapticEnabled" to hapticEnabled,
        "outOfSeoulOverride" to outOfSeoulOverride
    )

    fun init(context: Context) {
        prefs = context.getSharedPreferences("seoul_carpool_meter_settings", Context.MODE_PRIVATE)
        flags.forEach { (key, flag) -> flag.value = prefs.getBoolean(key, flag.value) }
    }

    fun set(flag: MutableStateFlow<Boolean>, value: Boolean) {
        val key = flags.entries.first { it.value === flag }.key
        prefs.edit().putBoolean(key, value).apply()
        flag.value = value
    }
}
