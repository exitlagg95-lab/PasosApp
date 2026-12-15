package com.tuapp.pasosapp

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Thread.setDefaultUncaughtExceptionHandler(CrashHandler(applicationContext))

        val prefs = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        AppCompatDelegate.setDefaultNightMode(
            if (prefs.getBoolean("tema_oscuro", false)) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )

        setContentView(R.layout.activity_main)

        iniciarServicio()
        mostrarUltimoCrashSiExiste()

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        if (savedInstanceState == null) {
            cambiarFragmento(InicioFragment())
        }
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_inicio -> cambiarFragmento(InicioFragment())
                R.id.nav_actividad -> cambiarFragmento(ActividadFragment())
                R.id.nav_estadisticas -> cambiarFragmento(EstadisticasFragment())
                R.id.nav_rutas -> cambiarFragmento(RutasFragment())
                R.id.nav_perfil -> cambiarFragmento(PerfilFragment())
            }
            true
        }
    }

    private fun cambiarFragmento(fragment: androidx.fragment.app.Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    private fun mostrarUltimoCrashSiExiste() {
        val prefs = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        val crash = prefs.getString("ultimo_crash", null)
        if (crash != null) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Último error detectado")
                .setMessage(crash)
                .setPositiveButton("Entendido") { _, _ -> prefs.edit().remove("ultimo_crash").apply() }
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
}
