package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.QuickEntryActivity
import com.example.R
import com.example.data.Ledger
import com.example.data.money
import com.example.data.today

class LendenWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { render(context, manager, it) }
    }
    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        render(context, manager, appWidgetId)
    }

    companion object {
        private const val CACHE = "lenden_widget"
        fun publish(context: Context, ledger: Ledger, expires: Long) {
            val day = today()
            context.getSharedPreferences(CACHE, Context.MODE_PRIVATE).edit()
                .putLong("expires", expires).putString("day", day)
                .putLong("today", ledger.spending(day)).putLong("month", ledger.spending(day.take(7)))
                .putLong("cash", ledger.cash).putLong("receivable", ledger.receivable).apply()
            updateAll(context)
        }
        fun clear(context: Context) {
            context.getSharedPreferences(CACHE, Context.MODE_PRIVATE).edit().clear().apply()
            updateAll(context)
        }
        private fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, LendenWidget::class.java))
                .forEach { render(context, manager, it) }
        }
        private fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val prefs = context.getSharedPreferences(CACHE, Context.MODE_PRIVATE)
            val date = today()
            val cachedDate = prefs.getString("day", "") ?: ""
            val signedIn = prefs.getLong("expires", 0) * 1000 > System.currentTimeMillis()
            val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            val view = RemoteViews(context.packageName, R.layout.lenden_widget)
            val intent = Intent(context, QuickEntryActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val entry = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            view.setOnClickPendingIntent(R.id.widget_add, entry)
            view.setOnClickPendingIntent(R.id.widget_main, entry)
            view.setTextViewText(R.id.widget_add, context.getString(if (signedIn) R.string.widget_add_expense else R.string.widget_sign_in))
            view.setViewVisibility(R.id.widget_numbers, if (signedIn) View.VISIBLE else View.GONE)
            view.setViewVisibility(R.id.widget_extra, if (signedIn && height >= 136) View.VISIBLE else View.GONE)
            if (signedIn) {
                view.setTextViewText(R.id.widget_today, money(if (date == cachedDate) prefs.getLong("today", 0) else 0))
                view.setTextViewText(R.id.widget_cash, money(prefs.getLong("cash", 0)))
                val monthly = if (date.take(7) == cachedDate.take(7)) prefs.getLong("month", 0) else 0
                view.setTextViewText(R.id.widget_extra, context.getString(R.string.widget_detail, money(monthly), money(prefs.getLong("receivable", 0))))
            } else {
                view.setTextViewText(R.id.widget_today, "")
                view.setTextViewText(R.id.widget_cash, "")
                view.setTextViewText(R.id.widget_extra, "")
            }
            manager.updateAppWidget(id, view)
        }
    }
}
