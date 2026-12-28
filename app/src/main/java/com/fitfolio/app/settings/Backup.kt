package com.fitfolio.app.settings

import android.content.Context
import android.net.Uri
import org.json.JSONObject

/** Saves and restores all app data (not the gym photos) as one JSON file. */
object Backup {
    private val files = listOf("gym", "bca", "settings", "profile")

    fun export(context: Context, uri: Uri) {
        val root = JSONObject().put("app", "fitfolio").put("version", 1)
        for (name in files) {
            val obj = JSONObject()
            for ((k, v) in context.getSharedPreferences(name, Context.MODE_PRIVATE).all) {
                when (v) {
                    is String -> obj.put(k, JSONObject().put("t", "s").put("v", v))
                    is Boolean -> obj.put(k, JSONObject().put("t", "b").put("v", v))
                    is Int -> obj.put(k, JSONObject().put("t", "i").put("v", v))
                    is Float -> obj.put(k, JSONObject().put("t", "f").put("v", v.toDouble()))
                }
            }
            root.put(name, obj)
        }
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(root.toString().toByteArray()) }
            ?: error("Could not write file")
    }

    /** Throws if the file is not a Fitfolio backup. Existing data is replaced only after the file is checked. */
    fun import(context: Context, uri: Uri) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Could not read file")
        val root = JSONObject(text)
        require(root.optString("app") == "fitfolio") { "This is not a Fitfolio backup" }
        for (name in files) {
            val obj = root.optJSONObject(name) ?: continue
            val edit = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            for (k in obj.keys()) {
                val e = obj.getJSONObject(k)
                when (e.getString("t")) {
                    "s" -> edit.putString(k, e.getString("v"))
                    "b" -> edit.putBoolean(k, e.getBoolean("v"))
                    "i" -> edit.putInt(k, e.getInt("v"))
                    "f" -> edit.putFloat(k, e.getDouble("v").toFloat())
                }
            }
            edit.apply()
        }
    }
}
