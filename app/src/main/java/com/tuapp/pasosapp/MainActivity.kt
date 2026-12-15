package com.tuapp.pasosapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var dbHelper: DBHelper
    private lateinit var tvPasosHoy: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvCalorias: TextView
    private lateinit var tvEstadoCaminata: TextView
    private lateinit var tvCronometro: TextView
    private lateinit var tvVelocidadRitmo: TextView
    private lateinit var tvObjetivo: TextView
    private lateinit var progressObjetivo: ProgressBar

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val pasos = intent.getIntExtra("pasos", 0)
            val distanciaKm = intent.getDoubleExtra("distanciaKm", 0.0)
            val estaCaminando = intent.getBooleanExtra("estaCaminando", false)
            val duracionSeg = intent.getLongExtra("duracionCaminataSeg", 0L)
            val velKmh = intent.getDoubleExtra("velocidadKmh", 0.0)
            val ritmoMinKm = intent.getDoubleExtra("ritmoMinPorKm", 0.0)
            actualizarUI(pasos, distanciaKm, estaCaminando, duracionSeg, velKmh, ritmoMinKm)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Thread.setDefaultUncaughtExceptionHandler(CrashHandler(applicationContext))

        prefs = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        AppCompatDelegate.setDefaultNightMode(
            if (prefs.getBoolean("tema_oscuro", false)) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )

        setContentView(R.layout.activity_main)

        dbHelper = DBHelper(this)

        tvPasosHoy = findViewById(R.id.tvPasosHoy)
        tvDistancia = findViewById(R.id.tvDistancia)
        tvCalorias = findViewById(R.id.tvCalorias)
        tvEstadoCaminata = findViewById(R.id.tvEstadoCaminata)
        tvCronometro = findViewById(R.id.tvCronometro)
        tvVelocidadRitmo = findViewById(R.id.tvVelocidadRitmo)
        tvObjetivo = findViewById(R.id.tvObjetivo)
        progressObjetivo = findViewById(R.id.progressObjetivo)

        val etAltura = findViewById<EditText>(R.id.etAltura)
        val etPeso = findViewById<EditText>(R.id.etPeso)
        etAltura.setText(prefs.getFloat("altura_m", 1.70f).toString())
        etPeso.setText(prefs.getFloat("peso_kg", 70f).toString())

        findViewById<Button>(R.id.btnGuardar).setOnClickListener {
            val altura = etAltura.text.toString().toFloatOrNull() ?: 1.70f
            val peso = etPeso.text.toString().toFloatOrNull() ?: 70f
            prefs.edit().putFloat("altura_m", altura).putFloat("peso_kg", peso).apply()
            Toast.makeText(this, "Datos guardados", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnEstadisticas).setOnClickListener {
            startActivity(Intent(this, EstadisticasActivity::class.java))
        }

        findViewById<Button>(R.id.btnConfiguracion).setOnClickListener {
            startActivity(Intent(this, ConfiguracionActivity::class.java))
        }

        iniciarServicio()
        mostrarUltimoCrashSiExiste()
    }

    private fun mostrarUltimoCrashSiExiste() {
        val crash = prefs.getString("ultimo_crash", null)
        if (crash != null) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Último error detectado")
                .setMessage(crash)
                .setPositiveButton("Entendido") { _, _ ->
                    prefs.edit().remove("ultimo_crash").apply()
                }
                .setNegativeButton("Cerrar sin borrar", null)
                .show()
        }
    }

    private fun iniciarServicio() {
        val intent = Intent(this, StepForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(receiver, IntentFilter(StepForegroundService.ACTION_UPDATE))
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val diaGuardado = dbHelper.obtenerDia(hoy)
        actualizarUI(
            prefs.getInt("pasos_$hoy", 0),
            diaGuardado?.distanciaKm ?: 0.0,
            false, 0L, 0.0, 0.0
        )
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
    }

    private fun actualizarUI(
        pasos: Int, distanciaKm: Double, estaCaminando: Boolean,
        duracionSeg: Long, velKmh: Double, ritmoMinKm: Double
    ) {
        val peso = prefs.getFloat("peso_kg", 70f)
        val calorias = pasos * 0.04 * (peso / 70.0)
        val usarMillas = prefs.getBoolean("usar_millas", false)

        tvPasosHoy.text = pasos.toString()

        if (usarMillas) {
            val millas = distanciaKm * 0.621371
            tvDistancia.text = "Distancia: %.2f mi".format(millas)
        } else {
            tvDistancia.text = "Distancia: %.2f km".format(distanciaKm)
        }

        tvCalorias.text = "Calorías: %.0f kcal".format(calorias)

        val objetivo = prefs.getInt("objetivo_diario", 7000)
        val progreso = if (objetivo > 0) ((pasos.toFloat() / objetivo) * 100).toInt().coerceAtMost(100) else 0
        progressObjetivo.max = 100
        progressObjetivo.progress = progreso
        tvObjetivo.text = if (pasos >= objetivo) {
            "🎉 ¡Objetivo cumplido! ($pasos / $objetivo)"
        } else {
            "Objetivo: $pasos / $objetivo pasos ($progreso%)"
        }

        if (estaCaminando) {
            tvEstadoCaminata.text = "🚶 Caminando"
            val minutos = duracionSeg / 60
            val segundos = duracionSeg % 60
            tvCronometro.text = "Tiempo: %02d:%02d".format(minutos, segundos)
            tvVelocidadRitmo.text = if (velKmh > 0)
                "Velocidad: %.1f km/h · Ritmo: %.1f min/km".format(velKmh, ritmoMinKm)
            else "Velocidad: calculando..."
        } else {
            tvEstadoCaminata.text = "⏸ Detenido"
            tvCronometro.text = ""
            tvVelocidadRitmo.text = ""
        }
    }
}
