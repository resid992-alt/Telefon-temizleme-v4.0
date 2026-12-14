package az.temiz

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.text.format.Formatter
import android.widget.RemoteViews

private fun launch(c:Context) = Intent(c,MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
private fun shortcut(c:Context) = PendingIntent.getActivity(c,10,launch(c),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

class CleanWidgetProvider : AppWidgetProvider() {
    companion object {
        fun refresh(c:Context) {
            val m=AppWidgetManager.getInstance(c)
            val ids=m.getAppWidgetIds(ComponentName(c,CleanWidgetProvider::class.java))
            if(ids.isNotEmpty()) CleanWidgetProvider().onUpdate(c,m,ids)
        }
    }
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray) {
        val s=Monitor.read(context,false)
        val ram=if(s.isNull("ram")) "—" else (100-100*s.getLong("available")/s.getLong("ram")).toString()+"%"
        val disk=if(s.isNull("free")) "—" else Formatter.formatShortFileSize(context,s.getLong("free"))
        val views=RemoteViews(context.packageName,R.layout.widget_clean)
        views.setTextViewText(R.id.widget_stats,"RAM $ram · Boş $disk")
        views.setOnClickPendingIntent(R.id.widget_root,shortcut(context))
        views.setOnClickPendingIntent(R.id.widget_btn_clean,Status.open(context,"cache"))
        manager.updateAppWidget(ids,views)
    }
}

class CleanTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state=Tile.STATE_INACTIVE
            label="Təmiz Telefon"
            subtitle="RAM mərkəzi"
            updateTile()
        }
    }
    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        if(Build.VERSION.SDK_INT>=34) startActivityAndCollapse(Status.open(this,"ram"))
        else startActivityAndCollapse(launch(this).setAction("ram"))
    }
}
