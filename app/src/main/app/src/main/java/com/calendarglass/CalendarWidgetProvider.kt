package com.calendarglass

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

class CalendarWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateWidget(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_PREVIOUS || intent.action == ACTION_NEXT) {
            val prefs = context.getSharedPreferences("calendar_glass", Context.MODE_PRIVATE)
            val today = LocalDate.now()
            val current = YearMonth.of(
                prefs.getInt("year", today.year),
                prefs.getInt("month", today.monthValue)
            )
            val shown = if (intent.action == ACTION_PREVIOUS) current.minusMonths(1) else current.plusMonths(1)
            prefs.edit().putInt("year", shown.year).putInt("month", shown.monthValue).apply()
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, CalendarWidgetProvider::class.java))
                .forEach { updateWidget(context, manager, it) }
        }
    }

    companion object {
        const val ACTION_PREVIOUS = "com.calendarglass.PREVIOUS_MONTH"
        const val ACTION_NEXT = "com.calendarglass.NEXT_MONTH"

        private fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            val today = LocalDate.now()
            val prefs = context.getSharedPreferences("calendar_glass", Context.MODE_PRIVATE)
            val shown = YearMonth.of(
                prefs.getInt("year", today.year),
                prefs.getInt("month", today.monthValue)
            )
            val views = RemoteViews(context.packageName, R.layout.widget_calendar)
            views.setTextViewText(R.id.today_weekday,
                today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase(Locale.getDefault()))
            views.setTextViewText(R.id.today_number, today.dayOfMonth.toString())
            views.setTextViewText(R.id.today_month,
                today.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + today.year)
            views.setTextViewText(R.id.month_title,
                shown.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + shown.year)

            val previous = Intent(context, CalendarWidgetProvider::class.java).setAction(ACTION_PREVIOUS)
            val next = Intent(context, CalendarWidgetProvider::class.java).setAction(ACTION_NEXT)
            views.setOnClickPendingIntent(R.id.previous_month, PendingIntent.getBroadcast(
                context, 1, previous, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            views.setOnClickPendingIntent(R.id.next_month, PendingIntent.getBroadcast(
                context, 2, next, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

            val first = shown.atDay(1)
            val offset = first.dayOfWeek.value % 7 // Sunday-first
            val start = first.minusDays(offset.toLong())
            val labels = listOf("S", "M", "T", "W", "T", "F", "S")
            views.removeAllViews(R.id.calendar_grid)
            for (row in 0 until 7) {
                val rowView = RemoteViews(context.packageName, R.layout.calendar_row)
                for (col in 0 until 7) {
                    val cell = RemoteViews(context.packageName, R.layout.calendar_cell)
                    if (row == 0) {
                        cell.setTextViewText(R.id.cell_text, labels[col])
                        cell.setTextColor(R.id.cell_text, Color.rgb(137, 147, 165))
                    } else {
                        val date = start.plusDays(((row - 1) * 7 + col).toLong())
                        val isToday = date == today
                        cell.setTextViewText(R.id.cell_text, date.dayOfMonth.toString())
                        cell.setTextColor(R.id.cell_text, when {
                            isToday -> Color.WHITE
                            date.month == shown.month -> Color.rgb(23, 32, 51)
                            else -> Color.rgb(184, 191, 202)
                        })
                        if (isToday) cell.setInt(R.id.cell_text, "setBackgroundResource", R.drawable.today_dot)
                        else cell.setInt(R.id.cell_text, "setBackgroundResource", 0)
                    }
                    rowView.addView(R.id.calendar_row, cell)
                }
                views.addView(R.id.calendar_grid, rowView)
            }
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
