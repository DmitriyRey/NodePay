package com.example.nodepay

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

data class ServerItem(
    val id: String,
    val folder: String,
    val location: String,
    val ipAddress: String,
    val password: String,
    val price: Double,
    val currency: String,
    val nextPaymentDate: Long,
    val remindDaysBefore: Int
) {
    fun toJson(): JSONObject {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("folder", folder)
        obj.put("location", location)
        obj.put("ipAddress", ipAddress)
        obj.put("password", password)
        obj.put("price", price)
        obj.put("currency", currency)
        obj.put("nextPaymentDate", nextPaymentDate)
        obj.put("remindDaysBefore", remindDaysBefore)
        return obj
    }

    companion object {
        fun fromJson(obj: JSONObject): ServerItem {
            val dateLong = parseDate(obj.opt("nextPaymentDate"))
            return ServerItem(
                id = obj.optString("id", System.currentTimeMillis().toString()),
                folder = obj.optString("folder", "HipHosting"),
                location = obj.optString("location", ""),
                ipAddress = obj.optString("ipAddress", ""),
                password = obj.optString("password", ""),
                price = obj.optDouble("price", 0.0),
                currency = obj.optString("currency", "RUB").uppercase(Locale.getDefault()),
                nextPaymentDate = dateLong,
                remindDaysBefore = obj.optInt("remindDaysBefore", 5)
            )
        }

        private fun parseDate(raw: Any?): Long {
            if (raw is Number) return raw.toLong()
            if (raw is String) {
                raw.toLongOrNull()?.let { return it }
                for (pattern in listOf("yyyy-MM-dd", "dd.MM.yyyy")) {
                    try {
                        val sdf = SimpleDateFormat(pattern, Locale.getDefault())
                        sdf.parse(raw)?.time?.let { return it }
                    } catch (_: Exception) {
                    }
                }
            }
            return System.currentTimeMillis()
        }
    }
}