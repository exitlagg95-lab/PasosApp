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

class DBHelper(context: Context) : SQLiteOpenHelper(context, "pasos.db", null, 2) {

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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS historial")
        db.execSQL("DROP TABLE IF EXISTS caminatas")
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
}
