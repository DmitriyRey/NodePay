package com.example.nodepay

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs

object CurrencyHelper {

    fun fetchRates(onResult: (usd: Double, eur: Double, ok: Boolean) -> Unit) {
        val mainHandler = Handler(Looper.getMainLooper())
        Thread {
            var usd = 0.0
            var eur = 0.0
            var ok = false
            try {
                val url = URL("https://www.cbr-xml-daily.ru/daily_json.js")
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 7000
                conn.readTimeout = 7000
                conn.requestMethod = "GET"
                if (conn.responseCode == 200) {
                    val reader = BufferedReader(InputStreamReader(conn.inputStream))
                    val text = reader.readText()
                    reader.close()
                    val valute = JSONObject(text).getJSONObject("Valute")
                    usd = valute.getJSONObject("USD").getDouble("Value")
                    eur = valute.getJSONObject("EUR").getDouble("Value")
                    ok = usd > 0 && eur > 0
                }
                conn.disconnect()
            } catch (_: Exception) {
                ok = false
            }
            mainHandler.post { onResult(usd, eur, ok) }
        }.start()
    }

    fun symbol(currency: String): String {
        return when (currency.uppercase(Locale.getDefault())) {
            "USD" -> "$"
            "EUR" -> "€"
            else -> "₽"
        }
    }

    fun formatNumber(value: Double): String {
        val formatted = if (abs(value - value.toLong()) < 0.005) {
            String.format(Locale.US, "%.0f", value)
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
        val parts = formatted.split(".")
        val intPart = parts[0].reversed().chunked(3).joinToString(" ").reversed()
        return if (parts.size > 1) "$intPart.${parts[1]}" else intPart
    }

    fun formatPrice(price: Double, currency: String): String {
        return "${formatNumber(price)} ${symbol(currency)}"
    }

    fun toRub(price: Double, currency: String, usdRate: Double, eurRate: Double): Double {
        return when (currency.uppercase(Locale.getDefault())) {
            "USD" -> if (usdRate > 0) price * usdRate else 0.0
            "EUR" -> if (eurRate > 0) price * eurRate else 0.0
            else -> price
        }
    }

    fun formatReverseHint(price: Double, currency: String, usdRate: Double, eurRate: Double): String {
        if (price <= 0) return ""
        return when (currency.uppercase(Locale.getDefault())) {
            "RUB" -> {
                if (usdRate > 0 && eurRate > 0) {
                    "≈ ${formatNumber(price / usdRate)} $ · ${formatNumber(price / eurRate)} €"
                } else ""
            }
            "USD" -> if (usdRate > 0) "≈ ${formatNumber(price * usdRate)} ₽" else ""
            "EUR" -> if (eurRate > 0) "≈ ${formatNumber(price * eurRate)} ₽" else ""
            else -> ""
        }
    }
}