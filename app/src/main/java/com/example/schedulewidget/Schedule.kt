package com.example.schedulewidget

import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

data class Lesson(val name: String, val start: ZonedDateTime, val end: ZonedDateTime)

data class Snap(
    val label: String,
    val title: String,
    val big: String,
    val sub: String,
    val items: List<Pair<String, String>>,
    val notifTitle: String,
    val notifText: String,
    val notifBig: String,
    val countTo: Long,
    val boundary: Long,
    val activeNow: Boolean,
    val empty: Boolean = false
)

object Schedule {
    private val DAYS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    private val FMT = DateTimeFormatter.ofPattern("H:mm")

    fun lessons(cfg: Config, from: ZonedDateTime, daysAhead: Int): List<Lesson> {
        val bells = cfg.bellTimes()
        val out = mutableListOf<Lesson>()
        for (d in 0L..daysAhead.toLong()) {
            val date = from.toLocalDate().plusDays(d)
            cfg.entries(date.dayOfWeek).forEachIndexed { i, e ->
                if (e.name == "-" || e.name == "—" || e.name.isBlank()) return@forEachIndexed
                val s = e.start ?: bells.getOrNull(i)?.first
                val en = e.end ?: bells.getOrNull(i)?.second
                if (s == null || en == null) return@forEachIndexed
                out.add(Lesson(e.name, date.atTime(s).atZone(from.zone), date.atTime(en).atZone(from.zone)))
            }
        }
        return out
    }

    private fun fmtMin(m: Long): String =
        if (m < 60) "$m мин" else if (m % 60 == 0L) "${m / 60} ч" else "${m / 60} ч ${m % 60} мин"

    private fun item(l: Lesson, today: LocalDate): Pair<String, String> {
        val pre = if (l.start.toLocalDate() == today) "" else DAYS[l.start.dayOfWeek.value - 1] + " "
        return Pair(l.name, pre + l.start.format(FMT))
    }

    fun snapshot(cfg: Config, now: ZonedDateTime): Snap {
        val all = lessons(cfg, now, 8)
        val up = all.filter { it.end.isAfter(now) }
        val first = up.firstOrNull() ?: return Snap(
            label = "УРОКОВ НЕТ", title = "—", big = "", sub = "", items = emptyList(),
            notifTitle = "", notifText = "", notifBig = "", countTo = 0L, boundary = 0L,
            activeNow = false, empty = true
        )
        val today = now.toLocalDate()
        val prev = all.lastOrNull { !it.end.isAfter(now) && it.end.toLocalDate() == today }
        fun mins(to: ZonedDateTime): Long =
            ceil(ChronoUnit.SECONDS.between(now, to) / 60.0).toLong().coerceAtLeast(1L)

        val rest = up.drop(1)
        val range = first.start.format(FMT) + " – " + first.end.format(FMT)
        val startMs = first.start.toInstant().toEpochMilli()
        val endMs = first.end.toInstant().toEpochMilli()
        fun nextText(list: List<Lesson>): String =
            if (list.isEmpty()) "" else "Дальше: " + list.take(2).joinToString(", ") { it.name + " " + it.start.format(FMT) }

        if (!first.start.isAfter(now)) {
            val t = "Закончится в " + first.end.format(FMT)
            return Snap(
                label = "СЕЙЧАС УРОК", title = first.name, big = range,
                sub = "закончится в ${first.end.format(FMT)} · ещё ${fmtMin(mins(first.end))}",
                items = rest.take(3).map { item(it, today) },
                notifTitle = "Сейчас: " + first.name, notifText = t,
                notifBig = (t + " (" + range + ")\n" + nextText(rest)).trim(),
                countTo = endMs, boundary = endMs, activeNow = true
            )
        }

        if (prev != null && first.start.toLocalDate() == today) {
            val gap = ChronoUnit.MINUTES.between(prev.end, first.start)
            val window = gap > 30
            val m = mins(first.start)
            val t = "Урок через ${fmtMin(m)}: ${first.name} в ${first.start.format(FMT)}"
            return Snap(
                label = if (window) "СЕЙЧАС ОКНО" else "СЕЙЧАС ПЕРЕМЕНА",
                title = if (window) "Окно" else "Перемена",
                big = "урок через ${fmtMin(m)}",
                sub = first.name + " · " + first.start.format(FMT),
                items = up.take(3).map { item(it, today) },
                notifTitle = if (window) "Сейчас: окно" else "Сейчас: перемена", notifText = t,
                notifBig = (t + "\n" + nextText(rest)).trim(),
                countTo = startMs, boundary = startMs, activeNow = true
            )
        }

        val dd = ChronoUnit.DAYS.between(today, first.start.toLocalDate())
        val dayText = when (dd) {
            0L -> "Сегодня"
            1L -> "Завтра"
            else -> DAYS[first.start.dayOfWeek.value - 1]
        }
        val m = mins(first.start)
        val soon = dd == 0L && m <= 90
        val t = "$dayText, $range"
        return Snap(
            label = "СЛЕДУЮЩИЙ УРОК", title = first.name, big = range,
            sub = if (soon) "$dayText · через ${fmtMin(m)}" else dayText,
            items = rest.take(3).map { item(it, today) },
            notifTitle = "Следующий урок: " + first.name, notifText = t,
            notifBig = (t + "\n" + nextText(rest)).trim(),
            countTo = if (soon) startMs else 0L,
            boundary = if (soon) startMs else startMs - 90L * 60_000L,
            activeNow = soon
        )
    }
}
