package app.danskly.data

import android.app.Application
import android.appwidget.AppWidgetManager
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import app.danskly.DansklyApplication
import app.danskly.R
import app.danskly.core.learning.finishDay
import app.danskly.support.testGraph
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DansklyWidgetTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val widgets get() = shadowOf(AppWidgetManager.getInstance(app))

    @After
    fun forgetGraph() {
        (app as DansklyApplication).graph = null
    }

    private fun line(id: Int, view: Int) = widgets.getViewFor(id).findViewById<TextView>(view).text.toString()

    @Test
    fun showsTheStreakAndTodaysGoalAndFollowsProgress() {
        val g = testGraph()
        (app as DansklyApplication).graph = g
        // Nothing placed yet: nothing to do.
        DansklyWidget.refresh(app)
        val id = widgets.createWidget(DansklyWidget::class.java, R.layout.widget_danskly)
        assertEquals("🔥 Почни серію", line(id, R.id.widget_streak))
        assertEquals("Завдання дня: 0 з 4", line(id, R.id.widget_goal))
        assertEquals("Слово дня: ${g.repository.wordOfDay().danish}", line(id, R.id.widget_next))
        g.repository.recordAction()
        g.repository.finishDay()
        DansklyWidget.refresh(app)
        assertEquals("🔥 1 день", line(id, R.id.widget_streak))
        assertEquals("Мету дня виконано ✓", line(id, R.id.widget_goal))
    }
}
