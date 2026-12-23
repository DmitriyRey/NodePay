package com.example.nodepay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// хранение пользователей, папок, серверов и курсов в SharedPreferences
class PrefsHelper(context: Context) {

    private val prefs = context.getSharedPreferences("nodepay_prefs", Context.MODE_PRIVATE)

    fun registerUser(name: String, email: String, password: String, secret: String): Boolean {
        val users = getUsers()
        for (i in 0 until users.length()) {
            if (users.getJSONObject(i).getString("email").equals(email, true)) return false
        }
        val user = JSONObject().apply {
            put("name", name)
            put("email", email)
            put("password", password)
            put("secret", secret)
        }
        users.put(user)
        prefs.edit().putString("users_list", users.toString()).apply()
        return true
    }

    fun loginUser(email: String, password: String): String? {
        val users = getUsers()
        for (i in 0 until users.length()) {
            val u = users.getJSONObject(i)
            if (u.getString("email").equals(email, true) && u.getString("password") == password) {
                return u.getString("name")
            }
        }
        return null
    }

    fun resetPassword(email: String, secret: String, newPassword: String): Boolean {
        val users = getUsers()
        for (i in 0 until users.length()) {
            val u = users.getJSONObject(i)
            if (u.getString("email").equals(email, true) && u.getString("secret").equals(secret, true)) {
                u.put("password", newPassword)
                prefs.edit().putString("users_list", users.toString()).apply()
                return true
            }
        }
        return false
    }

    fun saveSession(email: String, name: String, remember: Boolean) {
        prefs.edit()
            .putString("current_email", email)
            .putString("current_name", name)
            .putBoolean("remember_me", remember)
            .apply()
    }

    fun isRemembered(): Boolean = prefs.getBoolean("remember_me", false)
    fun isLoggedIn(): Boolean = getCurrentUserEmail().isNotEmpty()
    fun getCurrentUserName(): String = prefs.getString("current_name", "Пользователь") ?: "Пользователь"
    fun getCurrentUserEmail(): String = prefs.getString("current_email", "") ?: ""

    fun logout() {
        prefs.edit()
            .putBoolean("remember_me", false)
            .remove("current_email")
            .remove("current_name")
            .apply()
    }

    // ключ из ссылки с сайта (если пользователь ещё не вошёл)
    fun savePendingKey(key: String) {
        prefs.edit().putString("pending_license_key", key.trim()).apply()
    }

    fun takePendingKey(): String {
        val key = prefs.getString("pending_license_key", "") ?: ""
        if (key.isNotEmpty()) prefs.edit().remove("pending_license_key").apply()
        return key
    }

    fun getFolders(): List<String> {
        val key = "folders_" + getCurrentUserEmail()
        val saved = prefs.getString(key, null)
        if (saved == null) {
            val defaults = listOf("HipHosting", "AdminVPS", "Aeza")
            prefs.edit().putString(key, JSONArray(defaults).toString()).apply()
            return defaults
        }
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(saved)
            for (i in 0 until arr.length()) list.add(arr.getString(i))
        } catch (_: Exception) {
        }
        return list.ifEmpty { listOf("HipHosting") }
    }

    fun addFolder(folderName: String): Boolean {
        val name = folderName.trim()
        if (name.isEmpty() || name.equals("Все серверы", true)) return false
        val list = getFolders().toMutableList()
        if (list.any { it.equals(name, true) }) return false
        list.add(name)
        prefs.edit().putString("folders_" + getCurrentUserEmail(), JSONArray(list).toString()).apply()
        return true
    }

    fun deleteFolder(folderName: String, moveToFolder: String) {
        val updatedServers = getServers().map { s ->
            if (s.folder.equals(folderName, true)) s.copy(folder = moveToFolder) else s
        }
        saveServers(updatedServers)

        val newFolders = getFolders().filter { !it.equals(folderName, true) }.ifEmpty { listOf(moveToFolder) }
        prefs.edit().putString("folders_" + getCurrentUserEmail(), JSONArray(newFolders).toString()).apply()
    }

    fun getServers(): MutableList<ServerItem> {
        val saved = prefs.getString("servers_" + getCurrentUserEmail(), "[]") ?: "[]"
        val list = mutableListOf<ServerItem>()
        try {
            val arr = JSONArray(saved)
            for (i in 0 until arr.length()) list.add(ServerItem.fromJson(arr.getJSONObject(i)))
        } catch (_: Exception) {
            return mutableListOf()
        }
        list.sortBy { it.nextPaymentDate }
        return list
    }

    fun getServersByFolder(folder: String): List<ServerItem> {
        val all = getServers()
        if (folder == "Все серверы") return all
        return all.filter { it.folder.equals(folder, true) }
    }

    fun addServer(server: ServerItem) {
        val list = getServers()
        list.add(server)
        saveServers(list)
    }

    fun updateServer(server: ServerItem) {
        val list = getServers()
        val idx = list.indexOfFirst { it.id == server.id }
        if (idx >= 0) {
            list[idx] = server
            saveServers(list)
        }
    }

    fun deleteServer(serverId: String) {
        val list = getServers().filter { it.id != serverId }
        saveServers(list)
    }

    fun saveRates(usd: Double, eur: Double) {
        prefs.edit().putString("usd_rate", usd.toString()).putString("eur_rate", eur.toString()).apply()
    }

    fun getUsdRate(): Double = (prefs.getString("usd_rate", "0") ?: "0").toDoubleOrNull() ?: 0.0
    fun getEurRate(): Double = (prefs.getString("eur_rate", "0") ?: "0").toDoubleOrNull() ?: 0.0

    private fun saveServers(list: List<ServerItem>) {
        val arr = JSONArray()
        for (s in list) arr.put(s.toJson())
        prefs.edit().putString("servers_" + getCurrentUserEmail(), arr.toString()).apply()
    }

    private fun getUsers(): JSONArray {
        return try {
            JSONArray(prefs.getString("users_list", "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
    }
}