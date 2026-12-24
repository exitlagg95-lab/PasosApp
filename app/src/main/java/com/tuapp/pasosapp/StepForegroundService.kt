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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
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

    private var isWalking = false
    private var lastStepTimestamp = 0L
    private var walkStartTime = 0L
    private var walkStartPasos = 0
    private var walkStartDistanciaKm = 0.0

    private val handler = Handler(Looper.getMainLooper())
    private val checkWalkRunnable = object : Runnable {
        override fun run() {
            verificarFinDeCaminata()
            handler.postDelayed(this, CHECK_INTERVAL_MS)
        }
    }

    companion object {
        const val CHANNEL_ID = "pasos_channel"
        const val NOTIF_ID = 1
        const val ACTION_UPDATE = "com.tuapp.pasosapp.UPDATE"
        const val WALK_TIMEOUT_MS = 3 * 60 * 1000L
        const val CHECK_INTERVAL_MS = 30 * 1000L
        var isRunning: Boolean = false
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        prefs = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        dbHelper = DBHelper(this)
        fechaActual = hoyString()
        pasosHoy = prefs.getInt("pasos_$fechaActual", 0)
        horaInicioActividad = System.currentTimeMillis()

        val horaInicioServicio = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        prefs.edit()
            .putString("servicio_hora_inicio", horaInicioServicio)
            .putString("servicio_fecha_inicio", fechaActual)
            .remove("servicio_hora_fin")
            .apply()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val umbral = prefs.getFloat("sensibilidad_umbral", 1.2f)
        stepDetector = StepDetector({ onPasoDetectado() }, umbral)

        adquirirWakeLock()
        crearCanalNotificacion()
        startForeground(NOTIF_ID, construirNotificacion())
        handler.postDelayed(checkWalkRunnable, CHECK_INTERVAL_MS)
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
        val ahora = System.currentTimeMillis()

        if (!isWalking) {
            isWalking = true
            walkStartTime = ahora
            walkStartPasos = pasosHoy
            walkStartDistanciaKm = distanciaActualKm()
        }
        lastStepTimestamp = ahora

                pasosHoy++
        prefs.edit().putInt("pasos_$fechaActual", pasosHoy).apply()
        guardarEnDB()
        actualizarNotificacion()
        enviarBroadcast()
        PasosWidgetProvider.actualizarTodos(applicationContext)
    }

    private fun verificarFinDeCaminata() {
        if (!isWalking) return
        val ahora = System.currentTimeMillis()
        if (ahora - lastStepTimestamp > WALK_TIMEOUT_MS) {
            finalizarCaminataActual()
        }
    }

    private fun finalizarCaminataActual() {
        if (!isWalking) return
        val pasosCaminata = pasosHoy - walkStartPasos
        val distanciaCaminataKm = distanciaActualKm() - walkStartDistanciaKm
        val duracionSeg = (lastStepTimestamp - walkStartTime) / 1000
        val velProm = if (duracionSeg > 0) distanciaCaminataKm / (duracionSeg / 3600.0) else 0.0

        val sdfHora = SimpleDateFormat("HH:mm", Locale.getDefault())
        dbHelper.registrarCaminata(
            fechaActual,
            sdfHora.format(Date(walkStartTime)),
            sdfHora.format(Date(lastStepTimestamp)),
            pasosCaminata, distanciaCaminataKm, duracionSeg, velProm
        )
        isWalking = false
        enviarBroadcast()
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

    private fun distanciaActualKm(): Double {
        val alturaM = prefs.getFloat("altura_m", 1.70f)
        val zancadaM = alturaM * 0.414
        return (pasosHoy * zancadaM) / 1000.0
    }

    private fun guardarEnDB() {
        val pesoKg = prefs.getFloat("peso_kg", 70f)
        val distKm = distanciaActualKm()
        val calorias = pasosHoy * 0.04 * (pesoKg / 70.0)
        val tiempoSeg = (System.currentTimeMillis() - horaInicioActividad) / 1000

        dbHelper.guardarOActualizarDia(fechaActual, pasosHoy, distKm, calorias, tiempoSeg)
    }

    private fun enviarBroadcast() {
        val ahora = System.currentTimeMillis()
        val duracionCaminataSeg = if (isWalking) (ahora - walkStartTime) / 1000 else 0L
        val distanciaCaminataKm = if (isWalking) distanciaActualKm() - walkStartDistanciaKm else 0.0
        val velActualKmh = if (isWalking && duracionCaminataSeg > 0)
            distanciaCaminataKm / (duracionCaminataSeg / 3600.0) else 0.0
        val ritmoMinPorKm = if (velActualKmh > 0) 60.0 / velActualKmh else 0.0

        sendBroadcast(
            Intent(ACTION_UPDATE).apply {
                putExtra("pasos", pasosHoy)
                putExtra("distanciaKm", distanciaActualKm())
                putExtra("estaCaminando", isWalking)
                putExtra("duracionCaminataSeg", duracionCaminataSeg)
                putExtra("velocidadKmh", velActualKmh)
                putExtra("ritmoMinPorKm", ritmoMinPorKm)
                setPackage(packageName)
            }
        )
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
        val texto = if (isWalking) "Caminando — $pasosHoy pasos hoy" else "Pasos hoy: $pasosHoy"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Contando tus pasos")
            .setContentText(texto)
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
        isRunning = false
        if (isWalking) {
            finalizarCaminataActual()
        }
        val horaFinServicio = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        prefs.edit().putString("servicio_hora_fin", horaFinServicio).apply()

        sensorManager.unregisterListener(stepDetector)
        handler.removeCallbacks(checkWalkRunnable)
        wakeLock?.let { if (it.isHeld) it.release() }
        guardarEnDB()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
