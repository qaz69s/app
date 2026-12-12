package com.tianse.weather.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** 系统 LocationManager 定位（不依赖 Google Play 服务，国产 ROM 可用）。调用前须已获得定位权限。 */
object LocationHelper {
    class LocateException(msg: String) : Exception(msg)

    @SuppressLint("MissingPermission")
    suspend fun locate(context: Context): Pair<Double, Double> {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: throw LocateException("定位服务不可用")
        var best: Location? = null
        try {
            for (p in lm.getProviders(true)) {
                try {
                    val l = lm.getLastKnownLocation(p)
                    if (l != null && (best == null || l.time > best.time)) best = l
                } catch (_: Exception) {
                }
            }
        } catch (_: SecurityException) {
            throw LocateException("denied")
        }
        val fallback = best
        if (fallback != null && System.currentTimeMillis() - fallback.time < 30 * 60_000L) {
            return fallback.latitude to fallback.longitude
        }
        val result: Location? = suspendCancellableCoroutine { cont ->
            val done = AtomicBoolean(false)
            val handler = Handler(Looper.getMainLooper())
            lateinit var listener: LocationListener
            val finish: (Location?) -> Unit = { l ->
                if (done.compareAndSet(false, true)) {
                    try { lm.removeUpdates(listener) } catch (_: Exception) {}
                    handler.removeCallbacksAndMessages(null)
                    if (cont.isActive) cont.resume(l)
                }
            }
            listener = object : LocationListener {
                override fun onLocationChanged(location: Location) = finish(location)
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            var any = false
            for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
                try {
                    if (lm.isProviderEnabled(p)) {
                        lm.requestLocationUpdates(p, 0L, 0f, listener, Looper.getMainLooper())
                        any = true
                    }
                } catch (_: Exception) {
                }
            }
            if (!any) {
                finish(fallback)
            } else {
                handler.postDelayed({ finish(fallback) }, 15_000L)
            }
            cont.invokeOnCancellation { handler.post { finish(null) } }
        }
        if (result != null) return result.latitude to result.longitude
        throw LocateException(if (fallback == null) "定位失败,请确认已打开定位服务" else "定位超时")
    }
}
