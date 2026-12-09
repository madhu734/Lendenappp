package com.example

import android.app.Application
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.data.Entry
import com.example.data.Ledger
import com.example.data.today
import com.example.widget.LendenWidget
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LendenWidgetTest {
    @Test
    fun updatesSummaryAndClearsAmountsOnSignOut() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = AppWidgetManager.getInstance(app)
        val host = shadowOf(manager)
        val id = host.createWidget(LendenWidget::class.java, R.layout.lenden_widget)
        val day = today()
        val expense = Entry("test", 80.0, "food", "", day, day)
        val expiry = System.currentTimeMillis() / 1000 + 300
        LendenWidget.publish(app, Ledger(1000.0, day, emptyList(), listOf(expense)), expiry)

        var view = host.getViewFor(id)
        assertEquals("BDT 80", view.findViewById<TextView>(R.id.widget_today).text.toString())
        assertEquals("BDT 920", view.findViewById<TextView>(R.id.widget_cash).text.toString())
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_extra).visibility)

        val large = Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 155) }
        manager.updateAppWidgetOptions(id, large)
        LendenWidget().onAppWidgetOptionsChanged(app, manager, id, large)
        view = host.getViewFor(id)
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_extra).visibility)
        view.findViewById<View>(R.id.widget_add).performClick()
        assertEquals(QuickEntryActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)

        LendenWidget.clear(app)
        view = host.getViewFor(id)
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_numbers).visibility)
        assertEquals("", view.findViewById<TextView>(R.id.widget_cash).text.toString())
        assertEquals("Sign in", view.findViewById<TextView>(R.id.widget_add).text.toString())
    }
}
