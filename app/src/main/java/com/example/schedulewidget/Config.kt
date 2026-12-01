package com.example.schedulewidget

import android.content.Context
import android.graphics.Color
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId

data class Entry(val name: String, val start: LocalTime?, val end: LocalTime?)
data class Theme(val name: String, val c1: String, val c2: String, val tx: String, val ac: String)

data class Config(
    val days: List<String>,
    val bells: String,
    val tz: String,
    val c1: String,
    val c2: String,
    val tx: String,
    val ac: String,
    val font: Int,
    val notif: Boolean
) {
    fun zone(): ZoneId = try {
        if (tz.isBlank()) ZoneId.systemDefault() else ZoneId.of(tz.trim())
    } catch (e: Exception) {
        ZoneId.systemDefault()
    }

    fun bellTimes(): List<Pair<LocalTime, LocalTime>> = bells.lines().mapNotNull { parseRange(it) }

    fun entries(d: DayOfWeek): List<Entry> {
        val line = days.getOrNull(d.value - 1) ?: return emptyList()
        return line.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }.map { tok ->
            val m = TAIL.find(tok)
            if (m != null) {
                val r = parseRange(m.value)
                Entry(tok.substring(0, m.range.first).trim(), r?.first, r?.second)
            } else {
                Entry(tok, null, null)
            }
        }
    }

    companion object {
        private val RANGE = Regex("(\\d{1,2})[:.](\\d{2})\\s*[-–—]\\s*(\\d{1,2})[:.](\\d{2})")
        private val TAIL = Regex("(\\d{1,2})[:.](\\d{2})\\s*[-–—]\\s*(\\d{1,2})[:.](\\d{2})\\s*$")

        val THEMES = listOf(
            Theme("Синяя", "#2A5BA8", "#0A1A38", "#FFFFFF", "#8FB8FF"),
            Theme("Бордо", "#7A2535", "#2A0A12", "#FFFFFF", "#F0A5B0"),
            Theme("Лес", "#3E5A47", "#121F18", "#F2F5EC", "#A9C9A0"),
            Theme("Пыльная роза", "#B07C86", "#4A3038", "#FFF6F2", "#F3D3D6"),
            Theme("Графит", "#3A3D45", "#0E0F13", "#F2F2F2", "#9AA3B5"),
            Theme("Фиолет", "#5B3A9E", "#1A0F36", "#FFFFFF", "#C2A8FF"),
            Theme("Кремовая", "#EADFCB", "#C9B48F", "#2B2118", "#7A5A2E")
        )

        val FONT_NAMES = listOf("Обычный", "Жирный", "Тонкий", "Узкий", "С засечками", "Моно", "Рукописный", "Скруглённый")

        private val DEFAULT_DAYS = listOf(
            "РОВ 08:30-09:00, Английский яз., Информатика, Русский язык, Физкультура, История, Обществознание",
            "Алгебра, ОБЗР, Литература, Биология, История, Обществознание, Физкультура",
            "Проект, Русский язык, Алгебра, Физкультура, Английский яз., Э. математика, Физика",
            "Вероятность, Химия, История, Обществознание, География, Литература, Литература",
            "Геометрия, Геометрия, Английский яз., Э. русский яз., Физика, История, Обществознание",
            "",
            ""
        )
        private const val DEFAULT_BELLS =
            "08:20-09:00\n09:10-09:50\n10:10-10:50\n11:10-11:50\n12:10-12:50\n13:00-13:40\n13:50-14:30\n14:40-15:20"

        fun defaults(): Config {
            val t = THEMES[0]
            return Config(DEFAULT_DAYS, DEFAULT_BELLS, "", t.c1, t.c2, t.tx, t.ac, 0, true)
        }

        fun parseRange(s: String): Pair<LocalTime, LocalTime>? {
            val m = RANGE.find(s) ?: return null
            return try {
                val g = m.groupValues
                Pair(LocalTime.of(g[1].toInt(), g[2].toInt()), LocalTime.of(g[3].toInt(), g[4].toInt()))
            } catch (e: Exception) {
                null
            }
        }

        fun color(s: String, def: Int): Int = try {
            val t = s.trim()
            Color.parseColor(if (t.startsWith("#")) t else "#$t")
        } catch (e: Exception) {
            def
        }

        fun load(ctx: Context): Config {
            val p = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
            val d = defaults()
            return Config(
                List(7) { p.getString("d$it", d.days[it]) ?: d.days[it] },
                p.getString("bells", d.bells) ?: d.bells,
                p.getString("tz", d.tz) ?: d.tz,
                p.getString("c1", d.c1) ?: d.c1,
                p.getString("c2", d.c2) ?: d.c2,
                p.getString("tx", d.tx) ?: d.tx,
                p.getString("ac", d.ac) ?: d.ac,
                p.getInt("font", 0),
                p.getBoolean("notif", true)
            )
        }

        fun save(ctx: Context, c: Config) {
            val e = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE).edit()
            c.days.forEachIndexed { i, s -> e.putString("d$i", s) }
            e.putString("bells", c.bells)
            e.putString("tz", c.tz)
            e.putString("c1", c.c1)
            e.putString("c2", c.c2)
            e.putString("tx", c.tx)
            e.putString("ac", c.ac)
            e.putInt("font", c.font)
            e.putBoolean("notif", c.notif)
            e.apply()
        }
    }
}
