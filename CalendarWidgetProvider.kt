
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
import java.util.Calendar
import java.util.Locale

class CalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        ids.forEach { updateWidget(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        when (intent.action) {
            ACTION_PREV, ACTION_NEXT -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )

                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    val key = "month_offset_$id"
                    val delta = if (intent.action == ACTION_PREV) -1 else 1

                    prefs.edit()
                        .putInt(key, prefs.getInt(key, 0) + delta)
                        .apply()

                    updateWidget(
                        context,
                        AppWidgetManager.getInstance(context),
                        id
                    )
                }
            }

            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, CalendarWidgetProvider::class.java)
                )
                ids.forEach { updateWidget(context, manager, it) }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()

        appWidgetIds.forEach {
            editor.remove("month_offset_$it")
        }

        editor.apply()
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        private const val PREFS = "calendar_glass_preferences"
        private const val ACTION_PREV = "com.joel.calendarwidget.PREV_MONTH"
        private const val ACTION_NEXT = "com.joel.calendarwidget.NEXT_MONTH"

        fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val views = RemoteViews(
                context.packageName,
                R.layout.widget_calendar
            )

            val today = LocalDate.now()
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val offset = prefs.getInt("month_offset_$widgetId", 0)
            val month = YearMonth.from(today).plusMonths(offset.toLong())
            val locale = Locale.getDefault()

            views.setTextViewText(
                R.id.today_number,
                today.dayOfMonth.toString()
            )

            views.setTextViewText(
                R.id.today_weekday,
                today.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            )

            views.setTextViewText(
                R.id.today_month,
                today.month.getDisplayName(TextStyle.FULL, locale) +
                    " " + today.year
            )

            views.setTextViewText(
                R.id.month_title,
                month.month.getDisplayName(TextStyle.FULL, locale) +
                    " " + month.year
            )

            val calendar = Calendar.getInstance()
            val firstDay = calendar.firstDayOfWeek

            val weekdayIds = intArrayOf(
                R.id.wd0, R.id.wd1, R.id.wd2, R.id.wd3,
                R.id.wd4, R.id.wd5, R.id.wd6
            )

            for (i in 0..6) {
                val calendarDay = ((firstDay - 1 + i) % 7) + 1
                val labelDate = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_WEEK, calendarDay)
                }

                val label = java.text.SimpleDateFormat(
                    "EEEEE",
                    locale
                ).format(labelDate.time)

                views.setTextViewText(
                    weekdayIds[i],
                    label.uppercase(locale)
                )
            }

            val first = month.atDay(1)
            val firstIso = first.dayOfWeek.value
            val firstCalendar =
                if (firstDay == Calendar.SUNDAY) 7 else firstDay - 1

            val offsetDays = Math.floorMod(
                firstIso - firstCalendar,
                7
            )

            for (cell in 0 until 42) {
                val row = cell / 7
                val col = cell % 7
                val name = "day_${row}_${col}"

                val id = context.resources.getIdentifier(
                    name,
                    "id",
                    context.packageName
                )

                val dayNumber = cell - offsetDays + 1

                if (dayNumber in 1..month.lengthOfMonth()) {
                    views.setTextViewText(id, dayNumber.toString())

                    val isToday =
                        offset == 0 && dayNumber == today.dayOfMonth

                    if (isToday) {
                        views.setInt(
                            id,
                            "setBackgroundResource",
                            R.drawable.today_circle
                        )
                        views.setTextColor(id, Color.WHITE)
                    } else {
                        views.setInt(
                            id,
                            "setBackgroundResource",
                            0
                        )
                        views.setTextColor(
                            id,
                            Color.rgb(23, 32, 44)
                        )
                    }
                } else {
                    views.setTextViewText(id, "")
                    views.setInt(
                        id,
                        "setBackgroundResource",
                        0
                    )
                }
            }

            views.setOnClickPendingIntent(
                R.id.prev_month,
                monthPendingIntent(context, widgetId, ACTION_PREV, 1)
            )

            views.setOnClickPendingIntent(
                R.id.next_month,
                monthPendingIntent(context, widgetId, ACTION_NEXT, 2)
            )

            val openCalendar = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_APP_CALENDAR)

            val openPending = PendingIntent.getActivity(
                context,
                widgetId + 9000,
                openCalendar,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(
                R.id.widget_root,
                openPending
            )

            manager.updateAppWidget(widgetId, views)
        }

        private fun monthPendingIntent(
            context: Context,
            widgetId: Int,
            action: String,
            code: Int
        ): PendingIntent {
            val intent = Intent(
                context,
                CalendarWidgetProvider::class.java
            ).apply {
                this.action = action
                putExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    widgetId
                )
            }

            return PendingIntent.getBroadcast(
                context,
                widgetId * 10 + code,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
