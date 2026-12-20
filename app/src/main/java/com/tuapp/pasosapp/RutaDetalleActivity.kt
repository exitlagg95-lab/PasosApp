package com.tuapp.pasosapp

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileWriter

class RutaDetalleActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private var rutaId: Long = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ruta_detalle)
        title = "Detalle de ruta"

        dbHelper = DBHelper(this)
        rutaId = intent.getLongExtra("ruta_id", -1)
        if (rutaId == -1L) { finish(); return }

        cargarDatos()

        findViewById<Button>(R.id.btnFavorita).setOnClickListener { toggleFavorita() }
        findViewById<Button>(R.id.btnVerMapa).setOnClickListener {
            val intent = Intent(this, MapaRutaActivity::class.java)
            intent.putExtra("ruta_id", rutaId)
            startActivity(intent)
        }
        findViewById<Button>(R.id.btnCompartirRuta).setOnClickListener { compartirResumen() }
        findViewById<Button>(R.id.btnBorrarRuta).setOnClickListener { confirmarBorrar() }
    }

    private fun cargarDatos() {
        val ruta = dbHelper.obtenerRutaPorId(rutaId) ?: return
        val puntos = dbHelper.obtenerPuntosRuta(rutaId)

        findViewById<TextView>(R.id.tvNombreRuta).text = ruta.nombre
                val distanciaSuficiente = ruta.distanciaKm >= 0.05
        val textoRitmo = if (distanciaSuficiente) {
            " · ritmo %.1f min/km".format((ruta.duracionSeg / 60.0) / ruta.distanciaKm)
        } else ""

        findViewById<TextView>(R.id.tvInfoRuta).text =
            "${ruta.fecha} · ${ruta.horaInicio} a ${ruta.horaFin}\n" +
            "%.2f km · %d min".format(ruta.distanciaKm, ruta.duracionSeg / 60) + textoRitmo

        findViewById<RouteDrawView>(R.id.routeDraw).setPuntos(puntos.map { it.first to it.second })

        actualizarBotonFavorita(ruta.favorita)
    }

    private fun actualizarBotonFavorita(favorita: Boolean) {
        findViewById<Button>(R.id.btnFavorita).text = if (favorita) "★ Quitar de favoritas" else "☆ Marcar como favorita"
    }

    private fun toggleFavorita() {
        val ruta = dbHelper.obtenerRutaPorId(rutaId) ?: return
        val nuevaFavorita = !ruta.favorita
        dbHelper.marcarFavorita(rutaId, nuevaFavorita)
        actualizarBotonFavorita(nuevaFavorita)
        Toast.makeText(this, if (nuevaFavorita) "Agregada a favoritas" else "Quitada de favoritas", Toast.LENGTH_SHORT).show()
    }

    private fun compartirResumen() {
        try {
            val ruta = dbHelper.obtenerRutaPorId(rutaId) ?: return
                        val distanciaSuficiente = ruta.distanciaKm >= 0.05
            val ritmo = if (distanciaSuficiente) (ruta.duracionSeg / 60.0) / ruta.distanciaKm else 0.0

            val lineaRitmo = if (distanciaSuficiente) "\n🏃 Ritmo promedio: %.1f min/km".format(ritmo) else ""

            val texto = """
                🗺️ Ruta: ${ruta.nombre}
                📅 Fecha: ${ruta.fecha}
                🕐 Horario: ${ruta.horaInicio} a ${ruta.horaFin}
                📏 Distancia: %.2f km
                ⏱️ Duración: %d min
            """.trimIndent().format(ruta.distanciaKm, ruta.duracionSeg / 60) + lineaRitmo

            val archivo = File(cacheDir, "resumen_ruta.txt")
            val writer = FileWriter(archivo)
            writer.write(texto)
            writer.flush()
            writer.close()

            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", archivo)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, texto)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Compartir resumen de ruta"))
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo compartir: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmarBorrar() {
        AlertDialog.Builder(this)
            .setTitle("Borrar ruta")
            .setMessage("¿Seguro que querés borrar esta ruta? No se puede deshacer.")
            .setPositiveButton("Borrar") { _, _ ->
                dbHelper.borrarRuta(rutaId)
                Toast.makeText(this, "Ruta borrada", Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
