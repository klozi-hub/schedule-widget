package com.klozi.rozklad

import org.json.JSONArray
import org.json.JSONObject

enum class WidgetKind { LARGE, SMALL, STRIP }

enum class Style { GLOSS, DARK }

data class Bell(val start: Int, val end: Int)

/** days: індекс 0..6 = Нд, Пн, Вт, Ср, Чт, Пт, Сб (як Calendar.DAY_OF_WEEK - 1) */
data class ScheduleData(val bells: List<Bell>, val days: List<List<String>>) {

    fun toJson(): String {
        val o = JSONObject()
        val b = JSONArray()
        for (x in bells) {
            val a = JSONArray()
            a.put(x.start)
            a.put(x.end)
            b.put(a)
        }
        val d = JSONArray()
        for (day in days) {
            val a = JSONArray()
            for (n in day) a.put(n)
            d.put(a)
        }
        o.put("bells", b)
        o.put("days", d)
        return o.toString()
    }

    companion object {
        fun fromJson(s: String): ScheduleData? {
            return try {
                val o = JSONObject(s)
                val b = o.getJSONArray("bells")
                val d = o.getJSONArray("days")
                val bells = (0 until b.length()).map {
                    val a = b.getJSONArray(it)
                    Bell(a.getInt(0), a.getInt(1))
                }
                val days = (0 until 7).map { i ->
                    if (i < d.length()) {
                        val a = d.getJSONArray(i)
                        (0 until a.length()).map { a.getString(it) }
                    } else emptyList()
                }
                ScheduleData(bells, days)
            } catch (e: Exception) {
                null
            }
        }

        fun defaultBells(): List<Bell> = listOf(
            Bell(8 * 60 + 30, 9 * 60 + 15),
            Bell(9 * 60 + 25, 10 * 60 + 10),
            Bell(10 * 60 + 20, 11 * 60 + 5),
            Bell(11 * 60 + 25, 12 * 60 + 10),
            Bell(12 * 60 + 30, 13 * 60 + 15),
            Bell(13 * 60 + 25, 14 * 60 + 10),
            Bell(14 * 60 + 20, 15 * 60 + 5),
            Bell(15 * 60 + 15, 16 * 60)
        )

        /** Приклад: розклад 7-Б. Людина може все змінити або очистити. */
        fun default(): ScheduleData = ScheduleData(
            defaultBells(),
            listOf(
                emptyList(),
                listOf("Іноземна мова", "Біологія", "Алгебра", "Фізика", "Всесвітня історія", "Українська література", "Музичне мистецтво"),
                listOf("Геометрія", "Географія", "Хімія", "Фізична культура", "Українська мова", "Біологія / Зарубіжна літ.", "Здоров'я, безпека та добробут"),
                listOf("Технології", "Іноземна мова", "Алгебра", "Інформатика", "Фізика", "Образотворче мистецтво", "Фізична культура"),
                listOf("Історія України", "Іноземна мова", "Хімія", "Біологія", "Українська мова", "Зарубіжна література", "Виховна година"),
                listOf("Іноземна мова", "Геометрія", "Українська література", "Українська мова", "Географія", "Історія / Громадянська освіта", "Фізична культура"),
                emptyList()
            )
        )

        fun empty(): ScheduleData = ScheduleData(defaultBells(), List(7) { emptyList() })
    }
}

fun ScheduleData.setLesson(day: Int, i: Int, name: String): ScheduleData =
    copy(days = days.mapIndexed { d, l ->
        if (d == day && i in l.indices) l.toMutableList().also { it[i] = name } else l
    })

fun ScheduleData.addLesson(day: Int): ScheduleData =
    copy(days = days.mapIndexed { d, l -> if (d == day) l + "" else l })

fun ScheduleData.removeLesson(day: Int, i: Int): ScheduleData =
    copy(days = days.mapIndexed { d, l ->
        if (d == day && i in l.indices) l.toMutableList().also { it.removeAt(i) } else l
    })

fun ScheduleData.setBell(i: Int, b: Bell): ScheduleData =
    copy(bells = bells.toMutableList().also { if (i in it.indices) it[i] = b })

fun ScheduleData.addBell(): ScheduleData {
    val last = bells.lastOrNull()
    val start = if (last != null) minOf(last.end + 10, 22 * 60) else 8 * 60 + 30
    val end = minOf(start + 45, 23 * 60 + 59)
    return copy(bells = bells + Bell(start, end))
}

fun ScheduleData.removeBell(i: Int): ScheduleData =
    copy(bells = bells.toMutableList().also { if (i in it.indices) it.removeAt(i) })

data class WidgetTheme(
    val style: Style = Style.GLOSS,
    val accent: Int = 0xFFE01818.toInt(),
    val newYear: Boolean = true,
    val countdown: Boolean = true
) {
    fun toJson(): String {
        val o = JSONObject()
        o.put("style", style.name)
        o.put("accent", accent)
        o.put("newYear", newYear)
        o.put("countdown", countdown)
        return o.toString()
    }

    companion object {
        fun fromJson(s: String): WidgetTheme? {
            return try {
                val o = JSONObject(s)
                WidgetTheme(
                    Style.valueOf(o.getString("style")),
                    o.getInt("accent"),
                    o.getBoolean("newYear"),
                    o.getBoolean("countdown")
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}

data class Preset(val name: String, val theme: WidgetTheme)

val PRESETS = listOf(
    Preset("Новорічна червона", WidgetTheme(Style.GLOSS, 0xFFE01818.toInt(), true, true)),
    Preset("Новорічна темна", WidgetTheme(Style.DARK, 0xFFFF2B2B.toInt(), true, true)),
    Preset("Синя зима", WidgetTheme(Style.GLOSS, 0xFF2467E8.toInt(), true, true)),
    Preset("Зелена ялинка", WidgetTheme(Style.GLOSS, 0xFF1FA84F.toInt(), true, true)),
    Preset("Рожева", WidgetTheme(Style.GLOSS, 0xFFEF5DA8.toInt(), true, true)),
    Preset("Золото", WidgetTheme(Style.GLOSS, 0xFFF2A900.toInt(), true, true)),
    Preset("Темний фіолет", WidgetTheme(Style.DARK, 0xFF8A3FFC.toInt(), false, true)),
    Preset("Мінімал сірий", WidgetTheme(Style.GLOSS, 0xFF4A4A4A.toInt(), false, false))
)

val SWATCHES = listOf(
    0xFFE01818, 0xFFEF5DA8, 0xFFF57C00, 0xFFF2A900, 0xFF1FA84F,
    0xFF0FA3A3, 0xFF2467E8, 0xFF8A3FFC, 0xFF4A4A4A
).map { it.toInt() }
