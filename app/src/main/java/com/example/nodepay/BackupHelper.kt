package com.example.nodepay

import org.json.JSONArray
import org.json.JSONObject

object BackupHelper {

    fun exportJson(prefs: PrefsHelper): String {
        val root = JSONObject()
        root.put("app", "NodePay")
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val foldersArr = JSONArray()
        for (f in prefs.getFolders()) {
            foldersArr.put(f)
        }
        root.put("folders", foldersArr)

        val serversArr = JSONArray()
        for (s in prefs.getServers()) {
            serversArr.put(s.toJson())
        }
        root.put("servers", serversArr)

        return root.toString(2)
    }

    fun importJson(prefs: PrefsHelper, rawJson: String): Pair<Boolean, String> {
        return try {
            val root = JSONObject(rawJson)
            var addedFolders = 0
            val foldersArr = root.optJSONArray("folders")
            if (foldersArr != null) {
                for (i in 0 until foldersArr.length()) {
                    val name = foldersArr.optString(i).trim()
                    if (name.isNotEmpty() && prefs.addFolder(name)) {
                        addedFolders++
                    }
                }
            }

            val existingIds = prefs.getServers().map { it.id }.toMutableSet()
            var addedServers = 0
            var updatedServers = 0

            val serversArr = root.optJSONArray("servers") ?: JSONArray()
            for (i in 0 until serversArr.length()) {
                val item = ServerItem.fromJson(serversArr.getJSONObject(i))
                if (item.folder.isNotEmpty()) {
                    prefs.addFolder(item.folder)
                }
                if (item.id in existingIds) {
                    prefs.updateServer(item)
                    updatedServers++
                } else {
                    prefs.addServer(item)
                    existingIds.add(item.id)
                    addedServers++
                }
            }
            true to "Импорт готов: +$addedServers серв., обновлено $updatedServers, папок +$addedFolders"
        } catch (_: Exception) {
            false to "Не удалось прочитать JSON-файл"
        }
    }
}