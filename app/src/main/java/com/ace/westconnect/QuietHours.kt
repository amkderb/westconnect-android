package com.ace.westconnect

import android.content.Context
import java.util.Calendar

object QuietHours {
    private const val PREFS = "westconnect_prefs"
    private const val KEY_ENABLED = "quiet_enabled"
    private const val KEY_FROM = "quiet_from"
    private const val KEY_TO = "quiet_to"

    fun isEnabled(ctx: Context): Boolean {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)
        } catch (e: Exception) {
            false
        }
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, on).apply()
        } catch (e: Exception) {
        }
    }

    fun fromHour(ctx: Context): Int {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_FROM, 22).coerceIn(0, 23)
        } catch (e: Exception) {
            22
        }
    }

    fun toHour(ctx: Context): Int {
        return try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_TO, 6).coerceIn(0, 23)
        } catch (e: Exception) {
            6
        }
    }

    fun setFromHour(ctx: Context, h: Int) {
        try {
            val v = ((h % 24) + 24) % 24
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_FROM, v).apply()
        } catch (e: Exception) {
        }
    }

    fun setToHour(ctx: Context, h: Int) {
        try {
            val v = ((h % 24) + 24) % 24
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_TO, v).apply()
        } catch (e: Exception) {
        }
    }

    // True when silent hours are on and the current hour is inside them.
    fun isQuietNow(ctx: Context): Boolean {
        if (!isEnabled(ctx)) return false
        val from = fromHour(ctx)
        val to = toHour(ctx)
        if (from == to) return false
        val h = try {
            Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        } catch (e: Exception) {
            return false
        }
        return if (from < to) h in from until to else (h >= from || h < to)
    }
}
