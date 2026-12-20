package com.tuapp.pasosapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class ResumenDia(
    val fecha: String,
    val pasos: Int,
    val distanciaKm: Double,
    val calorias: Double,
    val tiempoSeg: Long
)

data class RutaResumen(
    val id: Long,
    val nombre: String,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val distanciaKm: Double,
    val duracionSeg: Long,
    val favorita: Boolean
)

data class ResumenGuardado(
    val id: Long,
    val nombre: String,
    val fecha: String,
    val hora: String,
    val pasos: Int,
    val distanciaKm: Double,
    val calorias: Double
)

class DBHelper(context: Context) : SQLiteOpenHelper(context, "pasos.db", null, 4) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE historial (
                fecha TEXT PRIMARY KEY,
                pasos INTEGER DEFAULT 0,
                distancia_km REAL DEFAULT 0,
                calorias REAL DEFAULT 0,
                tiempo_activo_seg INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE caminatas (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                fecha TEXT,
                hora_inicio TEXT,
                hora_fin TEXT,
                pasos INTEGER DEFAULT 0,
                distancia_km REAL DEFAULT 0,
                duracion_seg INTEGER DEFAULT 0,
                velocidad_prom_kmh REAL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE rutas (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nombre TEXT,
                fecha TEXT,
                hora_inicio TEXT,
                hora_fin TEXT,
                distancia_km REAL DEFAULT 0,
                duracion_seg INTEGER DEFAULT 0,
                favorita INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE puntos_ruta (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                ruta_id INTEGER,
                lat REAL,
                lon REAL,
                timestamp INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE resumenes_guardados (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nombre TEXT,
                fecha TEXT,
                hora TEXT,
                pasos INTEGER DEFAULT 0,
                distancia_km REAL DEFAULT 0,
                calorias REAL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS historial")
        db.execSQL("DROP TABLE IF EXISTS caminatas")
        db.execSQL("DROP TABLE IF EXISTS rutas")
        db.execSQL("DROP TABLE IF EXISTS puntos_ruta")
        db.execSQL("DROP TABLE IF EXISTS resumenes_guardados")
        onCreate(db)
    }

    fun guardarOActualizarDia(fecha: String, pasos: Int, distKm: Double, calorias: Double, tiempoSeg: Long) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("fecha", fecha)
            put("pasos", pasos)
            put("distancia_km", distKm)
            put("calorias", calorias)
            put("tiempo_activo_seg", tiempoSeg)
        }
        db.insertWithOnConflict("historial", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun registrarCaminata(
        fecha: String, horaInicio: String, horaFin: String,
        pasos: Int, distKm: Double, duracionSeg: Long, velPromKmh: Double
    ) {
        if (pasos < 5) return
        val db = writableDatabase
        val values = ContentValues().apply {
            put("fecha", fecha)
            put("hora_inicio", horaInicio)
            put("hora_fin", horaFin)
            put("pasos", pasos)
            put("distancia_km", distKm)
            put("duracion_seg", duracionSeg)
            put("velocidad_prom_kmh", velPromKmh)
        }
        db.insert("caminatas", null, values)
    }

    fun obtenerDia(fecha: String): ResumenDia? {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT fecha, pasos, distancia_km, calorias, tiempo_activo_seg FROM historial WHERE fecha = ?",
            arrayOf(fecha)
        )
        var resultado: ResumenDia? = null
        if (cursor.moveToFirst()) {
            resultado = ResumenDia(
                cursor.getString(0), cursor.getInt(1),
                cursor.getDouble(2), cursor.getDouble(3), cursor.getLong(4)
            )
        }
        cursor.close()
        return resultado
    }

    fun obtenerResumenRango(fechaInicio: String, fechaFin: String): ResumenDia {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT SUM(pasos), SUM(distancia_km), SUM(calorias), SUM(tiempo_activo_seg) " +
                "FROM historial WHERE fecha BETWEEN ? AND ?",
            arrayOf(fechaInicio, fechaFin)
        )
        var pasos = 0; var dist = 0.0; var cal = 0.0; var tiempo = 0L
        if (cursor.moveToFirst() && cursor.getString(0) != null) {
            pasos = cursor.getInt(0)
            dist = cursor.getDouble(1)
            cal = cursor.getDouble(2)
            tiempo = cursor.getLong(3)
        }
        cursor.close()
        return ResumenDia("$fechaInicio a $fechaFin", pasos, dist, cal, tiempo)
    }

    fun obtenerResumenMes(mesAno: String): ResumenDia {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT SUM(pasos), SUM(distancia_km), SUM(calorias), SUM(tiempo_activo_seg) " +
                "FROM historial WHERE fecha LIKE ?",
            arrayOf("$mesAno%")
        )
        var pasos = 0; var dist = 0.0; var cal = 0.0; var tiempo = 0L
        if (cursor.moveToFirst() && cursor.getString(0) != null) {
            pasos = cursor.getInt(0)
            dist = cursor.getDouble(1)
            cal = cursor.getDouble(2)
            tiempo = cursor.getLong(3)
        }
        cursor.close()
        return ResumenDia(mesAno, pasos, dist, cal, tiempo)
    }

    fun obtenerMejorDia(): ResumenDia? {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT fecha, pasos, distancia_km, calorias, tiempo_activo_seg " +
                "FROM historial ORDER BY pasos DESC LIMIT 1",
            null
        )
        var resultado: ResumenDia? = null
        if (cursor.moveToFirst()) {
            resultado = ResumenDia(
                cursor.getString(0), cursor.getInt(1),
                cursor.getDouble(2), cursor.getDouble(3), cursor.getLong(4)
            )
        }
        cursor.close()
        return resultado
    }

    fun obtenerTotalAcumulado(): ResumenDia {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT SUM(pasos), SUM(distancia_km), SUM(calorias), SUM(tiempo_activo_seg) FROM historial",
            null
        )
        var pasos = 0; var dist = 0.0; var cal = 0.0; var tiempo = 0L
        if (cursor.moveToFirst() && cursor.getString(0) != null) {
            pasos = cursor.getInt(0)
            dist = cursor.getDouble(1)
            cal = cursor.getDouble(2)
            tiempo = cursor.getLong(3)
        }
        cursor.close()
        return ResumenDia("total", pasos, dist, cal, tiempo)
    }

    fun obtenerTodoElHistorialComoTexto(): String {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT fecha, pasos, distancia_km, calorias, tiempo_activo_seg FROM historial ORDER BY fecha",
            null
        )
        val sb = StringBuilder()
        while (cursor.moveToNext()) {
            sb.append("${cursor.getString(0)},${cursor.getInt(1)},${cursor.getDouble(2)},${cursor.getDouble(3)},${cursor.getLong(4)}\n")
        }
        cursor.close()
        return sb.toString()
    }

    fun borrarTodoElHistorial() {
        val db = writableDatabase
        db.execSQL("DELETE FROM historial")
        db.execSQL("DELETE FROM caminatas")
    }

    fun guardarRuta(
        nombre: String, fecha: String, horaInicio: String, horaFin: String,
        distanciaKm: Double, duracionSeg: Long
    ): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("nombre", nombre)
            put("fecha", fecha)
            put("hora_inicio", horaInicio)
            put("hora_fin", horaFin)
            put("distancia_km", distanciaKm)
            put("duracion_seg", duracionSeg)
            put("favorita", 0)
        }
        return db.insert("rutas", null, values)
    }

    fun guardarPuntoRuta(rutaId: Long, lat: Double, lon: Double, timestamp: Long) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("ruta_id", rutaId)
            put("lat", lat)
            put("lon", lon)
            put("timestamp", timestamp)
        }
        db.insert("puntos_ruta", null, values)
    }

    fun obtenerRutas(): List<RutaResumen> {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT id, nombre, fecha, hora_inicio, hora_fin, distancia_km, duracion_seg, favorita " +
                "FROM rutas ORDER BY id DESC",
            null
        )
        val lista = mutableListOf<RutaResumen>()
        while (cursor.moveToNext()) {
            lista.add(
                RutaResumen(
                    cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                    cursor.getString(3), cursor.getString(4), cursor.getDouble(5),
                    cursor.getLong(6), cursor.getInt(7) == 1
                )
            )
        }
        cursor.close()
        return lista
    }

    fun obtenerRutaPorId(id: Long): RutaResumen? {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT id, nombre, fecha, hora_inicio, hora_fin, distancia_km, duracion_seg, favorita " +
                "FROM rutas WHERE id = ?",
            arrayOf(id.toString())
        )
        var resultado: RutaResumen? = null
        if (cursor.moveToFirst()) {
            resultado = RutaResumen(
                cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4), cursor.getDouble(5),
                cursor.getLong(6), cursor.getInt(7) == 1
            )
        }
        cursor.close()
        return resultado
    }

    fun obtenerPuntosRuta(rutaId: Long): List<Pair<Double, Double>> {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT lat, lon FROM puntos_ruta WHERE ruta_id = ? ORDER BY timestamp ASC",
            arrayOf(rutaId.toString())
        )
        val lista = mutableListOf<Pair<Double, Double>>()
        while (cursor.moveToNext()) {
            lista.add(cursor.getDouble(0) to cursor.getDouble(1))
        }
        cursor.close()
        return lista
    }

    fun marcarFavorita(rutaId: Long, favorita: Boolean) {
        val db = writableDatabase
        val values = ContentValues().apply { put("favorita", if (favorita) 1 else 0) }
        db.update("rutas", values, "id = ?", arrayOf(rutaId.toString()))
    }

    fun borrarRuta(rutaId: Long) {
        val db = writableDatabase
        db.delete("puntos_ruta", "ruta_id = ?", arrayOf(rutaId.toString()))
        db.delete("rutas", "id = ?", arrayOf(rutaId.toString()))
    }

    fun guardarResumenManual(nombre: String, pasos: Int, distanciaKm: Double, calorias: Double): Long {
        val db = writableDatabase
        val fecha = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
        val hora = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        val values = ContentValues().apply {
            put("nombre", nombre)
            put("fecha", fecha)
            put("hora", hora)
            put("pasos", pasos)
            put("distancia_km", distanciaKm)
            put("calorias", calorias)
        }
        return db.insert("resumenes_guardados", null, values)
    }

    fun obtenerResumenesGuardados(): List<ResumenGuardado> {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT id, nombre, fecha, hora, pasos, distancia_km, calorias FROM resumenes_guardados ORDER BY id DESC",
            null
        )
        val lista = mutableListOf<ResumenGuardado>()
        while (cursor.moveToNext()) {
            lista.add(
                ResumenGuardado(
                    cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                    cursor.getInt(4), cursor.getDouble(5), cursor.getDouble(6)
                )
            )
        }
        cursor.close()
        return lista
    }

        fun borrarResumenGuardado(id: Long) {
        val db = writableDatabase
        db.delete("resumenes_guardados", "id = ?", arrayOf(id.toString()))
    }

        fun obtenerPasosPorMes(mesAno: String): Map<String, Int> {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT fecha, pasos FROM historial WHERE fecha LIKE ?",
            arrayOf("$mesAno%")
        )
        val mapa = mutableMapOf<String, Int>()
        while (cursor.moveToNext()) {
            mapa[cursor.getString(0)] = cursor.getInt(1)
        }
        cursor.close()
        return mapa
    }
         fun borrarSoloHistorialDiario() {
        val db = writableDatabase
        db.execSQL("DELETE FROM historial")
    }

    fun borrarSoloCaminatas() {
        val db = writableDatabase
        db.execSQL("DELETE FROM caminatas")
    }

    fun borrarTodasLasRutas() {
        val db = writableDatabase
        db.execSQL("DELETE FROM puntos_ruta")
        db.execSQL("DELETE FROM rutas")
    }

    fun obtenerCaminatasDeHoy(fecha: String): List<CaminataResumen> {
    fun obtenerCaminatasDeHoy(fecha: String): List<CaminataResumen> {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT hora_inicio, hora_fin, pasos, distancia_km, duracion_seg, velocidad_prom_kmh " +
                "FROM caminatas WHERE fecha = ? ORDER BY id DESC",
            arrayOf(fecha)
        )
        val lista = mutableListOf<CaminataResumen>()
        while (cursor.moveToNext()) {
            lista.add(
                CaminataResumen(
                    cursor.getString(0), cursor.getString(1), cursor.getInt(2),
                    cursor.getDouble(3), cursor.getLong(4), cursor.getDouble(5)
                )
            )
        }
        cursor.close()
        return lista
    }
}

data class CaminataResumen(
    val horaInicio: String,
    val horaFin: String,
    val pasos: Int,
    val distanciaKm: Double,
    val duracionSeg: Long,
    val velocidadPromKmh: Double
)
