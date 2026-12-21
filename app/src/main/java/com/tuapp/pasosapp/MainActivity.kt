package com.tuapp.pasosapp

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2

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
        viewPager = findViewById(R.id.viewPager)
        viewPager.adapter = PagerAdapter(this)
        viewPager.offscreenPageLimit = 4

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val id = when (position) {
                    0 -> R.id.nav_inicio
                    1 -> R.id.nav_actividad
                    2 -> R.id.nav_estadisticas
                    3 -> R.id.nav_rutas
                    else -> R.id.nav_perfil
                }
                bottomNav.menu.findItem(id).isChecked = true

                val fragmento = supportFragmentManager.findFragmentByTag("f$position")
                (fragmento as? Refrescable)?.refrescar()
            }
        })

        bottomNav.setOnItemSelectedListener { item ->
            val posicion = when (item.itemId) {
                R.id.nav_inicio -> 0
                R.id.nav_actividad -> 1
                R.id.nav_estadisticas -> 2
                R.id.nav_rutas -> 3
                else -> 4
            }
            viewPager.setCurrentItem(posicion, true)
            true
        }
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
