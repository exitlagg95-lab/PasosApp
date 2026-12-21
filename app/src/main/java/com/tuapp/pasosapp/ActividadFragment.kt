package com.tuapp.pasosapp

import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActividadFragment : Fragment(), Refrescable {

    private lateinit var dbHelper: DBHelper
    private lateinit var tvEstado: TextView
    private lateinit var tvCronometro: TextView
    private lateinit var tvVelocidadRitmo: TextView
    private lateinit var tvResumenHoy: TextView
    private lateinit var contenedorCaminatas: LinearLayout

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            actualizarEstado(
                intent.getBooleanExtra("estaCaminando", false),
                intent.getLongExtra("duracionCaminataSeg", 0L),
                intent.getDoubleExtra("velocidadKmh", 0.0),
                intent.getDoubleExtra("ritmoMinPorKm", 0.0)
            )
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_actividad, container, false)
        dbHelper = DBHelper(requireContext())
        tvEstado = view.findViewById(R.id.tvEstadoCaminata)
        tvCronometro = view.findViewById(R.id.tvCronometro)
        tvVelocidadRitmo = view.findViewById(R.id.tvVelocidadRitmo)
        tvResumenHoy = view.findViewById(R.id.tvResumenHoy)
        contenedorCaminatas = view.findViewById(R.id.contenedorCaminatas)

        view.findViewById<Button>(R.id.btnBorrarActividad).setOnClickListener {
            confirmarBorrarActividad()
        }

        return view
    }

    override fun onResume() {
        super.onResume()
        requireContext().registerReceiver(receiver, IntentFilter(StepForegroundService.ACTION_UPDATE))
        cargarCaminatasDeHoy()
    }

    override fun onPause() {
        super.onPause()
        requireContext().unregisterReceiver(receiver)
    }
    
    override fun refrescar() {
        cargarCaminatasDeHoy()
    }

    private fun actualizarEstado(estaCaminando: Boolean, duracionSeg: Long, velKmh: Double, ritmoMinKm: Double) {
        if (estaCaminando) {
            tvEstado.text = "🚶 Caminando"
            tvCronometro.text = "Tiempo: %02d:%02d".format(duracionSeg / 60, duracionSeg % 60)
            tvVelocidadRitmo.text = if (velKmh > 0)
                "Velocidad: %.1f km/h · Ritmo: %.1f min/km".format(velKmh, ritmoMinKm)
            else "Velocidad: calculando..."
        } else {
            tvEstado.text = "⏸ Detenido"
            tvCronometro.text = ""
            tvVelocidadRitmo.text = ""
        }
    }

    private fun cargarCaminatasDeHoy() {
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val caminatas = dbHelper.obtenerCaminatasDeHoy(hoy)

        contenedorCaminatas.removeAllViews()

        if (caminatas.isEmpty()) {
            tvResumenHoy.text = "Todavía no se registraron caminatas hoy."
            return
        }

        val totalPasos = caminatas.sumOf { it.pasos }
        val totalMinutos = caminatas.sumOf { it.duracionSeg } / 60
        tvResumenHoy.text = "${caminatas.size} caminata(s) hoy · $totalPasos pasos · $totalMinutos min caminando"

        for (c in caminatas) {
            val item = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_ruta, contenedorCaminatas, false)

            item.findViewById<TextView>(R.id.tvNombreItem).text = "${c.horaInicio} a ${c.horaFin}"
            item.findViewById<TextView>(R.id.tvInfoItem).text =
                "${c.pasos} pasos · %.2f km · %.1f km/h promedio".format(c.distanciaKm, c.velocidadPromKmh)

            contenedorCaminatas.addView(item)
        }
    }

    private fun confirmarBorrarActividad() {
        AlertDialog.Builder(requireContext())
            .setTitle("Borrar caminatas")
            .setMessage("Esto borra el registro de caminatas detectadas automáticamente (no afecta tus pasos totales del día ni las estadísticas). ¿Confirmás?")
            .setPositiveButton("Borrar") { _, _ ->
                dbHelper.borrarSoloCaminatas()
                Toast.makeText(requireContext(), "Caminatas borradas", Toast.LENGTH_SHORT).show()
                cargarCaminatasDeHoy()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
