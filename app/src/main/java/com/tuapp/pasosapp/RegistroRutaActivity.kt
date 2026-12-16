package com.tuapp.pasosapp

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class RegistroRutaActivity : AppCompatActivity() {

    private lateinit var tvEstado: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var btnToggle: Button

    private val REQUEST_LOCATION = 100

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
        btnToggle = findViewById(R.id.btnToggleRuta)

        btnToggle.setOnClickListener {
            if (RouteTrackingService.isRunning) detenerYGuardar() else pedirPermisoEIniciar()
        }

        actualizarBoton()
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(receiver, IntentFilter(RouteTrackingService.ACTION_UPDATE))
        actualizarBoton()
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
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
        val intent = Intent(this, RouteTrackingService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        Toast.makeText(this, "Ruta iniciada — podés bloquear la pantalla, seguirá registrando", Toast.LENGTH_LONG).show()
        tvEstado.text = "📍 Rastreando..."
        actualizarBoton()
    }

    private fun detenerYGuardar() {
        val serviceConn = object : android.content.ServiceConnection {
            override fun onServiceConnected(name: android.content.ComponentName?, binder: android.os.IBinder?) {}
            override fun onServiceDisconnected(name: android.content.ComponentName?) {}
        }

        // Como el servicio no usa binding, guardamos pidiéndole directamente via una instancia estática simple
        val service = RouteTrackingServiceHolder.instance
        if (service == null || service.cantidadPuntos() < 2) {
            stopService(Intent(this, RouteTrackingService::class.java))
            tvEstado.text = "⏸ Detenido"
            actualizarBoton()
            Toast.makeText(this, "No se registraron suficientes puntos para guardar", Toast.LENGTH_LONG).show()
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
                stopService(Intent(this, RouteTrackingService::class.java))
                Toast.makeText(this, "Ruta guardada", Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton("Descartar") { _, _ ->
                stopService(Intent(this, RouteTrackingService::class.java))
                finish()
            }
            .show()
    }

    private fun actualizarBoton() {
        if (RouteTrackingService.isRunning) {
            tvEstado.text = "📍 Rastreando..."
            btnToggle.text = "⏹ Detener y guardar ruta"
        } else {
            tvEstado.text = "⏸ Detenido"
            btnToggle.text = "▶ Iniciar ruta"
        }
    }

    private fun actualizarUI(distKm: Double, duracionSeg: Long, velKmh: Double) {
        tvDistancia.text = "Distancia: %.2f km".format(distKm)
        tvTiempo.text = "Tiempo: %02d:%02d".format(duracionSeg / 60, duracionSeg % 60)
        tvVelocidad.text = "Velocidad: %.1f km/h".format(velKmh)
    }
}
