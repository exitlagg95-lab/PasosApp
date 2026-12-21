package com.tuapp.pasosapp

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RouteTrackingService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var dbHelper: DBHelper
    private var wakeLock: PowerManager.WakeLock? = null

    private var puntos = mutableListOf<Triple<Double, Double, Long>>()
    private var distanciaTotalM = 0.0
    private var horaInicio = ""
    private var tiempoInicioMs = 0L
    private var ultimaVelocidadMs = 0f

    private val tickHandler = android.os.Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            enviarBroadcast()
            actualizarNotificacion()
            tickHandler.postDelayed(this, 1000L)
        }
    }

    companion object {
        const val CHANNEL_ID = "ruta_channel"
        const val NOTIF_ID = 2
        const val ACTION_UPDATE = "com.tuapp.pasosapp.RUTA_UPDATE"
        var isRunning: Boolean = false
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            procesarNuevaUbicacion(location)
        }
    }

    private fun procesarNuevaUbicacion(location: Location) {
        // Ignoramos solo lecturas MUY malas (más de 80m de error)
        if (location.accuracy > 80f) return

        if (puntos.isNotEmpty()) {
            val (latAnt, lonAnt, tsAnt) = puntos.last()
            val anterior = Location("").apply { latitude = latAnt; longitude = lonAnt }
            val distanciaDesdeUltimo = anterior.distanceTo(location)
            val tiempoSeg = (System.currentTimeMillis() - tsAnt) / 1000.0

            // Descartamos "saltos" con velocidad imposible caminando (> 25 km/h ≈ 7 m/s)
            val velocidadImplicadaMs = if (tiempoSeg > 0) distanciaDesdeUltimo / tiempoSeg else 0.0
            if (velocidadImplicadaMs > 7.0 && distanciaDesdeUltimo > 15f) {
                return
            }

            distanciaTotalM += distanciaDesdeUltimo
        }
        puntos.add(Triple(location.latitude, location.longitude, System.currentTimeMillis()))
        ultimaVelocidadMs = location.speed
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        RouteTrackingServiceHolder.instance = this
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        dbHelper = DBHelper(this)

        puntos.clear()
        distanciaTotalM = 0.0
        tiempoInicioMs = System.currentTimeMillis()
        horaInicio = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        adquirirWakeLock()
        crearCanalNotificacion()
        startForeground(NOTIF_ID, construirNotificacion())
        tickHandler.post(tickRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                .setMinUpdateDistanceMeters(3f)
                .build()
            try {
                fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
            } catch (e: SecurityException) { }
        }
        return START_STICKY
    }

    fun obtenerEstadoActual(): FloatArray {
        val duracionSeg = (System.currentTimeMillis() - tiempoInicioMs) / 1000f
        return floatArrayOf((distanciaTotalM / 1000.0).toFloat(), duracionSeg, ultimaVelocidadMs * 3.6f)
    }

    fun obtenerUltimoPunto(): Pair<Double, Double>? {
        return puntos.lastOrNull()?.let { it.first to it.second }
    }

    private fun enviarBroadcast() {
        val duracionSeg = (System.currentTimeMillis() - tiempoInicioMs) / 1000
        sendBroadcast(
            Intent(ACTION_UPDATE).apply {
                putExtra("distanciaKm", distanciaTotalM / 1000.0)
                putExtra("duracionSeg", duracionSeg)
                putExtra("velocidadKmh", ultimaVelocidadMs * 3.6)
                setPackage(packageName)
            }
        )
    }

    private fun adquirirWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PasosApp::RouteLock")
        wakeLock?.setReferenceCounted(false)
        wakeLock?.acquire(4 * 60 * 60 * 1000L)
    }

    private fun crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Registro de ruta",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Notificación de ruta GPS en curso" }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun construirNotificacion(): Notification {
        val intent = Intent(this, RegistroRutaActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
        val distKm = distanciaTotalM / 1000.0
        val duracionSeg = (System.currentTimeMillis() - tiempoInicioMs) / 1000
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Registrando ruta")
            .setContentText("%.2f km · %02d:%02d".format(distKm, duracionSeg / 60, duracionSeg % 60))
            .setSmallIcon(android.R.drawable.ic_menu_mapmode)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun actualizarNotificacion() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, construirNotificacion())
    }

    fun finalizarYGuardar(nombre: String): Long {
        val fecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val horaFin = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val duracionSeg = (System.currentTimeMillis() - tiempoInicioMs) / 1000
        val distanciaKm = distanciaTotalM / 1000.0

        val rutaId = dbHelper.guardarRuta(nombre, fecha, horaInicio, horaFin, distanciaKm, duracionSeg)
        for ((lat, lon, ts) in puntos) {
            dbHelper.guardarPuntoRuta(rutaId, lat, lon, ts)
        }
        return rutaId
    }

    fun cantidadPuntos(): Int = puntos.size

    override fun onDestroy() {
        isRunning = false
        RouteTrackingServiceHolder.instance = null
        tickHandler.removeCallbacks(tickRunnable)
        fusedLocationClient.removeLocationUpdates(locationCallback)
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
