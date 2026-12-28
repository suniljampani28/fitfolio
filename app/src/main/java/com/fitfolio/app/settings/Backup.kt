package com.fitfolio.app.settings

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned, validated backup of Fitfolio's SharedPreferences data.
 *
 * The import is fully parsed and validated before any preference file is changed. Preference files
 * are committed synchronously; if a commit fails, the previous snapshots are restored. Android
 * cannot provide a single cross-file transaction for SharedPreferences, so callers should still
 * keep a backup before restoring.
 */
object Backup {
    private val files = listOf("gym", "bca", "settings", "profile")
    private const val APP_ID = "fitfolio"
    private const val CURRENT_VERSION = 2
    private const val MAX_BACKUP_BYTES = 25 * 1024 * 1024

    fun export(context: Context, uri: Uri) {
        val root = JSONObject()
            .put("app", APP_ID)
            .put("version", CURRENT_VERSION)

        for (name in files) {
            val values = JSONObject()
            for ((key, value) in context.getSharedPreferences(name, Context.MODE_PRIVATE).all) {
                require(key.isNotBlank()) { "Invalid empty preference key in $name" }
                values.put(key, encode(value ?: throw IllegalArgumentException("Null preference value at $name.$key")))
            }
            root.put(name, values)
        }

        val bytes = root.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BACKUP_BYTES) { "Backup is too large to export" }
        context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
            stream.write(bytes)
            stream.flush()
        } ?: error("Could not write backup file")

        // Re-open the destination and validate the bytes that were actually persisted.
        val savedBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_BACKUP_BYTES) { "Saved backup is too large" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("Could not verify the saved backup")
        val saved = try {
            JSONObject(savedBytes.toString(Charsets.UTF_8))
        } catch (e: Exception) {
            throw IllegalStateException("Backup was written but could not be verified", e)
        }
        check(saved.optString("app") == APP_ID && saved.optInt("version", -1) == CURRENT_VERSION) {
            "Backup was written but its header could not be verified"
        }
        for (name in files) {
            val section = saved.optJSONObject(name)
                ?: error("Backup was written but '$name' could not be verified")
            val keys = section.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                decode(section.getJSONObject(key), CURRENT_VERSION, "$name.$key")
            }
        }
    }

    /**
     * Supports version 1 backups created by earlier Fitfolio builds and the current version 2.
     * No live preference is changed until every section and value has been validated.
     */
    fun import(context: Context, uri: Uri) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_BACKUP_BYTES) { "Backup file is too large" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("Could not read backup file")

        val root = try {
            JSONObject(bytes.toString(Charsets.UTF_8))
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup file is not valid JSON", e)
        }
        require(root.optString("app") == APP_ID) { "This is not a Fitfolio backup" }
        val version = root.optInt("version", -1)
        require(version in 1..CURRENT_VERSION) { "Unsupported Fitfolio backup version: $version" }

        val restored = LinkedHashMap<String, Map<String, Any>>()
        for (name in files) {
            val section = root.optJSONObject(name)
                ?: throw IllegalArgumentException("Backup is missing the '$name' section")
            val values = LinkedHashMap<String, Any>()
            val keys = section.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key.isNotBlank()) { "Backup contains an empty preference key" }
                val entry = section.optJSONObject(key)
                    ?: throw IllegalArgumentException("Invalid value for '$name.$key'")
                values[key] = decode(entry, version, "$name.$key")
            }
            restored[name] = values
        }

        val snapshots: Map<String, Map<String, Any>> = files.associateWith { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all.mapNotNull { (key, value) ->
                value?.let { key to if (it is Set<*>) it.toSet() else it }
            }.toMap()
        }

        try {
            for (name in files) {
                val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
                restored.getValue(name).forEach { (key, value) -> put(editor, key, value) }
                check(editor.commit()) { "Could not restore '$name' preferences" }
            }
        } catch (failure: Exception) {
            // Best-effort rollback so a failed restore does not leave a partially imported profile.
            for (name in files) {
                val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
                snapshots.getValue(name).forEach { (key, value) -> put(editor, key, value) }
                editor.commit()
            }
            throw IllegalStateException("Restore failed; previous data was restored where possible", failure)
        }
    }

    private fun encode(value: Any?): JSONObject = when (value) {
        is String -> JSONObject().put("t", "s").put("v", value)
        is Boolean -> JSONObject().put("t", "b").put("v", value)
        is Int -> JSONObject().put("t", "i").put("v", value)
        is Long -> JSONObject().put("t", "l").put("v", value)
        is Float -> {
            require(value.isFinite()) { "Cannot back up a non-finite number" }
            JSONObject().put("t", "f").put("v", value.toDouble())
        }
        is Set<*> -> {
            require(value.all { it is String }) { "Only string preference sets are supported" }
            val array = JSONArray()
            value.filterIsInstance<String>().sorted().forEach { array.put(it) }
            JSONObject().put("t", "ss").put("v", array)
        }
        else -> throw IllegalArgumentException("Unsupported preference value type: ${value?.javaClass?.name}")
    }

    private fun decode(entry: JSONObject, version: Int, path: String): Any {
        val type = entry.optString("t")
        val value = entry.opt("v")
        return try {
            when (type) {
                "s" -> value as? String ?: error("expected text")
                "b" -> value as? Boolean ?: error("expected boolean")
                "i" -> (value as? Number)?.let { number ->
                    val parsed = number.toLong()
                    require(number.toDouble() == parsed.toDouble() && parsed >= Int.MIN_VALUE.toLong() && parsed <= Int.MAX_VALUE.toLong()) { "expected integer" }
                    parsed.toInt()
                } ?: error("expected integer")
                "f" -> {
                    val number = (value as? Number)?.toFloat() ?: error("expected decimal")
                    require(number.isFinite()) { "non-finite decimal" }
                    number
                }
                "l" -> {
                    require(version >= 2) { "long values require backup version 2" }
                    (value as? Number)?.let { number ->
                        val parsed = number.toLong()
                        require(number.toDouble() == parsed.toDouble()) { "expected long" }
                        parsed
                    } ?: error("expected long")
                }
                "ss" -> {
                    require(version >= 2) { "string sets require backup version 2" }
                    val array = value as? JSONArray ?: error("expected string array")
                    buildSet {
                        for (index in 0 until array.length()) add(array.getString(index))
                    }
                }
                else -> error("unknown value type '$type'")
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid backup value at '$path': ${e.message}", e)
        }
    }

    private fun put(editor: android.content.SharedPreferences.Editor, key: String, value: Any) {
        when (value) {
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toMutableSet())
            else -> error("Unsupported preference value type")
        }
    }
}