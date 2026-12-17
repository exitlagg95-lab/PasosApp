package com.tuapp.pasosapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment

class ActividadFragment : Fragment() {

    private lateinit var tvEstado: TextView
    private lateinit var tvCronometro: TextView
    private lateinit var tvVelocidadRitmo: TextView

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
        tvEstado = view.findViewById(R.id.tvEstadoCaminata)
        tvCronometro = view.findViewById(R.id.tvCronometro)
        tvVelocidadRitmo = view.findViewById(R.id.tvVelocidadRitmo)
        return view
    }

    override fun onResume() {
        super.onResume()
        requireContext().registerReceiver(receiver, IntentFilter(StepForegroundService.ACTION_UPDATE))
    }

    override fun onPause() {
        super.onPause()
        requireContext().unregisterReceiver(receiver)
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
}
