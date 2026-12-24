package com.tuapp.pasosapp

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PasosWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            actualizarWidget(context, appWidgetManager, id)
        }
    }

    companion object {
        fun actualizarTodos(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, PasosWidgetProvider::class.java))
                for (id in ids) {
                    actualizarWidget(context, manager, id)
                }
            } catch (e: Exception) { }
        }

        private fun actualizarWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
            val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val pasos = prefs.getInt("pasos_$hoy", 0)
            val objetivo = prefs.getInt("objetivo_diario", 7000)

            val views = RemoteViews(context.packageName, R.layout.widget_pasos)
            views.setTextViewText(R.id.widgetPasos, pasos.toString())
            views.setTextViewText(R.id.widgetObjetivo, "$pasos / $objetivo")

            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(android.R.id.background, pendingIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
