package com.example.schedulewidget

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import java.time.ZonedDateTime
import kotlin.math.min

object Updater {
    const val ACTION_TICK = "com.example.schedulewidget.TICK"
    private const val CHANNEL = "lesson"

    private fun tickIntent(ctx: Context, code: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, ScheduleWidget::class.java).setAction(ACTION_TICK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun openIntent(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun updateAll(ctx: Context) {
        val cfg = Config.load(ctx)
        val now = ZonedDateTime.now(cfg.zone())
        val snap = Schedule.snapshot(cfg, now)
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, ScheduleWidget::class.java))
        val am = ctx.getSystemService(AlarmManager::class.java)

        updateNotification(ctx, cfg, snap)
        if (ids.isEmpty() && !cfg.notif) {
            am.cancel(tickIntent(ctx, 1))
            am.cancel(tickIntent(ctx, 2))
            return
        }
        updateWidgets(ctx, mgr, ids, cfg, snap)
        scheduleNext(ctx, am, now, snap)
    }

    private fun updateWidgets(ctx: Context, mgr: AppWidgetManager, ids: IntArray, cfg: Config, snap: Snap) {
        val dens = ctx.resources.displayMetrics.density
        for (id in ids) {
            val o = mgr.getAppWidgetOptions(id)
            var w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
            var h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
            if (w < 80f) w = 300f
            if (h < 60f) h = 130f
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            rv.setImageViewBitmap(R.id.img, Renderer.render(cfg, snap, w, h, dens))
            rv.setOnClickPendingIntent(R.id.img, openIntent(ctx))
            mgr.updateAppWidget(id, rv)
        }
    }

    private fun updateNotification(ctx: Context, cfg: Config, snap: Snap) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!cfg.notif || snap.empty) {
            nm.cancel(1)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val ch = NotificationChannel(CHANNEL, "Текущий урок", NotificationManager.IMPORTANCE_LOW)
        ch.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        ch.setShowBadge(false)
        nm.createNotificationChannel(ch)

        val b = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(snap.notifTitle)
            .setContentText(snap.notifText)
            .setStyle(Notification.BigTextStyle().bigText(snap.notifBig))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(openIntent(ctx))
        if (snap.countTo > 0L) {
            b.setWhen(snap.countTo).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        } else {
            b.setShowWhen(false)
        }
        nm.notify(1, b.build())
    }

    private fun scheduleNext(ctx: Context, am: AlarmManager, now: ZonedDateTime, snap: Snap) {
        val nowMs = now.toInstant().toEpochMilli()
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli() + 1000L
        var b = if (snap.boundary > 0L) snap.boundary + 1000L else Long.MAX_VALUE
        b = min(b, midnight)
        if (b <= nowMs) b = nowMs + 60_000L
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, b, tickIntent(ctx, 1))
        if (snap.activeNow) {
            val nextMin = (nowMs / 60_000L + 1L) * 60_000L + 500L
            am.setAndAllowWhileIdle(AlarmManager.RTC, min(nextMin, b), tickIntent(ctx, 2))
        } else {
            am.cancel(tickIntent(ctx, 2))
        }
    }
}
