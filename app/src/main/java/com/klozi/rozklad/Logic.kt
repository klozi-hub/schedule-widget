package com.klozi.rozklad

import java.util.Calendar
import kotlin.math.ceil

data class Row(val n: Int, val time: String, val name: String)

data class UiState(
    val time: String,
    val date: String,
    val badge: String,
    val subject: String,
    val range: String,
    val big: String,
    val lbl: String,
    val pct: Float,          // < 0 = без смужки
    val nextLabel: String,
    val rows: List<Row>,
    val ny: String
)

object Logic {
    val DAYS = arrayOf("Неділя", "Понеділок", "Вівторок", "Середа", "Четвер", "П'ятниця", "Субота")
    val DAYS_SHORT = arrayOf("Нд", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб")
    val MONTHS = arrayOf(
        "січня", "лютого", "березня", "квітня", "травня", "червня",
        "липня", "серпня", "вересня", "жовтня", "листопада", "грудня"
    )

    class Lesson(val n: Int, val name: String, val s: Int, val e: Int)

    fun fmt(min: Int): String = String.format("%02d:%02d", min / 60, min % 60)

    fun plural(n: Int, a: String, b: String, c: String): String {
        val m10 = n % 10
        val m100 = n % 100
        if (m10 == 1 && m100 != 11) return a
        if (m10 in 2..4 && (m100 < 10 || m100 >= 20)) return b
        return c
    }

    fun dur(minutes: Int): String {
        val min = maxOf(1, minutes)
        val h = min / 60
        val m = min % 60
        if (h == 0) return "$m хв"
        return if (m == 0) "$h год" else "$h год $m хв"
    }

    fun lessonsFor(sd: ScheduleData, dow: Int): List<Lesson> {
        val names = sd.days.getOrNull(dow) ?: return emptyList()
        var last = names.size
        while (last > 0 && names[last - 1].isBlank()) last--
        val out = ArrayList<Lesson>()
        for (i in 0 until last) {
            if (i >= sd.bells.size) break
            val nm = names[i].trim().ifEmpty { "Вікно" }
            out.add(Lesson(i + 1, nm, sd.bells[i].start, sd.bells[i].end))
        }
        return out
    }

    /** Повертає пару (день тижня, через скільки днів) або null, якщо розклад порожній. */
    fun nextSchoolDay(sd: ScheduleData, dow: Int): Pair<Int, Int>? {
        for (k in 1..7) {
            val d = (dow + k) % 7
            if (lessonsFor(sd, d).isNotEmpty()) return Pair(d, k)
        }
        return null
    }

    private fun rows(list: List<Lesson>): List<Row> = list.map { Row(it.n, fmt(it.s), it.name) }

    fun compute(sd: ScheduleData, now: Calendar): UiState {
        val dow = now.get(Calendar.DAY_OF_WEEK) - 1
        val min = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val exact = min + now.get(Calendar.SECOND) / 60f

        val time = fmt(min)
        val date = DAYS[dow] + ", " + now.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[now.get(Calendar.MONTH)]

        // до Нового року
        val target = Calendar.getInstance()
        target.timeInMillis = now.timeInMillis
        target.set(now.get(Calendar.YEAR) + 1, Calendar.JANUARY, 1, 0, 0, 0)
        target.set(Calendar.MILLISECOND, 0)
        val diff = target.timeInMillis - now.timeInMillis
        val d = (diff / 86400000L).toInt()
        val h = ((diff % 86400000L) / 3600000L).toInt()
        val ny = if (d > 0) {
            d.toString() + " " + plural(d, "день", "дні", "днів") + (if (h > 0) " $h год" else "")
        } else if (h > 0) "$h год" else "менше години"

        val lessons = lessonsFor(sd, dow)
        val cur = lessons.firstOrNull { min >= it.s && min < it.e }
        val upcoming = lessons.filter { it.s > min }

        if (cur != null) {
            val left = ceil((cur.e - exact).toDouble()).toInt()
            val pct = (exact - cur.s) / (cur.e - cur.s) * 100f
            val nextLabel = if (upcoming.isEmpty()) "ЦЕ ОСТАННІЙ УРОК 🎉" else "ДАЛІ"
            return UiState(
                time, date, "ЗАРАЗ · ${cur.n} УРОК", cur.name,
                fmt(cur.s) + " – " + fmt(cur.e), dur(left), "до кінця уроку",
                pct, nextLabel, rows(upcoming.take(2)), ny
            )
        }

        if (lessons.isNotEmpty() && upcoming.isNotEmpty()) {
            val nx = upcoming[0]
            val isBreak = nx.n > 1
            val left = ceil((nx.s - exact).toDouble()).toInt()
            var pct = -1f
            if (isBreak) {
                val prev = lessons[nx.n - 2]
                pct = (exact - prev.e) / (nx.s - prev.e) * 100f
            }
            return UiState(
                time, date,
                if (isBreak) "ПЕРЕРВА" else "УРОКИ ЩЕ НЕ ПОЧАЛИСЯ",
                if (isBreak) "Далі: " + nx.name else nx.name,
                if (isBreak) "" else "1 урок · " + fmt(nx.s) + " – " + fmt(nx.e),
                dur(left),
                if (isBreak) "до початку ${nx.n} уроку" else "до початку уроків",
                pct, "ДАЛІ", rows(upcoming.drop(1).take(2)), ny
            )
        }

        val ns = nextSchoolDay(sd, dow)
        if (ns == null) {
            return UiState(
                time, date, "РОЗКЛАД ПОРОЖНІЙ", "Додай уроки в додатку", "",
                "", "", -1f, "", emptyList(), ny
            )
        }
        val nl = lessonsFor(sd, ns.first)
        val weekend = lessons.isEmpty()
        return UiState(
            time, date,
            if (weekend) "ВИХІДНИЙ" else "УРОКИ ЗАКІНЧИЛИСЬ",
            if (weekend) "Відпочиваємо 😌" else "Гарного вечора!",
            "",
            if (ns.second == 1) "Завтра" else DAYS[ns.first],
            "почнуться уроки о " + fmt(nl[0].s),
            -1f,
            if (ns.second == 1) "ЗАВТРА" else DAYS[ns.first].uppercase(),
            rows(nl.take(2)), ny
        )
    }
}
