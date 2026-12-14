package az.temiz

import android.app.*
import android.content.*
import android.os.Build
import android.text.format.Formatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONObject

internal object Status {
    const val ID=510
    const val CHANNEL="guardian-status"
    val cleaning=AtomicBoolean()
    val stop=AtomicBoolean()
    private val executor=Executors.newSingleThreadExecutor()
    fun allowed(c:Context)= (Build.VERSION.SDK_INT<33 || Access.granted(c,android.Manifest.permission.POST_NOTIFICATIONS)) &&
        c.getSystemService(NotificationManager::class.java).areNotificationsEnabled() &&
        c.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE
    fun choice(c:Context)=c.prefs.getString("notice","off") ?: "off"
    fun time(ms:Long)=if(ms>0) SimpleDateFormat("dd.MM HH:mm",Locale.US).format(Date(ms)) else "—"
    fun open(c:Context,page:String)=PendingIntent.getActivity(c,if(page=="cache") 510 else 511,
        Intent(c,MainActivity::class.java).setAction(page).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun control(c:Context,key:String)=PendingIntent.getBroadcast(c,512,
        Intent(c,MonitorControl::class.java).setAction(key),PendingIntent.FLAG_IMMUTABLE)
    fun show(c:Context,stage:String,working:Boolean=false) {
        val manager=c.getSystemService(NotificationManager::class.java)
        val mode=choice(c)
        c.prefs.edit().putString("stage",stage).apply()
        if(mode=="off" || (mode=="active" && !working) || !allowed(c)) {
            manager.cancel(ID)
            return
        }
        runCatching {
            manager.createNotificationChannel(NotificationChannel(CHANNEL,"Səssiz sistem monitoru",NotificationManager.IMPORTANCE_LOW))
            val m=Monitor.read(c,false)
            val p=c.prefs
            val checked=JSONObject(p.getString("checkedApps","{}")!!)
            fun bytes(n:Long)=if(n<0) "—" else Formatter.formatShortFileSize(c,n)
            val summary="Boş RAM "+bytes(m.optLong("available",-1))+" · Yaddaş "+bytes(m.optLong("free",-1))
            val next=if(p.getBoolean("scheduled",false)&&!p.getBoolean("paused",false)) time(p.getLong("next",0)) else "—"
            val text=summary+"\nYoxlanmış tətbiq "+checked.optString("count","—")+" · Keş "+bytes(checked.optLong("bytes",-1))+
                "\nSon öz keş təmizliyi "+bytes(p.getLong("removed",-1))+
                "\nSon yoxlama "+time(checked.optLong("time"))+" · Növbəti ≈ "+next
            val details=open(c,"monitor")
            val b=Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_tile_clean)
                .setContentTitle("Təmiz Telefon PRO · $stage").setContentText(summary)
                .setStyle(Notification.BigTextStyle().bigText(text)).setOnlyAlertOnce(true)
                .setOngoing(true).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(details)
                .addAction(R.drawable.ic_tile_clean,"Dayandır",control(c,"pause"))
                .addAction(R.drawable.ic_tile_clean,"İndi təmizlə",control(c,"own"))
                .addAction(R.drawable.ic_tile_clean,"Keşləri təmizlə",open(c,"cache"))
            manager.notify(ID,b.build())
        }
    }
    fun clean(c:Context,auto:Boolean,cancel:()->Boolean={false}) {
        if(!cleaning.compareAndSet(false,true))return
        try {
            stop.set(false)
            show(c,"Öz keşi yoxlanılır",true)
            val result=Optimizer.optimize(c,auto) { stop.get() || cancel() }
            c.prefs.edit().putLong("removed",result.getLong("removed")).apply()
            if(!stop.get() && !cancel()) Optimizer.summary(c)
            show(c,when {
                stop.get() || cancel() -> "Dayandırıldı"
                result.getLong("removed")>0 -> "Öz keşi təmizləndi"
                else -> "Silinən keş yoxdur"
            })
        } finally { cleaning.set(false) }
    }
    fun async(block:()->Unit) { executor.execute(block) }
}
class MonitorControl:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        val c=context.applicationContext
        if(intent.action=="pause") {
            Status.stop.set(true)
            ScanEngine.pause(c)
            Status.show(c,"Fasilə")
        } else if(intent.action=="own") {
            val token=goAsync()
            Status.async {
                try { Status.clean(c,false) } catch(_:Exception) { Status.show(c,"Yoxlama alınmadı") }
                finally { token.finish() }
            }
        }
    }
}
