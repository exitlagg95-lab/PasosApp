package com.tuapp.pasosapp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StepForegroundService : Service() {

    private lateinit var sensorManager: SensorManager
    private lateinit var stepDetector: StepDetector
    private lateinit var prefs: SharedPreferences
    private lateinit var dbHelper: DBHelper
    private var wakeLock: PowerManager.WakeLock? = null

    private var pasosHoy = 0
    private var fechaActual = ""
    private var horaInicioActividad = 0L

    companion object {
        const val CHANNEL_ID = "pasos_channel"
        const val NOTIF_ID = 1
        const val ACTION_UPDATE = "com.tuapp.pasosapp.UPDATE"
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        dbHelper = DBHelper(this)
        fechaActual = hoyString()
        pasosHoy = prefs.getInt("pasos_$fechaActual", 0)
        horaInicioActividad = System.currentTimeMillis()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stepDetector = StepDetector { onPasoDetectado() }

        adquirirWakeLock()
        crearCanalNotificacion()
        startForeground(NOTIF_ID, construirNotificacion())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accel != null) {
            sensorManager.registerListener(stepDetector, accel, SensorManager.SENSOR_DELAY_UI)
        }
        return START_STICKY
    }

    private fun onPasoDetectado() {
        verificarCambioDeDia()
        pasosHoy++
        prefs.edit().putInt("pasos_$fechaActual", pasosHoy).apply()
        guardarEnDB()
        actualizarNotificacion()

        sendBroadcast(
            Intent(ACTION_UPDATE).apply {
                putExtra("pasos", pasosHoy)
                setPackage(packageName)
            }
        )
    }

    private fun verificarCambioDeDia() {
        val hoy = hoyString()
        if (hoy != fechaActual) {
            guardarEnDB()
            fechaActual = hoy
            pasosHoy = 0
            horaInicioActividad = System.currentTimeMillis()
        }
    }

    private fun guardarEnDB() {
        val alturaM = prefs.getFloat("altura_m", 1.70f)
        val pesoKg = prefs.getFloat("peso_kg", 70f)
        val zancadaM = alturaM * 0.414
        val distKm = (pasosHoy * zancadaM) / 1000.0
        val calorias = pasosHoy * 0.04 * (pesoKg / 70.0)
        val tiempoSeg = (System.currentTimeMillis() - horaInicioActividad) / 1000

        dbHelper.guardarOActualizarDia(fechaActual, pasosHoy, distKm, calorias, tiempoSeg)
    }

    private fun adquirirWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PasosApp::StepLock")
        wakeLock?.setReferenceCounted(false)
        wakeLock?.acquire(12 * 60 * 60 * 1000L)
    }

    private fun crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Contador de pasos",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Notificación persistente del contador de pasos" }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun construirNotificacion(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Contando tus pasos")
            .setContentText("Pasos hoy: $pasosHoy")
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun actualizarNotificacion() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, construirNotificacion())
    }

    private fun hoyString(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    override fun onDestroy() {
        sensorManager.unregisterListener(stepDetector)
        wakeLock?.let { if (it.isHeld) it.release() }
        guardarEnDB()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
