package com.fitfolio.app.settings

import android.content.Context

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var remindersEnabled: Boolean
        get() = prefs.getBoolean("reminders", false)
        set(v) = prefs.edit().putBoolean("reminders", v).apply()

    var reminderHour: Int
        get() = prefs.getInt("hour", 18)
        set(v) = prefs.edit().putInt("hour", v).apply()

    var reminderMinute: Int
        get() = prefs.getInt("minute", 0)
        set(v) = prefs.edit().putInt("minute", v).apply()
}
