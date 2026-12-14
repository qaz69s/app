package com.tianse.jumprope

import android.content.Context
import android.os.Build
import java.io.File

/** 闪退记录：保存堆栈，下次启动显示 */
object Crash {
    private fun file(ctx: Context) = File(ctx.filesDir, "crash.txt")

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                file(app).writeText(
                    "天色跳绳 ${BuildConfig.VERSION_NAME} · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}\n" +
                        e.stackTraceToString().take(6000)
                )
            }
            prev?.uncaughtException(t, e)
        }
    }

    fun take(ctx: Context): String? {
        val f = file(ctx)
        if (!f.exists()) return null
        return f.readText().also { f.delete() }
    }
}
