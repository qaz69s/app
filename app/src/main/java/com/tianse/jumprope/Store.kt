package com.tianse.jumprope

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 一次跳绳记录；best=最快节奏 次/分 */
data class Record(val time: Long, val count: Int, val sec: Int, val best: Int = 0, val breaks: Int = 0) {
    val pace get() = if (sec < 3) 0 else count * 60 / sec
    val kcal get() = count * KCAL_PER_JUMP
}

const val KCAL_PER_JUMP = 0.11f   // 约 60kg 成人估算

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("jump", 0)

    var mode: Int
        get() = p.getInt("mode", 0)
        set(v) = p.edit().putInt("mode", v).apply()
    var sens: Int
        get() = p.getInt("sens", 1)
        set(v) = p.edit().putInt("sens", v).apply()
    /** 计数方式 0感应 1手动 2摄像头 */
    var method: Int
        get() = p.getInt("method", if (p.getBoolean("manual", false)) 1 else 0)
        set(v) = p.edit().putInt("method", v).apply()
    var front: Boolean
        get() = p.getBoolean("front", true)
        set(v) = p.edit().putBoolean("front", v).apply()

    fun load(): List<Record> {
        val a = JSONArray(p.getString("records", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Record(o.getLong("t"), o.getInt("c"), o.getInt("s"), o.optInt("b"), o.optInt("k"))
        }.sortedByDescending { it.time }
    }

    private fun save(list: List<Record>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("t", it.time).put("c", it.count).put("s", it.sec)
                .put("b", it.best).put("k", it.breaks))
        }
        p.edit().putString("records", a.toString()).apply()
    }

    fun add(r: Record) = save(load() + r)
    fun remove(r: Record) = save(load().filterNot { it.time == r.time })
}
