package com.example.schedulewidget

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class Lesson(val name: String, val start: ZonedDateTime, val end: ZonedDateTime)

object Schedule {
    // Часовой пояс телефона. Для фиксированного: ZoneId.of("Europe/Moscow")
    val zone: ZoneId get() = ZoneId.systemDefault()

    // Звонки 2026-2027 (уроки 1-8)
    private val bells = listOf(
        "08:20" to "09:00", "09:10" to "09:50", "10:10" to "10:50", "11:10" to "11:50",
        "12:10" to "12:50", "13:00" to "13:40", "13:50" to "14:30", "14:40" to "15:20"
    )

    // Гуманитарное направление, 10 класс
    private val week: Map<DayOfWeek, List<String>> = mapOf(
        DayOfWeek.MONDAY to listOf("РОВ", "Английский яз.", "Информатика", "Русский язык", "Физкультура", "История", "Обществознание"),
        DayOfWeek.TUESDAY to listOf("Алгебра", "ОБЗР", "Литература", "Биология", "История", "Обществознание", "Физкультура"),
        DayOfWeek.WEDNESDAY to listOf("Проект", "Русский язык", "Алгебра", "Физкультура", "Английский яз.", "Э. математика", "Физика"),
        DayOfWeek.THURSDAY to listOf("Вероятность", "Химия", "История", "Обществознание", "География", "Литература", "Литература"),
        DayOfWeek.FRIDAY to listOf("Геометрия", "Геометрия", "Английский яз.", "Э. русский яз.", "Физика", "История", "Обществознание")
    )

    /** Текущий/следующий урок и дальше, на 8 дней вперёд. */
    fun upcoming(now: ZonedDateTime, limit: Int): List<Lesson> {
        val out = mutableListOf<Lesson>()
        for (d in 0L..8L) {
            val date = now.toLocalDate().plusDays(d)
            val names = week[date.dayOfWeek] ?: continue
            names.forEachIndexed { i, name ->
                var s = bells[i].first
                var e = bells[i].second
                // В понедельник 1-й урок — «Разговоры о важном» 8:30-9:00 (после линейки)
                if (date.dayOfWeek == DayOfWeek.MONDAY && i == 0) { s = "08:30"; e = "09:00" }
                val start = date.atTime(LocalTime.parse(s)).atZone(zone)
                val end = date.atTime(LocalTime.parse(e)).atZone(zone)
                if (end.isAfter(now)) out.add(Lesson(name, start, end))
            }
            if (out.size >= limit) break
        }
        return out.take(limit)
    }
}
