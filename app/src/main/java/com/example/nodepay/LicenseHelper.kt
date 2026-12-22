package com.example.nodepay

import android.content.Context
import java.util.Locale

class LicenseHelper(context: Context) {

    private val prefs = context.getSharedPreferences("nodepay_license", Context.MODE_PRIVATE)

    companion object {
        const val FREE_SERVER_LIMIT = 3
        private const val TYPE_FREE = "FREE"
        private const val TYPE_PRO = "PRO"
        private const val KEY_LICENSE_TYPE = "license_type"
        private const val KEY_ACTIVATED_CODE = "activated_code"

        // 50 уникальных ключей активации Pro
        val PRO_KEYS: Set<String> = setOf(
            "NP-PRO-1024", "NP-PRO-2048", "NP-PRO-3157", "NP-PRO-4289", "NP-PRO-5391",
            "NP-PRO-6412", "NP-PRO-7523", "NP-PRO-8634", "NP-PRO-9745", "NP-PRO-1856",
            "NP-PRO-2134", "NP-PRO-2267", "NP-PRO-2389", "NP-PRO-2451", "NP-PRO-2593",
            "NP-PRO-2615", "NP-PRO-2748", "NP-PRO-2832", "NP-PRO-2937", "NP-PRO-3046",
            "NP-PRO-3284", "NP-PRO-3395", "NP-PRO-3472", "NP-PRO-3580", "NP-PRO-3619",
            "NP-PRO-3741", "NP-PRO-3842", "NP-PRO-3965", "NP-PRO-4028", "NP-PRO-4173",
            "NP-PRO-4369", "NP-PRO-4482", "NP-PRO-4597", "NP-PRO-4716", "NP-PRO-4853",
            "NP-PRO-4923", "NP-PRO-5184", "NP-PRO-5476", "NP-PRO-5746", "NP-PRO-5921",
            "NP-PRO-6295", "NP-PRO-6839", "NP-PRO-7308", "NP-PRO-7941", "NP-PRO-8124",
            "NP-PRO-8451", "NP-PRO-8973", "NP-PRO-9163", "NP-PRO-9358", "NP-PRO-9814"
        )
    }

    fun isPro(): Boolean {
        return prefs.getString(KEY_LICENSE_TYPE, TYPE_FREE) != TYPE_FREE
    }

    fun canAddServer(currentServerCount: Int): Boolean {
        return isPro() || currentServerCount < FREE_SERVER_LIMIT
    }

    fun getActiveKey(): String {
        return prefs.getString(KEY_ACTIVATED_CODE, "") ?: ""
    }

    fun activate(rawKey: String): Boolean {
        val normalized = rawKey.trim().uppercase(Locale.US)
        if (normalized !in PRO_KEYS) return false
        prefs.edit()
            .putString(KEY_LICENSE_TYPE, TYPE_PRO)
            .putString(KEY_ACTIVATED_CODE, normalized)
            .apply()
        return true
    }

    fun deactivate() {
        prefs.edit()
            .remove(KEY_LICENSE_TYPE)
            .remove(KEY_ACTIVATED_CODE)
            .apply()
    }
}