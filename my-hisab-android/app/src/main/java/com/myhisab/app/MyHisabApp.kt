package com.myhisab.app

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

class MyHisabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val stack = StringWriter().also { sw ->
                throwable.printStackTrace(PrintWriter(sw))
            }.toString()
            val details = buildString {
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
                appendLine("Thread: ${thread.name}")
                appendLine()
                append(stack)
            }
            val alreadyHandledRecently = runCatching {
                val f = File(filesDir, "last_crash_ts.txt")
                val now = System.currentTimeMillis()
                val prev = f.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() ?: 0L
                f.writeText(now.toString())
                now - prev < 3000L
            }.getOrDefault(false)

            runCatching {
                File(filesDir, "last_crash.txt").writeText(details)
            }

            if (!alreadyHandledRecently) {
                val launched = runCatching {
                    val intent = Intent(this, CrashActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        putExtra(CrashActivity.EXTRA_CRASH_DETAILS, details)
                    }
                    startActivity(intent)
                    true
                }.getOrDefault(false)

                if (launched) {
                    Process.killProcess(Process.myPid())
                    exitProcess(10)
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
