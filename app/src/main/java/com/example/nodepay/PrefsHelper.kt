package com.example.nodepay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// работа с локальным хранилищем (юзеры, папки, серверы, курсы)
class PrefsHelper(context: Context) {

    private val prefs = context.getSharedPreferences("nodepay_prefs", Context.MODE_PRIVATE)

    fun registerUser(name: String, email: String, password: String, secret: String): Boolean {
        val users = getUsersArray()
        for (i in 0 until users.length()) {
            val u = users.getJSONObject(i)
            if (u.getString("email").equals(email, ignoreCase = true)) {
                return false
            }
        }

        val newUser = JSONObject()
        newUser.put("name", name)
        newUser.put("email", email)
        newUser.put("password", password)
        newUser.put("secret", secret)

        users.put(newUser)
        prefs.edit().putString("users_list", users.toString()).apply()
        return true
    }

    fun loginUser(email: String, password: String): String? {
        val users = getUsersArray()
        for (i in 0 until users.length()) {
            val u = users.getJSONObject(i)
            val savedEmail = u.getString("email")
            val savedPass = u.getString("password")
            if (savedEmail.equals(email, ignoreCase = true) && savedPass == password) {
                return u.getString("name")
            }
        }
        return null
    }

    fun resetPassword(email: String, secret: String, newPassword: String): Boolean {
        val users = getUsersArray()
        for (i in 0 until users.length()) {
            val u = users.getJSONObject(i)
            if (u.getString("email").equals(email, ignoreCase = true) &&
                u.getString("secret").equals(secret, ignoreCase = true)
            ) {
                u.put("password", newPassword)
                prefs.edit().putString("users_list", users.toString()).apply()
                return true
            }
        }
        return false
    }

    fun saveSession(email: String, name: String, remember: Boolean) {
        val editor = prefs.edit()
        editor.putString("current_email", email)
        editor.putString("current_name", name)
        editor.putBoolean("remember_me", remember)
        editor.apply()
    }

    fun isRemembered(): Boolean {
        return prefs.getBoolean("remember_me", false)
    }

    fun isLoggedIn(): Boolean {
        return getCurrentUserEmail().isNotEmpty()
    }

    fun getCurrentUserName(): String {
        return prefs.getString("current_name", "Пользователь") ?: "Пользователь"
    }

    fun getCurrentUserEmail(): String {
        return prefs.getString("current_email", "") ?: ""
    }

    fun logout() {
        val editor = prefs.edit()
        editor.putBoolean("remember_me", false)
        editor.remove("current_email")
        editor.remove("current_name")
        editor.apply()
    }

    fun getFolders(): List<String> {
        val key = "folders_" + getCurrentUserEmail()
        val saved = prefs.getString(key, null)

        // если зашли первый раз ставим базовые папки
        if (saved == null) {
            val defaults = ArrayList<String>()
            defaults.add("HipHosting")
            defaults.add("AdminVPS")
            defaults.add("Aeza")
            prefs.edit().putString(key, JSONArray(defaults).toString()).apply()
            return defaults
        }

        val result = ArrayList<String>()
        try {
            val arr = JSONArray(saved)
            for (i in 0 until arr.length()) {
                result.add(arr.getString(i))
            }
        } catch (_: Exception) {
            // если json повредился, вернем базовые папки
        }
        if (result.isEmpty()) {
            result.add("HipHosting")
        }
        return result
    }

    fun addFolder(folderName: String): Boolean {
        val name = folderName.trim()
        if (name.isEmpty() || name.equals("Все серверы", ignoreCase = true)) {
            return false
        }

        val list = getFolders().toMutableList()
        for (f in list) {
            if (f.equals(name, ignoreCase = true)) {
                return false
            }
        }

        list.add(name)
        val key = "folders_" + getCurrentUserEmail()
        prefs.edit().putString(key, JSONArray(list).toString()).apply()
        return true
    }

    fun deleteFolder(folderName: String, moveToFolder: String) {
        val list = getServers()
        for (i in 0 until list.size) {
            val s = list[i]
            if (s.folder.equals(folderName, ignoreCase = true)) {
                list[i] = ServerItem(
                    id = s.id,
                    folder = moveToFolder,
                    location = s.location,
                    ipAddress = s.ipAddress,
                    password = s.password,
                    price = s.price,
                    currency = s.currency,
                    nextPaymentDate = s.nextPaymentDate,
                    remindDaysBefore = s.remindDaysBefore
                )
            }
        }
        saveServersList(list)

        val oldFolders = getFolders()
        val newFolders = ArrayList<String>()
        for (f in oldFolders) {
            if (!f.equals(folderName, ignoreCase = true)) {
                newFolders.add(f)
            }
        }
        if (newFolders.isEmpty()) {
            newFolders.add(moveToFolder)
        }
        val key = "folders_" + getCurrentUserEmail()
        prefs.edit().putString(key, JSONArray(newFolders).toString()).apply()
    }

    fun getServers(): MutableList<ServerItem> {
        val key = "servers_" + getCurrentUserEmail()
        val saved = prefs.getString(key, "[]") ?: "[]"
        val list = ArrayList<ServerItem>()

        try {
            val arr = JSONArray(saved)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(ServerItem.fromJson(obj))
            }
        } catch (_: Exception) {
            return ArrayList()
        }

        // сортируем чтобы ближайшие по оплате были сверху
        list.sortBy { it.nextPaymentDate }
        return list
    }

    fun getServersByFolder(folder: String): List<ServerItem> {
        val all = getServers()
        if (folder == "Все серверы") {
            return all
        }

        val result = ArrayList<ServerItem>()
        for (s in all) {
            if (s.folder.equals(folder, ignoreCase = true)) {
                result.add(s)
            }
        }
        return result
    }

    fun addServer(server: ServerItem) {
        val list = getServers()
        list.add(server)
        saveServersList(list)
    }

    fun updateServer(updatedServer: ServerItem) {
        val list = getServers()
        for (i in 0 until list.size) {
            if (list[i].id == updatedServer.id) {
                list[i] = updatedServer
                saveServersList(list)
                return
            }
        }
    }

    fun deleteServer(serverId: String) {
        val oldList = getServers()
        val newList = ArrayList<ServerItem>()
        for (s in oldList) {
            if (s.id != serverId) {
                newList.add(s)
            }
        }
        saveServersList(newList)
    }

    // сохраняем последний загруженный курс валют
    fun saveRates(usd: Double, eur: Double) {
        val editor = prefs.edit()
        editor.putString("usd_rate", usd.toString())
        editor.putString("eur_rate", eur.toString())
        editor.apply()
    }

    fun getUsdRate(): Double {
        val s = prefs.getString("usd_rate", "0") ?: "0"
        return s.toDoubleOrNull() ?: 0.0
    }

    fun getEurRate(): Double {
        val s = prefs.getString("eur_rate", "0") ?: "0"
        return s.toDoubleOrNull() ?: 0.0
    }

    private fun saveServersList(servers: List<ServerItem>) {
        val arr = JSONArray()
        for (s in servers) {
            arr.put(s.toJson())
        }
        val key = "servers_" + getCurrentUserEmail()
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun getUsersArray(): JSONArray {
        val json = prefs.getString("users_list", "[]") ?: "[]"
        return try {
            JSONArray(json)
        } catch (_: Exception) {
            JSONArray()
        }
    }
}