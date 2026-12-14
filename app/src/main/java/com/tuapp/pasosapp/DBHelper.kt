package com.tuapp.pasosapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(context: Context) : SQLiteOpenHelper(context, "pasos.db", null, 1) {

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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS historial")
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

    fun obtenerTotalMes(mesAno: String): Triple<Int, Double, Double> {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT SUM(pasos), SUM(distancia_km), SUM(calorias) FROM historial WHERE fecha LIKE ?",
            arrayOf("$mesAno%")
        )
        var pasos = 0
        var dist = 0.0
        var cal = 0.0
        if (cursor.moveToFirst()) {
            pasos = cursor.getInt(0)
            dist = cursor.getDouble(1)
            cal = cursor.getDouble(2)
        }
        cursor.close()
        return Triple(pasos, dist, cal)
    }
}
