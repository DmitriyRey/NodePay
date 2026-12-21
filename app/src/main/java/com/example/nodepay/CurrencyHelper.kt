package com.example.nodepay

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

// пара курсов валют в рублях
data class CurrencyRates(
    val usd: Double,
    val eur: Double
)

// загрузка курса валют ЦБ РФ
object CurrencyHelper {

    fun loadRates(): CurrencyRates? {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://www.cbr-xml-daily.ru/daily_json.js")
            conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000

            if (conn.responseCode != 200) {
                return null
            }

            val reader = BufferedReader(InputStreamReader(conn.inputStream))
            val sb = StringBuilder()
            var line = reader.readLine()
            while (line != null) {
                sb.append(line)
                line = reader.readLine()
            }
            reader.close()

            val json = JSONObject(sb.toString())
            val valute = json.getJSONObject("Valute")
            val usdObj = valute.getJSONObject("USD")
            val eurObj = valute.getJSONObject("EUR")

            val usd = usdObj.getDouble("Value") / usdObj.optInt("Nominal", 1)
            val eur = eurObj.getDouble("Value") / eurObj.optInt("Nominal", 1)

            return CurrencyRates(usd, eur)
        } catch (e: Exception) {
            return null
        } finally {
            conn?.disconnect()
        }
    }
}