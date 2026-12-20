package com.example.nodepay

import org.json.JSONObject

// данные одного сервера
data class ServerItem(
    val id: String,
    val folder: String,
    val location: String,
    val ipAddress: String,
    val password: String = "",
    val price: Double,
    val currency: String,
    val nextPaymentDate: Long,
    val remindDaysBefore: Int = 3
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
        fun fromJson(json: JSONObject): ServerItem {
            return ServerItem(
                id = json.getString("id"),
                folder = json.getString("folder"),
                location = json.getString("location"),
                ipAddress = json.getString("ipAddress"),
                password = json.optString("password", ""),
                price = json.getDouble("price"),
                currency = json.getString("currency"),
                nextPaymentDate = json.getLong("nextPaymentDate"),
                remindDaysBefore = json.optInt("remindDaysBefore", 3)
            )
        }
    }
}