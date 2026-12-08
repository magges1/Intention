package dk.intention.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: opens left / status and streak per app. */
class IntentionWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        update(context)
    }

    companion object {
        fun update(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, IntentionWidget::class.java))
                if (ids.isEmpty()) return
                val open = PendingIntent.getActivity(
                    ctx,
                    0,
                    Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val views = RemoteViews(ctx.packageName, R.layout.widget).apply {
                    setTextViewText(R.id.widget_body, body(ctx))
                    setOnClickPendingIntent(R.id.widget_root, open)
                }
                mgr.updateAppWidget(ids, views)
            } catch (e: Exception) {
                // never let the widget break the app
            }
        }

        private fun body(ctx: Context): String {
            val state = Store.load(ctx)
            if (state.apps.isEmpty()) return t(R.string.widget_no_apps)
            val now = System.currentTimeMillis()
            return state.apps.joinToString("\n") { app ->
                val status = when (val s = Blocker.status(state, app, now)) {
                    is Blocker.Status.Active -> t(R.string.open_until, hhmm(s.until))
                    is Blocker.Status.Blocked -> t(R.string.closed_until, hhmm(s.until))
                    is Blocker.Status.Available -> t(R.string.left_of, s.left, s.total)
                    is Blocker.Status.Exhausted -> t(R.string.closed_until, hhmm(s.nextAt))
                }
                "${app.label}: $status · 🔥${app.streak()}"
            }
        }
    }
}
