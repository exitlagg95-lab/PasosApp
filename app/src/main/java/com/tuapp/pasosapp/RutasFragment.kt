package com.tuapp.pasosapp

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment

class RutasFragment : Fragment(), Refrescable {

    private lateinit var dbHelper: DBHelper
    private lateinit var contenedorLista: LinearLayout

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_rutas, container, false)
        dbHelper = DBHelper(requireContext())
        contenedorLista = view.findViewById(R.id.contenedorRutas)

        view.findViewById<Button>(R.id.btnNuevaRuta).setOnClickListener {
            startActivity(Intent(requireContext(), RegistroRutaActivity::class.java))
        }

        view.findViewById<Button>(R.id.btnBorrarRutas).setOnClickListener { confirmarBorrarRutas() }

        return view
    }

    override fun onResume() {
        super.onResume()
        cargarRutas()
    }

    private fun cargarRutas() {
        contenedorLista.removeAllViews()
        val rutas = dbHelper.obtenerRutas()

        if (rutas.isEmpty()) {
            val tv = TextView(requireContext())
            tv.text = "Todavía no guardaste ninguna ruta."
            tv.textSize = 14f
            tv.setPadding(0, 24, 0, 0)
            contenedorLista.addView(tv)
            return
        }

        for (ruta in rutas) {
            val item = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_ruta, contenedorLista, false)

            item.findViewById<TextView>(R.id.tvNombreItem).text =
                (if (ruta.favorita) "★ " else "") + ruta.nombre
            item.findViewById<TextView>(R.id.tvInfoItem).text =
                "${ruta.fecha} · %.2f km · %d min".format(ruta.distanciaKm, ruta.duracionSeg / 60)

            item.setOnClickListener {
                val intent = Intent(requireContext(), RutaDetalleActivity::class.java)
                intent.putExtra("ruta_id", ruta.id)
                startActivity(intent)
            }
            contenedorLista.addView(item)
        }
    }
    override fun refrescar() {
        cargarRutas()
    }
    private fun confirmarBorrarRutas() {
        AlertDialog.Builder(requireContext())
            .setTitle("Borrar todas las rutas")
            .setMessage("Esto borra TODAS las rutas GPS guardadas, incluidas las favoritas. No afecta tus pasos ni estadísticas. ¿Confirmás?")
            .setPositiveButton("Borrar") { _, _ ->
                dbHelper.borrarTodasLasRutas()
                Toast.makeText(requireContext(), "Rutas borradas", Toast.LENGTH_SHORT).show()
                cargarRutas()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
