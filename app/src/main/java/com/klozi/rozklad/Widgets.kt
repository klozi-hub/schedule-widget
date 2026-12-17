package com.klozi.rozklad

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import kotlin.math.sqrt

object Widgets {
    const val ACTION_TICK = "com.klozi.rozklad.TICK"

    private fun providers(): List<Pair<Class<*>, WidgetKind>> = listOf(
        Pair(LargeProvider::class.java, WidgetKind.LARGE),
        Pair(SmallProvider::class.java, WidgetKind.SMALL),
        Pair(StripProvider::class.java, WidgetKind.STRIP)
    )

    fun kindOf(ctx: Context, id: Int): WidgetKind {
        val info = AppWidgetManager.getInstance(ctx).getAppWidgetInfo(id)
        val cn = info?.provider?.className ?: ""
        return when {
            cn.endsWith("SmallProvider") -> WidgetKind.SMALL
            cn.endsWith("StripProvider") -> WidgetKind.STRIP
            else -> WidgetKind.LARGE
        }
    }

    fun update(ctx: Context, mgr: AppWidgetManager, id: Int, kind: WidgetKind) {
        try {
            val o = mgr.getAppWidgetOptions(id)
            val dens = ctx.resources.displayMetrics.density
            var wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            var hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            if (wDp <= 0) wDp = when (kind) { WidgetKind.LARGE -> 320; WidgetKind.SMALL -> 160; WidgetKind.STRIP -> 320 }
            if (hDp <= 0) hDp = when (kind) { WidgetKind.LARGE -> 150; WidgetKind.SMALL -> 160; WidgetKind.STRIP -> 80 }
            var w = wDp * dens
            var h = hDp * dens
            val maxPx = 1_400_000f
            if (w * h > maxPx) {
                val k = sqrt(maxPx / (w * h))
                w *= k
                h *= k
            }
            val theme = Store.loadTheme(ctx, id)
            val sd = Store.loadSchedule(ctx)
            val bmp = Renderer.render(kind, w.toInt(), h.toInt(), theme, sd)
            val rv = RemoteViews(ctx.packageName, R.layout.widget_root)
            rv.setImageViewBitmap(R.id.img, bmp)
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.root, open)
            mgr.updateAppWidget(id, rv)
        } catch (e: Exception) {
            // не ламаємо весь додаток через один віджет
        }
    }

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        var any = false
        for ((cls, kind) in providers()) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            for (id in ids) update(ctx, mgr, id, kind)
            if (ids.isNotEmpty()) any = true
        }
        if (any) scheduleNext(ctx)
    }

    fun scheduleNext(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, TickReceiver::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val next = (System.currentTimeMillis() / 60000L + 1L) * 60000L + 500L
        am.setAndAllowWhileIdle(AlarmManager.RTC, next, pi)
    }
}

abstract class BaseProvider(private val kind: WidgetKind) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) Widgets.update(context, appWidgetManager, id, kind)
        Widgets.scheduleNext(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        Widgets.update(context, appWidgetManager, appWidgetId, kind)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) Store.removeTheme(context, id)
    }
}

class LargeProvider : BaseProvider(WidgetKind.LARGE)
class SmallProvider : BaseProvider(WidgetKind.SMALL)
class StripProvider : BaseProvider(WidgetKind.STRIP)

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Widgets.updateAll(context)
    }
}
