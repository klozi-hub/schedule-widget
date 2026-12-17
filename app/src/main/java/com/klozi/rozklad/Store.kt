package com.klozi.rozklad

import android.content.Context

object Store {
    private fun p(ctx: Context) = ctx.getSharedPreferences("rozklad", Context.MODE_PRIVATE)

    fun loadSchedule(ctx: Context): ScheduleData {
        val s = p(ctx).getString("schedule", null)
        return (if (s != null) ScheduleData.fromJson(s) else null) ?: ScheduleData.default()
    }

    fun saveSchedule(ctx: Context, sd: ScheduleData) {
        p(ctx).edit().putString("schedule", sd.toJson()).apply()
    }

    /** id == null: загальна тема; інакше тема конкретного віджета (або загальна, якщо своєї немає). */
    fun loadTheme(ctx: Context, id: Int?): WidgetTheme {
        if (id != null) {
            val own = p(ctx).getString("theme_$id", null)
            val t = if (own != null) WidgetTheme.fromJson(own) else null
            if (t != null) return t
        }
        val g = p(ctx).getString("theme_global", null)
        return (if (g != null) WidgetTheme.fromJson(g) else null) ?: WidgetTheme()
    }

    fun hasOverride(ctx: Context, id: Int): Boolean = p(ctx).contains("theme_$id")

    fun saveTheme(ctx: Context, id: Int?, t: WidgetTheme) {
        val key = if (id == null) "theme_global" else "theme_$id"
        p(ctx).edit().putString(key, t.toJson()).apply()
    }

    fun removeTheme(ctx: Context, id: Int) {
        p(ctx).edit().remove("theme_$id").apply()
    }
}
