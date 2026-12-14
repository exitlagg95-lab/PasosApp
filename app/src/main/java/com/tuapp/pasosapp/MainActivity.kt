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
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var dbHelper: DBHelper
    private lateinit var tvPasosHoy: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvCalorias: TextView
    private lateinit var tvTiempoActivo: TextView

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pasos = intent?.getIntExtra("pasos", 0) ?: 0
            actualizarUI(pasos)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        dbHelper = DBHelper(this)

        tvPasosHoy = findViewById(R.id.tvPasosHoy)
        tvDistancia = findViewById(R.id.tvDistancia)
        tvCalorias = findViewById(R.id.tvCalorias)
        tvTiempoActivo = findViewById(R.id.tvTiempoActivo)

        val etAltura = findViewById<EditText>(R.id.etAltura)
        val etPeso = findViewById<EditText>(R.id.etPeso)
        etAltura.setText(prefs.getFloat("altura_m", 1.70f).toString())
        etPeso.setText(prefs.getFloat("peso_kg", 70f).toString())

        findViewById<Button>(R.id.btnGuardar).setOnClickListener {
            val altura = etAltura.text.toString().toFloatOrNull() ?: 1.70f
            val peso = etPeso.text.toString().toFloatOrNull() ?: 70f
            prefs.edit().putFloat("altura_m", altura).putFloat("peso_kg", peso).apply()
        }

        iniciarServicio()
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
        actualizarUI(prefs.getInt("pasos_$hoy", 0))
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
    }

    private fun actualizarUI(pasos: Int) {
        val altura = prefs.getFloat("altura_m", 1.70f)
        val peso = prefs.getFloat("peso_kg", 70f)
        val zancada = altura * 0.414
        val distKm = (pasos * zancada) / 1000.0
        val calorias = pasos * 0.04 * (peso / 70.0)

        tvPasosHoy.text = pasos.toString()
        tvDistancia.text = "Distancia: %.2f km".format(distKm)
        tvCalorias.text = "Calorías: %.0f kcal".format(calorias)
    }
}
