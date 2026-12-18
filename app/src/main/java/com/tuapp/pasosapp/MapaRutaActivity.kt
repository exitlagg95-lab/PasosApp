package com.tuapp.pasosapp

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity

class MapaRutaActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mapa_ruta)
        title = "Mapa con calles"

        dbHelper = DBHelper(this)
        val rutaId = intent.getLongExtra("ruta_id", -1)
        val webView = findViewById<WebView>(R.id.webViewMapa)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true

        if (rutaId == -1L) {
            webView.loadData("<html><body>Ruta no encontrada</body></html>", "text/html", "UTF-8")
            return
        }

        val puntos = dbHelper.obtenerPuntosRuta(rutaId)
        if (puntos.size < 2) {
            webView.loadData("<html><body>No hay suficientes puntos para mostrar el mapa</body></html>", "text/html", "UTF-8")
            return
        }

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
}
