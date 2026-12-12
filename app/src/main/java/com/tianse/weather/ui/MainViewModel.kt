package com.tianse.weather.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tianse.weather.DailyReceiver
import com.tianse.weather.NativeSync
import com.tianse.weather.RainReceiver
import com.tianse.weather.WeatherFetcher
import com.tianse.weather.data.Brief
import com.tianse.weather.data.City
import com.tianse.weather.data.CityWeather
import com.tianse.weather.data.LocationHelper
import com.tianse.weather.data.Settings
import com.tianse.weather.data.Store
import com.tianse.weather.data.WeatherApi
import com.tianse.weather.data.WeatherParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 界面状态与业务逻辑（对应 Web 版 App.jsx 里的状态与副作用）。 */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var favs by mutableStateOf(store.loadFavs())
        private set
    var currentId by mutableStateOf(store.currentId ?: favs.firstOrNull()?.id)
        private set
    var settings by mutableStateOf(store.loadSettings())
        private set
    var briefs by mutableStateOf<Map<String, Brief>>(emptyMap())
        private set
    private var briefsAt = 0L
    var locating by mutableStateOf(false)
        private set
    var toast by mutableStateOf<String?>(null)
        private set
    var weekMode by mutableStateOf(store.weekMode)
        private set

    val weather = mutableStateMapOf<String, CityWeather>()
    val fetchedAt = mutableStateMapOf<String, Long>()
    /** loading / ok / error */
    val status = mutableStateMapOf<String, String>()

    private val inflight = HashMap<String, Job>()
    private var toastJob: Job? = null

    val currentCity: City? get() = favs.firstOrNull { it.id == currentId } ?: favs.firstOrNull()

    init {
        val (b, at) = store.loadBriefs()
        briefs = b; briefsAt = at
        // 先用缓存的原始数据把界面画出来（离线 / 网络慢时不会白屏）
        viewModelScope.launch {
            val restored = withContext(Dispatchers.Default) {
                favs.mapNotNull { c -> restore(c)?.let { c.id to it } }
            }
            for ((id, pair) in restored) {
                if (!weather.containsKey(id)) {
                    weather[id] = pair.first
                    fetchedAt[id] = pair.second
                }
            }
        }
        syncNative()
    }

    private fun restore(c: City): Pair<CityWeather, Long>? = try {
        store.loadRaw(c.id)?.let { r ->
            build(c, r.fc, r.aq, r.alerts, r.qwMin) to r.at
        }
    } catch (_: Throwable) {
        null
    }

    private fun build(c: City, fc: String, aq: String?, alerts: String?, qwMin: String?): CityWeather {
        val aqJ = aq?.let { runCatching { JSONObject(it) }.getOrNull() }
        val al = alerts?.let { runCatching { WeatherParser.parseQwAlerts(JSONObject(it)) }.getOrNull() }
        val qw = qwMin?.let { runCatching { WeatherParser.parseQwMinutely(JSONObject(it)) }.getOrNull() }
        return WeatherParser.build(c, JSONObject(fc), aqJ, al, qw)
    }

    fun showToast(msg: String) {
        toast = msg
        toastJob?.cancel()
        toastJob = viewModelScope.launch { delay(2600); if (toast == msg) toast = null }
    }

    // ---------------- 城市 ----------------

    fun select(id: String) {
        if (currentId == id) return
        currentId = id
        store.currentId = id
    }

    private fun setFavsInternal(list: List<City>) {
        val oldMain = favs.firstOrNull()
        favs = list
        store.saveFavs(list)
        if (currentId == null || list.none { it.id == currentId }) {
            currentId = list.firstOrNull()?.id
            store.currentId = currentId
        }
        val newMain = list.firstOrNull()
        if (oldMain != newMain) syncNative()
    }

    fun addCity(c: City) {
        if (favs.none { it.id == c.id }) { setFavsInternal(favs + c); maybeRefreshBriefs(true) }
        select(c.id)
    }

    fun removeCity(id: String) {
        val l = favs.filter { it.id != id }
        if (l.isEmpty()) return
        setFavsInternal(l)
        if (currentId == id) select(l[0].id)
        weather.remove(id); fetchedAt.remove(id); store.dropRaw(id)
    }

    fun moveCity(id: String, delta: Int) {
        val l = favs.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= l.size) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        setFavsInternal(l)
    }

    // ---------------- 天气 ----------------

    /** 进入/切换城市时调用：缓存 10 分钟内不重复请求。 */
    fun ensureLoaded(c: City, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val at = fetchedAt[c.id]
        if (!force && at != null && now - at < REFRESH_MS && weather.containsKey(c.id)) {
            status[c.id] = "ok"
            maybeRefreshBriefs(false)
            return
        }
        if (inflight[c.id]?.isActive == true && !force) return
        inflight[c.id]?.cancel()
        status[c.id] = "loading"
        val s = settings
        inflight[c.id] = viewModelScope.launch {
            try {
                val (w, raw) = withContext(Dispatchers.IO) {
                    val fcD = async { WeatherApi.fetchForecast(c.lat, c.lon) }
                    val aqD = async { WeatherApi.fetchAir(c.lat, c.lon) }
                    val alD = async { if (s.hasQw) WeatherApi.fetchQwAlertsRaw(c.lat, c.lon, s.qwHost, s.qwKey) else null }
                    val qwD = async { if (s.hasQw && s.rainSrc == "qw") WeatherApi.fetchQwMinutelyRaw(c.lat, c.lon, s.qwHost, s.qwKey) else null }
                    val fc = fcD.await()
                    val aq = aqD.await()
                    val al = alD.await()
                    val qw = qwD.await()
                    val built = build(c, fc, aq, al, qw)
                    built to Store.RawCache(System.currentTimeMillis(), fc, aq, al, qw)
                }
                // 城市在请求期间被删除或坐标改变时丢弃结果
                val still = favs.firstOrNull { it.id == c.id }
                if (still != null && still.lat == c.lat && still.lon == c.lon) {
                    weather[c.id] = w
                    fetchedAt[c.id] = raw.at
                    withContext(Dispatchers.IO) { store.saveRaw(c.id, raw) }
                }
                status[c.id] = "ok"
                if (c.id == favs.firstOrNull()?.id) syncNative()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                status[c.id] = "error"
                if (force) showToast("刷新失败,请检查网络")
            }
        }
        maybeRefreshBriefs(force)
    }

    private fun maybeRefreshBriefs(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - briefsAt < REFRESH_MS) return
        briefsAt = now
        val list = favs
        viewModelScope.launch {
            try {
                val m = withContext(Dispatchers.IO) { WeatherApi.fetchCurrentBatch(list) }
                briefs = briefs + m
                withContext(Dispatchers.IO) { store.saveBriefs(briefs, System.currentTimeMillis()) }
            } catch (_: Throwable) {
                briefsAt = 0
            }
        }
    }

    fun refreshCurrent(force: Boolean) {
        currentCity?.let { ensureLoaded(it, force) }
    }

    // ---------------- 定位 ----------------

    /** 调用前 UI 已确认有定位权限。silent=true 时不切换城市、不提示错误。 */
    fun locate(silent: Boolean) {
        if (locating) return
        locating = true
        viewModelScope.launch {
            try {
                val (lat, lon) = LocationHelper.locate(getApplication())
                val existing = favs.firstOrNull { it.loc }
                val city = if (existing != null && WeatherApi.distanceKm(existing.lat, existing.lon, lat, lon) < 2) existing else {
                    val place = withContext(Dispatchers.IO) { WeatherApi.reverseGeocode(lat, lon) }
                    weather.remove("loc"); fetchedAt.remove("loc"); store.dropRaw("loc")
                    City("loc", place.name, place.district, lat, lon, true)
                }
                setFavsInternal(listOf(city) + favs.filter { !it.loc })
                if (!silent) select("loc")
                if (currentId == "loc") ensureLoaded(city)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (!silent) showToast(if (e.message == "denied") "没有定位权限,可在系统设置里开启" else "定位失败,请确认已打开定位服务")
            } finally {
                locating = false
            }
        }
    }

    // ---------------- 设置 ----------------

    fun updateSettings(n: Settings) {
        val o = settings
        settings = n
        store.saveSettings(n)
        syncNative()
        if (o.qwHost != n.qwHost || o.qwKey != n.qwKey || o.rainSrc != n.rainSrc || o.dynIcon != n.dynIcon) {
            refreshCurrent(true)
        }
    }

    fun setWeekModeTo(m: String) {
        weekMode = m
        store.weekMode = m
    }

    fun syncNative() {
        try {
            NativeSync.sync(getApplication(), favs.firstOrNull(), settings)
        } catch (_: Throwable) {
        }
    }

    suspend fun testNotify(): String = withContext(Dispatchers.IO) {
        try {
            syncNative()
            DailyReceiver.notify(getApplication(), WeatherFetcher.fetch(getApplication()))
            "已发送,请看通知栏"
        } catch (_: Throwable) {
            "发送失败,请检查网络和通知权限"
        }
    }

    suspend fun testRain(): String = withContext(Dispatchers.IO) {
        try {
            syncNative()
            val c = getApplication<Application>()
            val s = WeatherFetcher.fetch(c)
            val msg = RainReceiver.check(c, s, true)
            if (msg != null) RainReceiver.post(c, "${s.name} · 降雨提醒", msg)
            msg ?: "未来 2 小时没有雨"
        } catch (_: Throwable) {
            "检查失败,请检查网络"
        }
    }

    companion object {
        const val REFRESH_MS = 10 * 60 * 1000L
    }
}
