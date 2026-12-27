package com.suin.seoulcarpoolmeter

import android.Manifest.permission.*
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.*
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suin.seoulcarpoolmeter.core.*
import com.suin.seoulcarpoolmeter.ui.*

class MainActivity : ComponentActivity() {
    private val notices = registerForActivityResult(RequestPermission()) {}
    private val location = registerForActivityResult(RequestMultiplePermissions()) {
        if (it[ACCESS_FINE_LOCATION] == true) MeterCore.startDrive(this)
        else Toast.makeText(this, "위치 권한이 있어야 실주행 미터기가 동작합니다", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        val prefs = getPreferences(MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("asked", false)) {
            prefs.edit().putBoolean("asked", true).apply()
            notices.launch(POST_NOTIFICATIONS)
        }
        setContent {
            val keep by MeterSettings.keepScreenOn.collectAsStateWithLifecycle()
            LaunchedEffect(keep) {
                if (keep) window.addFlags(FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(FLAG_KEEP_SCREEN_ON)
            }
            CarpoolMeterTheme {
                MeterScreen {
                    if (checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED)
                        MeterCore.startDrive(this)
                    else location.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
                }
            }
        }
    }
}
