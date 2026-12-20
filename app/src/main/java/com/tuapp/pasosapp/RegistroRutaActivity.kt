package com.tuapp.pasosapp

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class RegistroRutaActivity : AppCompatActivity() {

    private lateinit var tvEstado: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvCalleActual: TextView
    private lateinit var btnToggle: Button

    private val REQUEST_LOCATION = 100

        private val calleHandler = Handler(Looper.getMainLooper())
    private var ultimoPuntoGeocodificado: Pair<Double, Double>? = null
    private val calleRunnable = object : Runnable {
        override fun run() {
            actualizarCalleActual()
            calleHandler.postDelayed(this, 15000L)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val distKm = intent.getDoubleExtra("distanciaKm", 0.0)
            val duracionSeg = intent.getLongExtra("duracionSeg", 0L)
            val velKmh = intent.getDoubleExtra("velocidadKmh", 0.0)
            actualizarUI(distKm, duracionSeg, velKmh)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro_ruta)
        title = "Registrar ruta"

        tvEstado = findViewById(R.id.tvEstadoRuta)
        tvDistancia = findViewById(R.id.tvDistanciaRuta)
        tvTiempo = findViewById(R.id.tvTiempoRuta)
        tvVelocidad = findViewById(R.id.tvVelocidadRuta)
        tvCalleActual = findViewById(R.id.tvCalleActual)
        btnToggle = findViewById(R.id.btnToggleRuta)

        btnToggle.setOnClickListener {
            if (RouteTrackingService.isRunning) detenerYGuardar() else verificarGpsYPedirPermiso()
        }

        actualizarBoton()
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(receiver, IntentFilter(RouteTrackingService.ACTION_UPDATE))
        actualizarBoton()

        val service = RouteTrackingServiceHolder.instance
        if (RouteTrackingService.isRunning && service != null) {
            val estado = service.obtenerEstadoActual()
            actualizarUI(estado[0].toDouble(), estado[1].toLong(), estado[2].toDouble())
            calleHandler.post(calleRunnable)
        } else {
            tvCalleActual.text = ""
        }
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
        calleHandler.removeCallbacks(calleRunnable)
    }

        private fun actualizarCalleActual() {
        val service = RouteTrackingServiceHolder.instance ?: return
        val punto = service.obtenerUltimoPunto() ?: return

        // Solo volvemos a buscar la calle si nos movimos una distancia real
        // (al menos 15 metros) desde la última vez que la buscamos.
        val anterior = ultimoPuntoGeocodificado
        if (anterior != null) {
            val distancia = android.location.Location("").apply {
                latitude = anterior.first; longitude = anterior.second
            }.distanceTo(android.location.Location("").apply {
                latitude = punto.first; longitude = punto.second
            })
            if (distancia < 15f) return
        }
        ultimoPuntoGeocodificado = punto

        Thread {
            try {
                if (Geocoder.isPresent()) {
                    val geocoder = Geocoder(this, Locale.getDefault())
                    @Suppress("DEPRECATION")
                    val direcciones = geocoder.getFromLocation(punto.first, punto.second, 1)
                    val calle = direcciones?.firstOrNull()?.thoroughfare

                    runOnUiThread {
                        tvCalleActual.text = if (!calle.isNullOrBlank()) {
                            "📍 Calle: $calle"
                        } else {
                            "📍 Calle: no identificada"
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvCalleActual.text = "📍 Calle: sin conexión para identificarla"
                }
            }
        }.start()
    }

    private fun verificarGpsYPedirPermiso() {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val gpsActivado = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)

        if (!gpsActivado) {
            AlertDialog.Builder(this)
                .setTitle("GPS desactivado")
                .setMessage("Necesitás activar la ubicación del teléfono para registrar una ruta. Te llevo a los ajustes.")
                .setPositiveButton("Ir a ajustes") { _, _ ->
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }

        pedirPermisoEIniciar()
    }

    private fun pedirPermisoEIniciar() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQUEST_LOCATION
            )
        } else {
            iniciarServicio()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_LOCATION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                iniciarServicio()
            } else {
                Toast.makeText(this, "Se necesita el permiso de ubicación para registrar rutas", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun iniciarServicio() {
        RouteTrackingService.isRunning = true
        val intent = Intent(this, RouteTrackingService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        Toast.makeText(this, "Ruta iniciada — podés bloquear la pantalla, seguirá registrando", Toast.LENGTH_LONG).show()
        actualizarBoton()
        calleHandler.post(calleRunnable)
    }

    private fun detenerYGuardar() {
        val service = RouteTrackingServiceHolder.instance
        if (service == null || service.cantidadPuntos() < 1) {
            RouteTrackingService.isRunning = false
            stopService(Intent(this, RouteTrackingService::class.java))
            actualizarBoton()
            calleHandler.removeCallbacks(calleRunnable)
            Toast.makeText(this, "No se detectó señal de GPS, no hay nada para guardar", Toast.LENGTH_LONG).show()
            return
        }

        val input = EditText(this)
        input.hint = "Nombre de la ruta (ej: Vuelta al parque)"
        AlertDialog.Builder(this)
            .setTitle("Guardar ruta")
            .setView(input)
            .setPositiveButton("Guardar") { _, _ ->
                val nombre = input.text.toString().ifBlank { "Ruta sin nombre" }
                service.finalizarYGuardar(nombre)
                RouteTrackingService.isRunning = false
                stopService(Intent(this, RouteTrackingService::class.java))
                calleHandler.removeCallbacks(calleRunnable)
                Toast.makeText(this, "Ruta guardada", Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton("Descartar") { _, _ ->
                RouteTrackingService.isRunning = false
                stopService(Intent(this, RouteTrackingService::class.java))
                calleHandler.removeCallbacks(calleRunnable)
                finish()
            }
            .show()
    }

    private fun actualizarBoton() {
        if (RouteTrackingService.isRunning) {
            tvEstado.text = "✅ Ruta iniciada"
            btnToggle.text = "⏹ Detener y guardar ruta"
        } else {
            tvEstado.text = "🛑 Ruta detenida"
            btnToggle.text = "▶ Iniciar ruta"
        }
    }

    private fun actualizarUI(distKm: Double, duracionSeg: Long, velKmh: Double) {
        tvDistancia.text = "Distancia: %.2f km".format(distKm)
        tvTiempo.text = "Tiempo: %02d:%02d".format(duracionSeg / 60, duracionSeg % 60)
        tvVelocidad.text = "Velocidad: %.1f km/h".format(velKmh)
    }
}
