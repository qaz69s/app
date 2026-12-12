package com.tianse.weather.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** 极简 HTTP GET（阻塞，只能在后台线程 / Dispatchers.IO 调用）。 */
object Http {
    class HttpError(val code: Int) : IOException("HTTP $code")

    fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 12000): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", "TianseWeather/2.0 (Android)")
            conn.setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            if (code !in 200..299) throw HttpError(code)
            // 和风 API 返回 gzip 时 HttpURLConnection 会自动解压（未显式设置 Accept-Encoding）
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun getBytes(url: String, timeoutMs: Int = 12000): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", "TianseWeather/2.0 (Android)")
            val code = conn.responseCode
            if (code !in 200..299) throw HttpError(code)
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
