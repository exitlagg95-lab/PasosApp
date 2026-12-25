package com.tuapp.pasosapp

import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InicioFragment : Fragment(), Refrescable {

    private lateinit var prefs: SharedPreferences
    private lateinit var dbHelper: DBHelper
    private lateinit var tvPasosHoy: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvCalorias: TextView
    private lateinit var tvObjetivo: TextView
    private lateinit var gaugeView: CircularGaugeView
    private lateinit var contenedorResumenes: LinearLayout
    private lateinit var btnToggleConteo: Button

    private var pasosActuales = 0
    private var distanciaActualKm = 0.0
    private var caloriasActuales = 0.0

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            actualizarUI(intent.getIntExtra("pasos", 0), intent.getDoubleExtra("distanciaKm", 0.0))
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_inicio, container, false)
        prefs = requireContext().getSharedPreferences("pasos_prefs", Context.MODE_PRIVATE)
        dbHelper = DBHelper(requireContext())

        tvPasosHoy = view.findViewById(R.id.tvPasosHoy)
        tvDistancia = view.findViewById(R.id.tvDistancia)
        tvCalorias = view.findViewById(R.id.tvCalorias)
        tvObjetivo = view.findViewById(R.id.tvObjetivo)
              gaugeView = view.findViewById(R.id.gaugeView)
        contenedorResumenes = view.findViewById(R.id.contenedorResumenes)
        btnToggleConteo = view.findViewById(R.id.btnToggleConteo)

        view.findViewById<Button>(R.id.btnGuardarResumen).setOnClickListener {
            guardarResumenActual()
        }

        btnToggleConteo.setOnClickListener { toggleServicio() }

        view.findViewById<Button>(R.id.btnBorrarInicio).setOnClickListener { confirmarBorrarInicio() }

        return view
    }

    override fun onResume() {
        super.onResume()
        requireContext().registerReceiver(receiver, IntentFilter(StepForegroundService.ACTION_UPDATE))
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val diaGuardado = dbHelper.obtenerDia(hoy)
        actualizarUI(prefs.getInt("pasos_$hoy", 0), diaGuardado?.distanciaKm ?: 0.0)
        cargarResumenesGuardados()
        actualizarBotonConteo()
    }

    override fun onPause() {
        super.onPause()
        requireContext().unregisterReceiver(receiver)
    }

    override fun refrescar() {
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val diaGuardado = dbHelper.obtenerDia(hoy)
        actualizarUI(prefs.getInt("pasos_$hoy", 0), diaGuardado?.distanciaKm ?: 0.0)
        cargarResumenesGuardados()
        actualizarBotonConteo()
    }

    private fun toggleServicio() {
        val intent = Intent(requireContext(), StepForegroundService::class.java)
        if (StepForegroundService.isRunning) {
            requireContext().stopService(intent)
            Toast.makeText(requireContext(), "Conteo de pasos detenido", Toast.LENGTH_SHORT).show()
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                requireContext().startForegroundService(intent)
            } else {
                requireContext().startService(intent)
            }
            Toast.makeText(requireContext(), "Conteo de pasos iniciado", Toast.LENGTH_SHORT).show()
        }
        view?.postDelayed({ actualizarBotonConteo() }, 500)
    }

    private fun actualizarBotonConteo() {
        btnToggleConteo.text = if (StepForegroundService.isRunning)
            "⏹ Detener conteo de pasos" else "▶ Iniciar conteo de pasos"
    }

    private fun actualizarUI(pasos: Int, distanciaKm: Double) {
        val peso = prefs.getFloat("peso_kg", 70f)
        val calorias = pasos * 0.04 * (peso / 70.0)
        val usarMillas = prefs.getBoolean("usar_millas", false)

        pasosActuales = pasos
        distanciaActualKm = distanciaKm
        caloriasActuales = calorias

        tvPasosHoy.text = pasos.toString()
        tvDistancia.text = if (usarMillas) "%.2f mi".format(distanciaKm * 0.621371)
            else "%.2f km".format(distanciaKm)
        tvCalorias.text = "%.0f kcal".format(calorias)

        val objetivo = prefs.getInt("objetivo_diario", 7000)
        val progreso = if (objetivo > 0) (pasos.toFloat() / objetivo).coerceAtMost(1f) else 0f
        gaugeView.setProgreso(progreso)

        val porcentaje = (progreso * 100).toInt()
        tvObjetivo.text = if (pasos >= objetivo) "🎉 ¡Objetivo cumplido! ($pasos/$objetivo)"
            else "Objetivo: $pasos / $objetivo ($porcentaje%)"
    }

    private fun guardarResumenActual() {
        val input = EditText(requireContext())
        input.hint = "Nombre (opcional, ej: Mañana)"
        AlertDialog.Builder(requireContext())
            .setTitle("Guardar resumen de hoy")
            .setMessage("$pasosActuales pasos · %.2f km · %.0f kcal".format(distanciaActualKm, caloriasActuales))
            .setView(input)
            .setPositiveButton("Guardar") { _, _ ->
                val nombre = input.text.toString().ifBlank {
                    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                }
                dbHelper.guardarResumenManual(nombre, pasosActuales, distanciaActualKm, caloriasActuales)
                Toast.makeText(requireContext(), "Resumen guardado", Toast.LENGTH_SHORT).show()
                cargarResumenesGuardados()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun cargarResumenesGuardados() {
        contenedorResumenes.removeAllViews()
        val resumenes = dbHelper.obtenerResumenesGuardados()

        if (resumenes.isEmpty()) return

        val titulo = TextView(requireContext())
        titulo.text = "Resúmenes guardados"
        titulo.textSize = 16f
        titulo.setTextColor(android.graphics.Color.parseColor("#7FD6F2"))
        titulo.setPadding(0, 16, 0, 8)
        titulo.setTypeface(null, android.graphics.Typeface.BOLD)
        contenedorResumenes.addView(titulo)

        for (r in resumenes) {
            val item = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_ruta, contenedorResumenes, false)

            item.findViewById<TextView>(R.id.tvNombreItem).text = r.nombre
            item.findViewById<TextView>(R.id.tvInfoItem).text =
                "${r.fecha} ${r.hora} · ${r.pasos} pasos · %.2f km · %.0f kcal".format(r.distanciaKm, r.calorias)

            item.setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle("Borrar resumen")
                    .setMessage("¿Borrar \"${r.nombre}\"?")
                    .setPositiveButton("Borrar") { _, _ ->
                        dbHelper.borrarResumenGuardado(r.id)
                        cargarResumenesGuardados()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
            contenedorResumenes.addView(item)
        }
    }

    private fun confirmarBorrarInicio() {
        AlertDialog.Builder(requireContext())
            .setTitle("Borrar datos de Inicio")
            .setMessage("Esto borra los resúmenes guardados manualmente Y reinicia el contador de pasos de hoy a cero. No afecta las estadísticas de otros días ni las rutas. ¿Confirmás?")
            .setPositiveButton("Borrar") { _, _ ->
                val resumenes = dbHelper.obtenerResumenesGuardados()
                for (r in resumenes) {
                    dbHelper.borrarResumenGuardado(r.id)
                }

                               val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                prefs.edit().putInt("pasos_$hoy", 0).apply()
                dbHelper.guardarOActualizarDia(hoy, 0, 0.0, 0.0, 0L)
                PasosWidgetProvider.actualizarTodos(requireContext())

                if (StepForegroundService.isRunning) {
                    requireContext().stopService(Intent(requireContext(), StepForegroundService::class.java))
                    val intent = Intent(requireContext(), StepForegroundService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        requireContext().startForegroundService(intent)
                    } else {
                        requireContext().startService(intent)
                    }
                }

                Toast.makeText(requireContext(), "Pasos de hoy y resúmenes reiniciados", Toast.LENGTH_SHORT).show()
                actualizarUI(0, 0.0)
                cargarResumenesGuardados()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
