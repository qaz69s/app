package com.tianse.weather.data

import org.json.JSONArray
import org.json.JSONObject

// 容错的 JSON 读取：缺字段 / null / 越界一律返回 null，避免解析崩溃。

internal fun JSONArray?.num(i: Int): Double? {
    if (this == null || i < 0 || i >= length() || isNull(i)) return null
    val v = optDouble(i)
    return if (v.isNaN()) null else v
}

internal fun JSONArray?.str(i: Int): String? {
    if (this == null || i < 0 || i >= length() || isNull(i)) return null
    return optString(i, null)
}

internal fun JSONArray?.strings(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { optString(it, "") }
}

internal fun JSONObject?.num(k: String): Double? {
    if (this == null || !has(k) || isNull(k)) return null
    val v = optDouble(k)
    return if (v.isNaN()) null else v
}

internal fun JSONObject?.str(k: String): String? {
    if (this == null || !has(k) || isNull(k)) return null
    return optString(k)
}

internal fun JSONObject?.arr(k: String): JSONArray? = this?.optJSONArray(k)
internal fun JSONObject?.obj(k: String): JSONObject? = this?.optJSONObject(k)
