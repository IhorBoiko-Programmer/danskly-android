package app.danskly.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.danskly.DansklyActivity
import app.danskly.DansklyApplication
import app.danskly.R
import app.danskly.core.learning.WidgetText

/** The home-screen widget: the streak, today's goal and what to do next. A tap opens the app. */
class DansklyWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val views = views(context)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    companion object {
        fun views(context: Context): RemoteViews {
            val text = WidgetText.of((context.applicationContext as DansklyApplication).graph().repository)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, DansklyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
            return RemoteViews(context.packageName, R.layout.widget_danskly).apply {
                setTextViewText(R.id.widget_streak, text.streak)
                setTextViewText(R.id.widget_goal, text.goal)
                setTextViewText(R.id.widget_next, text.next)
                setOnClickPendingIntent(R.id.widget_root, open)
            }
        }

        /** Shows the latest progress on every widget the learner has placed. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            DansklyWidget().onUpdate(context, manager, manager.getAppWidgetIds(ComponentName(context, DansklyWidget::class.java)))
        }
    }
}
