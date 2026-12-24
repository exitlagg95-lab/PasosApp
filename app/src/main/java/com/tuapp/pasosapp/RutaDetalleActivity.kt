package com.tuapp.pasosapp

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.webkit.WebView
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileWriter

class RutaDetalleActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private var rutaId: Long = -1

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ruta_detalle)
        title = "Detalle de ruta"

        dbHelper = DBHelper(this)
        rutaId = intent.getLongExtra("ruta_id", -1)
        if (rutaId == -1L) { finish(); return }

        cargarDatos()

        findViewById<Button>(R.id.btnFavorita).setOnClickListener { toggleFavorita() }
        findViewById<Button>(R.id.btnCompartirRuta).setOnClickListener { compartirResumen() }
        findViewById<Button>(R.id.btnExportarArchivo).setOnClickListener { exportarRutaArchivo() }
        findViewById<Button>(R.id.btnBorrarRuta).setOnClickListener { confirmarBorrar() }
    }

    private fun hayInternet(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val red = cm.activeNetwork ?: return false
        val capacidades = cm.getNetworkCapabilities(red) ?: return false
        return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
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

        actualizarBotonFavorita(ruta.favorita)
        mostrarMapaOFallback(puntos)
    }

        private fun suavizarPuntos(puntos: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
        if (puntos.size < 3) return puntos
        val resultado = mutableListOf(puntos.first())
        for (i in 1 until puntos.size) {
            val anterior = resultado.last()
            val actual = puntos[i]
            val distancia = android.location.Location("").apply {
                latitude = anterior.first; longitude = anterior.second
            }.distanceTo(android.location.Location("").apply {
                latitude = actual.first; longitude = actual.second
            })
            // Si el punto está a menos de 8 metros del anterior, lo consideramos
            // "ruido" de GPS (típico en interiores) y lo salteamos al dibujar.
            if (distancia >= 8f) {
                resultado.add(actual)
            }
        }
        // Siempre nos aseguramos de terminar en el punto final real
        if (resultado.last() != puntos.last()) {
            resultado.add(puntos.last())
        }
        return resultado
    }

    private fun mostrarMapaOFallback(puntosOriginales: List<Pair<Double, Double>>) {
        val webView = findViewById<WebView>(R.id.webViewMapaDetalle)
        val drawView = findViewById<RouteDrawView>(R.id.routeDraw)
        val aviso = findViewById<TextView>(R.id.tvAvisoSinInternet)

        if (puntosOriginales.size < 2) {
            webView.visibility = android.view.View.GONE
            drawView.visibility = android.view.View.VISIBLE
            drawView.setPuntos(puntosOriginales)
            aviso.visibility = android.view.View.GONE
            return
        }

        val puntos = suavizarPuntos(puntosOriginales)

        if (!hayInternet()) {
            webView.visibility = android.view.View.GONE
            drawView.visibility = android.view.View.VISIBLE
            drawView.setPuntos(puntos)
            aviso.visibility = android.view.View.VISIBLE
            return
        }

        webView.visibility = android.view.View.VISIBLE
        drawView.visibility = android.view.View.GONE
        aviso.visibility = android.view.View.GONE

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true

        val coordenadasJs = puntos.joinToString(",") { "[${it.first},${it.second}]" }
        val inicio = puntos.first()
        val fin = puntos.last()
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="utf-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
                <style>
                    html, body, #map { height: 100%; margin: 0; padding: 0; }
                </style>
            </head>
            <body>
                <div id="map"></div>
                <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                <script>
                    var puntos = [$coordenadasJs];
                    var map = L.map('map');
                    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                        attribution: '© OpenStreetMap contributors',
                        maxZoom: 19
                    }).addTo(map);

                    var linea = L.polyline(puntos, { color: '#4CAF50', weight: 5 }).addTo(map);
                    map.fitBounds(linea.getBounds(), { padding: [30, 30] });

                    L.marker([${inicio.first}, ${inicio.second}]).addTo(map).bindPopup('Inicio');
                    L.marker([${fin.first}, ${fin.second}]).addTo(map).bindPopup('Fin');
                </script>
            </body>
            </html>
        """.trimIndent()

        webView.loadDataWithBaseURL("https://unpkg.com/", html, "text/html", "UTF-8", null)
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

            val texto = ("""
                🗺️ Ruta: ${ruta.nombre}
                📅 Fecha: ${ruta.fecha}
                🕐 Horario: ${ruta.horaInicio} a ${ruta.horaFin}
                📏 Distancia: %.2f km
                ⏱️ Duración: %d min
            """.trimIndent().format(ruta.distanciaKm, ruta.duracionSeg / 60)) + lineaRitmo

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

    private fun exportarRutaArchivo() {
        try {
            val ruta = dbHelper.obtenerRutaPorId(rutaId) ?: return
            val puntos = dbHelper.obtenerPuntosRuta(rutaId)

            val json = JSONObject().apply {
                put("nombre", ruta.nombre)
                put("fecha", ruta.fecha)
                put("horaInicio", ruta.horaInicio)
                put("horaFin", ruta.horaFin)
                put("distanciaKm", ruta.distanciaKm)
                put("duracionSeg", ruta.duracionSeg)
                val arrayPuntos = JSONArray()
                for ((lat, lon) in puntos) {
                    val punto = JSONObject()
                    punto.put("lat", lat)
                    punto.put("lon", lon)
                    arrayPuntos.put(punto)
                }
                put("puntos", arrayPuntos)
            }

            val nombreArchivo = "ruta_${ruta.nombre.replace(" ", "_")}_${ruta.fecha}.json"
            val archivo = File(cacheDir, nombreArchivo)
            val writer = FileWriter(archivo)
            writer.write(json.toString())
            writer.flush()
            writer.close()

            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", archivo)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Exportar ruta"))
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo exportar: ${e.message}", Toast.LENGTH_LONG).show()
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
