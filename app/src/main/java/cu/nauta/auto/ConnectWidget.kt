package cu.nauta.auto

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews

/** Widget de la pantalla de inicio: estado y botones Conectar / Desconectar. */
class ConnectWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, build(context))
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ConnectWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, build(context))
        }

        private fun build(context: Context): RemoteViews {
            val app = context.applicationContext as NautaApp
            val event = ConnectService.events.value
            val status = when {
                app.prefs.manualOff -> "Desconectado (manual)"
                event == null -> "Esperando…"
                else -> event.indicator.label
            }
            val views = RemoteViews(context.packageName, R.layout.widget_connect)
            views.setTextViewText(R.id.w_user, app.prefs.credentials?.username ?: "Sin cuenta")
            views.setTextViewText(R.id.w_status, status)
            views.setOnClickPendingIntent(R.id.w_connect, action(context, 1, QuickActions.ACTION_CONNECT))
            views.setOnClickPendingIntent(R.id.w_disconnect, action(context, 2, QuickActions.ACTION_DISCONNECT))
            return views
        }

        private fun action(context: Context, code: Int, action: String): PendingIntent {
            val intent = Intent(context, QuickActionReceiver::class.java).setAction(action)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
            return PendingIntent.getBroadcast(context, code, intent, flags)
        }
    }
}
