package com.tuapp.pasosapp

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileWriter

class ConfiguracionActivity : AppCompatActivity() {

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var dbHelper: DBHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracion)
        title = "Perfil y configuración"

        prefs = getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        dbHelper = DBHelper(this)

        cargarValoresActuales()

        findViewById<android.widget.Button>(R.id.btnGuardarConfig).setOnClickListener {
            guardarValores()
        }
        findViewById<android.widget.Button>(R.id.btnExportar).setOnClickListener {
            exportarDatos()
        }
        findViewById<android.widget.Button>(R.id.btnRestablecer).setOnClickListener {
            confirmarRestablecer()
        }
    }

    private fun cargarValoresActuales() {
        findViewById<EditText>(R.id.etNombre).setText(prefs.getString("nombre_usuario", ""))
        val edad = prefs.getInt("edad", 0)
        findViewById<EditText>(R.id.etEdad).setText(if (edad > 0) edad.toString() else "")
        findViewById<EditText>(R.id.etObjetivo).setText(prefs.getInt("objetivo_diario", 7000).toString())

        val unidadMillas = prefs.getBoolean("usar_millas", false)
        findViewById<RadioGroup>(R.id.rgUnidades).check(
            if (unidadMillas) R.id.rbMillas else R.id.rbKm
        )

        val temaOscuro = prefs.getBoolean("tema_oscuro", false)
        findViewById<CheckBox>(R.id.cbTemaOscuro).isChecked = temaOscuro
    }

    private fun guardarValores() {
        val nombre = findViewById<EditText>(R.id.etNombre).text.toString()
        val edad = findViewById<EditText>(R.id.etEdad).text.toString().toIntOrNull() ?: 0
        val objetivo = findViewById<EditText>(R.id.etObjetivo).text.toString().toIntOrNull() ?: 7000
        val usarMillas = findViewById<RadioGroup>(R.id.rgUnidades).checkedRadioButtonId == R.id.rbMillas
        val temaOscuro = findViewById<CheckBox>(R.id.cbTemaOscuro).isChecked

        prefs.edit()
            .putString("nombre_usuario", nombre)
            .putInt("edad", edad)
            .putInt("objetivo_diario", objetivo)
            .putBoolean("usar_millas", usarMillas)
            .putBoolean("tema_oscuro", temaOscuro)
            .apply()

        AppCompatDelegate.setDefaultNightMode(
            if (temaOscuro) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )

        Toast.makeText(this, "Configuración guardada", Toast.LENGTH_SHORT).show()
    }

    private fun exportarDatos() {
        try {
            val archivo = File(cacheDir, "mis_pasos_export.csv")
            val writer = FileWriter(archivo)
            writer.append("fecha,pasos,distancia_km,calorias,tiempo_activo_seg\n")

            val filas = dbHelper.obtenerTodoElHistorialComoTexto()
            writer.append(filas)
            writer.flush()
            writer.close()

            val uri = FileProvider.getUriForFile(
                this, "${packageName}.fileprovider", archivo
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Exportar historial"))
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo exportar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmarRestablecer() {
        AlertDialog.Builder(this)
            .setTitle("Restablecer datos")
            .setMessage("Esto borra TODO el historial de pasos, distancia y calorías guardado. No se puede deshacer. ¿Confirmás?")
            .setPositiveButton("Sí, borrar todo") { _, _ ->
                dbHelper.borrarTodoElHistorial()
                prefs.edit().remove("pasos_" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())).apply()
                Toast.makeText(this, "Datos restablecidos", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
