package com.example.schedulewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED -> refresh(context)
        }
    }

    companion object {
        const val ACTION_TICK = "com.example.schedulewidget.TICK"
        private val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        private val fmt = DateTimeFormatter.ofPattern("H:mm")

        private fun dayText(start: ZonedDateTime, now: ZonedDateTime): String =
            when (ChronoUnit.DAYS.between(now.toLocalDate(), start.toLocalDate())) {
                0L -> "Сегодня"
                1L -> "Завтра"
                else -> days[start.dayOfWeek.value - 1]
            }

        fun refresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java))
            if (ids.isEmpty()) return

            val now = ZonedDateTime.now(Schedule.zone)
            val list = Schedule.upcoming(now, 4)
            val rv = RemoteViews(context.packageName, R.layout.widget)

            val first = list.firstOrNull()
            if (first == null) {
                rv.setTextViewText(R.id.label, "УРОКОВ НЕТ")
                rv.setTextViewText(R.id.name, "—")
                rv.setTextViewText(R.id.time, "")
                rv.setTextViewText(R.id.day, "")
            } else {
                val started = !first.start.isAfter(now)
                rv.setTextViewText(R.id.label, if (started) "СЕЙЧАС ИДЁТ" else "СЛЕДУЮЩИЙ УРОК")
                rv.setTextViewText(R.id.name, first.name)
                rv.setTextViewText(R.id.time, first.start.format(fmt) + " – " + first.end.format(fmt))
                rv.setTextViewText(R.id.day, if (started) "" else dayText(first.start, now))
            }

            rv.setTextViewText(R.id.nextlabel, "ДАЛЬШЕ")
            val nameIds = intArrayOf(R.id.n1, R.id.n2, R.id.n3)
            val timeIds = intArrayOf(R.id.t1, R.id.t2, R.id.t3)
            for (i in 0..2) {
                val l = list.getOrNull(i + 1)
                if (l == null) {
                    rv.setTextViewText(nameIds[i], "")
                    rv.setTextViewText(timeIds[i], "")
                } else {
                    val isToday = l.start.toLocalDate() == now.toLocalDate()
                    val prefix = if (isToday) "" else days[l.start.dayOfWeek.value - 1] + " "
                    rv.setTextViewText(nameIds[i], l.name)
                    rv.setTextViewText(timeIds[i], prefix + l.start.format(fmt))
                }
            }
            mgr.updateAppWidget(ids, rv)

            // Будим виджет в момент начала/конца урока
            if (first != null) {
                val started = !first.start.isAfter(now)
                val at = (if (started) first.end else first.start).toInstant().toEpochMilli() + 1000
                val pi = PendingIntent.getBroadcast(
                    context, 0,
                    Intent(context, ScheduleWidget::class.java).setAction(ACTION_TICK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                am.setAndAllowWhileIdle(AlarmManager.RTC, at, pi)
            }
        }
    }
}
