package com.tuapp.pasosapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

class RutasFragment : Fragment(), Refrescable {

    private lateinit var dbHelper: DBHelper
    private lateinit var contenedorLista: LinearLayout

    private val REQUEST_IMPORTAR_RUTA = 300

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_rutas, container, false)
        dbHelper = DBHelper(requireContext())
        contenedorLista = view.findViewById(R.id.contenedorRutas)

        view.findViewById<Button>(R.id.btnNuevaRuta).setOnClickListener {
            startActivity(Intent(requireContext(), RegistroRutaActivity::class.java))
        }

        view.findViewById<Button>(R.id.btnImportarRuta).setOnClickListener { elegirArchivoParaImportar() }

        view.findViewById<Button>(R.id.btnBorrarRutas).setOnClickListener { confirmarBorrarRutas() }

        return view
    }

    override fun onResume() {
        super.onResume()
        cargarRutas()
    }

    override fun refrescar() {
        cargarRutas()
    }

    private fun elegirArchivoParaImportar() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.type = "*/*"
        startActivityForResult(Intent.createChooser(intent, "Elegí el archivo de ruta (.json)"), REQUEST_IMPORTAR_RUTA)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMPORTAR_RUTA && resultCode == Activity.RESULT_OK) {
            val uri: Uri? = data?.data
            if (uri != null) {
                confirmarImportacion(uri)
            }
        }
    }

    private fun confirmarImportacion(uri: Uri) {
        AlertDialog.Builder(requireContext())
            .setTitle("Importar ruta")
            .setMessage("Esto agrega la ruta del archivo elegido a tu lista de rutas guardadas. ¿Confirmás?")
            .setPositiveButton("Importar") { _, _ -> importarRuta(uri) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun importarRuta(uri: Uri) {
        try {
            val inputStream = requireContext().contentResolver.openInputStream(uri)
            if (inputStream == null) {
                Toast.makeText(requireContext(), "No se pudo abrir el archivo", Toast.LENGTH_LONG).show()
                return
            }

            val texto = BufferedReader(InputStreamReader(inputStream)).readText()
            inputStream.close()

            val json = JSONObject(texto)
            val nombre = json.getString("nombre")
            val fecha = json.getString("fecha")
            val horaInicio = json.getString("horaInicio")
            val horaFin = json.getString("horaFin")
            val distanciaKm = json.getDouble("distanciaKm")
            val duracionSeg = json.getLong("duracionSeg")
            val puntosJson = json.getJSONArray("puntos")

            val rutaId = dbHelper.guardarRuta(nombre, fecha, horaInicio, horaFin, distanciaKm, duracionSeg)
            for (i in 0 until puntosJson.length()) {
                val punto = puntosJson.getJSONObject(i)
                dbHelper.guardarPuntoRuta(rutaId, punto.getDouble("lat"), punto.getDouble("lon"), System.currentTimeMillis())
            }

            Toast.makeText(requireContext(), "Ruta importada correctamente", Toast.LENGTH_SHORT).show()
            cargarRutas()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Error al importar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun cargarRutas() {
        contenedorLista.removeAllViews()
        val rutas = dbHelper.obtenerRutas()

                if (rutas.isEmpty()) {
            val tv = TextView(requireContext())
            tv.text = "Todavía no guardaste ninguna ruta."
            tv.textSize = 14f
            tv.setTextColor(android.graphics.Color.parseColor("#7FD6F2"))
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
