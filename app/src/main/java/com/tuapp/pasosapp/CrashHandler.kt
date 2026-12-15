package com.tuapp.pasosapp

import android.content.Context
import android.content.Intent
import java.io.PrintWriter
import java.io.StringWriter

class CrashHandler(private val context: Context) : Thread.UncaughtExceptionHandler {

    private val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))

        val prefs = context.getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("ultimo_crash", sw.toString()).apply()

        defaultHandler?.uncaughtException(thread, throwable)
    }
}
