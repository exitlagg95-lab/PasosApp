package com.tuapp.pasosapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import java.io.BufferedReader
import java.io.File
import java.io.FileWriter
import java.io.InputStreamReader

class PerfilFragment : Fragment() {

    private lateinit var prefs: SharedPreferences
    private lateinit var dbHelper: DBHelper

    private val REQUEST_IMPORTAR_CSV = 200

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_perfil, container, false)
        prefs = requireContext().getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        dbHelper = DBHelper(requireContext())

        cargarValoresActuales(view)

        view.findViewById<Button>(R.id.btnGuardarConfig).setOnClickListener { guardarValores(view) }
        view.findViewById<Button>(R.id.btnExportar).setOnClickListener { exportarDatos() }
                view.findViewById<Button>(R.id.btnImportar).setOnClickListener { elegirArchivoParaImportar() }
        view.findViewById<Button>(R.id.btnIgnorarOptimizacion).setOnClickListener { pedirIgnorarOptimizacion() }
        view.findViewById<Button>(R.id.btnRestablecer).setOnClickListener { confirmarRestablecer() }
        view.findViewById<Button>(R.id.btnReiniciarApp).setOnClickListener { confirmarReiniciarApp() }

        return view
    }

    private fun cargarValoresActuales(view: View) {
        view.findViewById<EditText>(R.id.etNombre).setText(prefs.getString("nombre_usuario", ""))
        val edad = prefs.getInt("edad", 0)
        view.findViewById<EditText>(R.id.etEdad).setText(if (edad > 0) edad.toString() else "")
        view.findViewById<EditText>(R.id.etObjetivo).setText(prefs.getInt("objetivo_diario", 7000).toString())
        view.findViewById<EditText>(R.id.etAltura).setText(prefs.getFloat("altura_m", 1.70f).toString())
        view.findViewById<EditText>(R.id.etPeso).setText(prefs.getFloat("peso_kg", 70f).toString())

        val unidadMillas = prefs.getBoolean("usar_millas", false)
        view.findViewById<RadioGroup>(R.id.rgUnidades).check(if (unidadMillas) R.id.rbMillas else R.id.rbKm)
        view.findViewById<CheckBox>(R.id.cbTemaOscuro).isChecked = prefs.getBoolean("tema_oscuro", false)

        val umbral = prefs.getFloat("sensibilidad_umbral", 1.2f)
        val idSensibilidad = when {
            umbral >= 1.5f -> R.id.rbSensBaja
            umbral <= 1.0f -> R.id.rbSensAlta
            else -> R.id.rbSensMedia
        }
        view.findViewById<RadioGroup>(R.id.rgSensibilidad).check(idSensibilidad)
    }

    private fun guardarValores(view: View) {
        val nombre = view.findViewById<EditText>(R.id.etNombre).text.toString()
        val edad = view.findViewById<EditText>(R.id.etEdad).text.toString().toIntOrNull() ?: 0
        val objetivo = view.findViewById<EditText>(R.id.etObjetivo).text.toString().toIntOrNull() ?: 7000
        val altura = view.findViewById<EditText>(R.id.etAltura).text.toString().toFloatOrNull() ?: 1.70f
        val peso = view.findViewById<EditText>(R.id.etPeso).text.toString().toFloatOrNull() ?: 70f
        val usarMillas = view.findViewById<RadioGroup>(R.id.rgUnidades).checkedRadioButtonId == R.id.rbMillas
        val temaOscuroAnterior = prefs.getBoolean("tema_oscuro", false)
        val temaOscuro = view.findViewById<CheckBox>(R.id.cbTemaOscuro).isChecked

        val umbralNuevo = when (view.findViewById<RadioGroup>(R.id.rgSensibilidad).checkedRadioButtonId) {
            R.id.rbSensBaja -> 1.6f
            R.id.rbSensAlta -> 0.9f
            else -> 1.2f
        }

        prefs.edit()
            .putString("nombre_usuario", nombre)
            .putInt("edad", edad)
            .putInt("objetivo_diario", objetivo)
            .putFloat("altura_m", altura)
            .putFloat("peso_kg", peso)
            .putBoolean("usar_millas", usarMillas)
            .putBoolean("tema_oscuro", temaOscuro)
            .putFloat("sensibilidad_umbral", umbralNuevo)
            .apply()

        if (StepForegroundService.isRunning) {
            requireContext().stopService(Intent(requireContext(), StepForegroundService::class.java))
            val intent = Intent(requireContext(), StepForegroundService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                requireContext().startForegroundService(intent)
            } else {
                requireContext().startService(intent)
            }
        }

        Toast.makeText(requireContext(), "Configuración guardada", Toast.LENGTH_SHORT).show()

        if (temaOscuro != temaOscuroAnterior) {
            AppCompatDelegate.setDefaultNightMode(
                if (temaOscuro) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
            requireActivity().recreate()
        }
    }

    private fun exportarDatos() {
        try {
            val archivo = File(requireContext().cacheDir, "mis_pasos_export.csv")
            val writer = FileWriter(archivo)
            writer.append("fecha,pasos,distancia_km,calorias,tiempo_activo_seg\n")
            writer.append(dbHelper.obtenerTodoElHistorialComoTexto())
            writer.flush()
            writer.close()

            val uri = FileProvider.getUriForFile(
                requireContext(), "${requireContext().packageName}.fileprovider", archivo
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Exportar historial"))
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "No se pudo exportar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun elegirArchivoParaImportar() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.type = "*/*"
        startActivityForResult(Intent.createChooser(intent, "Elegí el archivo CSV"), REQUEST_IMPORTAR_CSV)
    }

    private fun pedirIgnorarOptimizacion() {
        val pm = requireContext().getSystemService(Context.POWER_SERVICE) as PowerManager
        val paquete = requireContext().packageName

        if (pm.isIgnoringBatteryOptimizations(paquete)) {
            Toast.makeText(requireContext(), "Ya está permitido ✅", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            intent.data = Uri.parse("package:$paquete")
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "No se pudo abrir el ajuste: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMPORTAR_CSV && resultCode == Activity.RESULT_OK) {
            val uri: Uri? = data?.data
            if (uri != null) {
                confirmarImportacion(uri)
            }
        }
    }

    private fun confirmarImportacion(uri: Uri) {
        AlertDialog.Builder(requireContext())
            .setTitle("Importar historial")
            .setMessage("Esto va a agregar (o reemplazar si coincide la fecha) los días del archivo elegido a tu historial actual. ¿Confirmás?")
            .setPositiveButton("Importar") { _, _ -> importarCsv(uri) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun importarCsv(uri: Uri) {
        try {
            val inputStream = requireContext().contentResolver.openInputStream(uri)
            if (inputStream == null) {
                Toast.makeText(requireContext(), "No se pudo abrir el archivo", Toast.LENGTH_LONG).show()
                return
            }

            val reader = BufferedReader(InputStreamReader(inputStream))
            var primeraLinea = true
            var contador = 0

            reader.forEachLine { linea ->
                if (primeraLinea) {
                    primeraLinea = false
                    return@forEachLine
                }
                if (linea.isBlank()) return@forEachLine

                val partes = linea.split(",")
                if (partes.size >= 5) {
                    val fecha = partes[0].trim()
                    val pasos = partes[1].trim().toIntOrNull() ?: 0
                    val distKm = partes[2].trim().toDoubleOrNull() ?: 0.0
                    val calorias = partes[3].trim().toDoubleOrNull() ?: 0.0
                    val tiempoSeg = partes[4].trim().toLongOrNull() ?: 0L

                    dbHelper.guardarOActualizarDia(fecha, pasos, distKm, calorias, tiempoSeg)
                    contador++
                }
            }
            reader.close()

            Toast.makeText(requireContext(), "Se importaron $contador día(s) correctamente", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Error al importar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmarRestablecer() {
        AlertDialog.Builder(requireContext())
            .setTitle("Restablecer historial")
            .setMessage("Esto borra TODO el historial de pasos, distancia y calorías guardado. No se puede deshacer. ¿Confirmás?")
            .setPositiveButton("Sí, borrar todo") { _, _ ->
                dbHelper.borrarTodoElHistorial()
                val hoy = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                prefs.edit().remove("pasos_$hoy").apply()
                Toast.makeText(requireContext(), "Datos restablecidos", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun confirmarReiniciarApp() {
        AlertDialog.Builder(requireContext())
            .setTitle("Reiniciar app")
            .setMessage("Esto detiene el conteo de pasos, borra TODOS los datos (historial y configuración) y reinicia la app desde cero. ¿Confirmás?")
            .setPositiveButton("Sí, reiniciar") { _, _ ->
                requireContext().stopService(Intent(requireContext(), StepForegroundService::class.java))
                dbHelper.borrarTodoElHistorial()
                prefs.edit().clear().apply()

                val intent = Intent(requireContext(), MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                requireActivity().finish()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
