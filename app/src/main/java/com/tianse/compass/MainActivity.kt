package com.tianse.compass

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.location.LocationManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.core.content.ContextCompat
import com.tianse.compass.ui.CompassApp

class MainActivity : ComponentActivity() {
    private lateinit var heading: Heading
    private val decl = mutableFloatStateOf(Float.NaN)

    private val askLoc = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) loadDecl()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        heading = Heading(this)

        val p = getSharedPreferences("compass", 0)
        if (hasLoc()) loadDecl()
        else if (!p.getBoolean("asked", false)) {
            p.edit().putBoolean("asked", true).apply()
            askLoc.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompassApp(heading, decl.floatValue)
            }
        }
    }

    private fun hasLoc() = ContextCompat.checkSelfPermission(
        this, Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    /** 用最近一次定位算磁偏角 */
    private fun loadDecl() {
        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val loc = lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }
                .maxByOrNull { it.time } ?: return
            decl.floatValue = GeomagneticField(
                loc.latitude.toFloat(), loc.longitude.toFloat(), loc.altitude.toFloat(),
                System.currentTimeMillis(),
            ).declination
        } catch (_: SecurityException) {
        }
    }

    override fun onResume() {
        super.onResume()
        heading.start()
        if (hasLoc() && decl.floatValue.isNaN()) loadDecl()
    }

    override fun onPause() {
        super.onPause()
        heading.stop()
    }
}
