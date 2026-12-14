package az.temiz

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Debug
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import android.util.Base64
import android.util.LruCache
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

internal object Optimizer {
    private val icons=LruCache<String,String>(40)
    private var storeIcons=true
    private fun folder(c:Context)=File(c.cacheDir,"guardian-icons")
    private val pattern=Regex("[0-9a-f]{64}\\.png")
    private fun managed(c:Context):List<File> {
        val dir=folder(c)
        if(Files.isSymbolicLink(dir.toPath())) return emptyList()
        return dir.listFiles()?.filter { pattern.matches(it.name) && !Files.isSymbolicLink(it.toPath()) && it.isFile }.orEmpty()
    }
    fun ownedBytes(c:Context)=managed(c).sumOf { it.length() }
    @Synchronized fun clear(c:Context,stop:()->Boolean):Long {
        icons.evictAll()
        storeIcons=false
        var removed=0L
        for(file in managed(c)) {
            if(stop()) break
            val size=file.length()
            if(file.delete() && !file.exists()) removed+=size
        }
        return removed
    }

    @Synchronized private fun icon(c:Context,pkg:String):String? = runCatching {
        val pm=c.packageManager
        val key=Fingerprints.sha((pkg+"@"+pm.getPackageInfo(pkg,0).lastUpdateTime).byteInputStream())
        icons.get(key)?.let { return@runCatching it }
        val dir=folder(c)
        check(!Files.isSymbolicLink(dir.toPath()))
        val file=File(dir,"$key.png")
        check(!Files.isSymbolicLink(file.toPath()))
        val bytes=if(file.isFile && file.length() in 1..65536) file.readBytes() else {
            val drawable=pm.getApplicationIcon(pkg)
            val bmp=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888)
            drawable.setBounds(0,0,72,72)
            drawable.draw(Canvas(bmp))
            val out=ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG,95,out)
            bmp.recycle()
            out.toByteArray().also {
                if(storeIcons && (dir.isDirectory || dir.mkdir())) runCatching { if(file.createNewFile()) file.writeBytes(it) }
            }
        }
        Base64.encodeToString(bytes,Base64.NO_WRAP).also { icons.put(key,it) }
    }.getOrNull()

    fun fixed(c:Context,pkg:String):Boolean = runCatching {
        if(pkg==c.packageName) return@runCatching false
        val a=c.packageManager.getApplicationInfo(pkg,0)
        a.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0 ||
            listOf("security","antivirus","authenticator","password","wallet","vpn","keyguard").any { pkg.contains(it,true) } ||
            c.getSystemService(DevicePolicyManager::class.java).activeAdmins.orEmpty().any { it.packageName==pkg }
    }.getOrDefault(true)
    fun blocked(c:Context,pkg:String)=pkg in c.prefs.getStringSet("protectedApps",emptySet()).orEmpty() ||
        pkg in c.getSharedPreferences("s",0).getStringSet("wl",emptySet()).orEmpty() || fixed(c,pkg)
    fun toggle(c:Context,pkg:String) {
        require(!fixed(c,pkg) && pkg!=c.packageName)
        val list=c.prefs.getStringSet("protectedApps",emptySet()).orEmpty().toMutableSet()
        if(!list.add(pkg)) list.remove(pkg)
        c.prefs.edit().putStringSet("protectedApps",list).apply()
    }
    fun canManage(c:Context,pkg:String):Boolean = pkg!=c.packageName && !blocked(c,pkg) &&
        c.packageManager.getLaunchIntentForPackage(pkg)!=null

    fun global(c:Context):Boolean = Environment.isExternalStorageManager() &&
        c.checkSelfPermission(android.Manifest.permission.MANAGE_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED &&
        Intent(StorageManager.ACTION_CLEAR_APP_CACHE).resolveActivity(c.packageManager)!=null

    fun cache(c:Context,pkg:String):Long?=runCatching {
        val info=c.packageManager.getApplicationInfo(pkg,0)
        c.getSystemService(StorageStatsManager::class.java)
            .queryStatsForPackage(info.storageUuid,pkg,Process.myUserHandle()).cacheBytes
    }.getOrNull()

    private fun usage(c:Context):Map<String,Long>?=runCatching {
        if(!Monitor.usage(c)) return@runCatching null
        val now=System.currentTimeMillis()
        val manager=c.getSystemService(UsageStatsManager::class.java)
        val last=manager.queryAndAggregateUsageStats(now-30*FileRules.DAY,now)
            .mapValues { it.value.lastTimeUsed }.toMutableMap()
        val events=manager.queryEvents(now-FileRules.DAY,now) ?: return@runCatching null
        val event=UsageEvents.Event()
        while(events.hasNextEvent()) {
            events.getNextEvent(event)
            if(event.eventType==UsageEvents.Event.ACTIVITY_RESUMED) {
                last[event.packageName]=maxOf(last[event.packageName] ?: 0L,event.timeStamp)
            }
        }
        last
    }.getOrNull()

    private fun processes(c:Context):JSONArray {
        val out=JSONArray()
        val list=runCatching { c.getSystemService(ActivityManager::class.java).runningAppProcesses }.getOrNull()
        list.orEmpty().take(60).forEach {
            val state=when(it.importance) {
                100 -> "Ön planda"
                125 -> "Ön plan xidməti"
                200 -> "Görünür"
                230 -> "Hiss edilən"
                300 -> "Xidmət"
                400 -> "Keşlənmiş"
                else -> "Android səviyyəsi "+it.importance
            }
            out.put(JSONObject().put("name",it.processName).put("state",state))
        }
        return out
    }

    fun summary(c:Context,rows:JSONArray=Monitor.apps(c)):JSONObject {
        val sizes=(0 until rows.length()).mapNotNull { i ->
            val a=rows.getJSONObject(i)
            if(a.isNull("cache")) null else a.getLong("cache")
        }
        val report=JSONObject().put("time",System.currentTimeMillis()).put("count",sizes.size)
            .field("bytes",if(sizes.isEmpty()) null else sizes.sum())
        c.prefs.edit().putString("checkedApps",report.toString()).apply()
        return report
    }
    fun list(c:Context,page:String,filter:String,offset:Int):JSONObject {
        val isRam=page=="ram"
        val now=System.currentTimeMillis()
        val last=if(isRam) usage(c) else null
        val source=Monitor.apps(c)
        val result=summary(c,source)
        val apps=(0 until source.length()).map { source.getJSONObject(it) }.filter { a ->
            val pkg=a.getString("pkg")
            val time=last?.get(pkg)?.takeIf { it in 1..now }
            val protected=blocked(c,pkg)
            a.field("last",time).put("protected",protected).put("own",pkg==c.packageName)
                .put("fixed",fixed(c,pkg) || pkg in c.getSharedPreferences("s",0).getStringSet("wl",emptySet()).orEmpty())
            when(filter) {
                "protected" -> protected
                "1","6","24" -> time!=null && now-time<=filter.toLong()*3600000
                "unused" -> last!=null && last.isNotEmpty() && (time==null || time<now-30*FileRules.DAY) &&
                    runCatching { c.packageManager.getPackageInfo(pkg,0).firstInstallTime<now-30*FileRules.DAY }.getOrDefault(false)
                else -> true
            }
        }.sortedByDescending { it.optLong(if(isRam) "last" else if(filter=="size") "total" else "cache",-1) }
        val items=JSONArray()
        for(a in apps.drop(offset).take(20)) {
            if(!isRam) a.field("icon",icon(c,a.getString("pkg")))
            items.put(a)
        }
        return result.put("items",items).put("more",apps.size>offset+20)
            .put("owned",ownedBytes(c)).put("global",global(c)).put("usageAvailable",last!=null)
            .put("processes",if(isRam) processes(c) else JSONArray())
            .put("queue",JSONArray(c.prefs.getString("cacheQueue","[]")))
    }

    @Synchronized fun record(c:Context,entry:JSONObject) {
        val list=JSONArray(c.prefs.getString("optimizations","[]"))
        while(list.length()>=40) list.remove(0)
        list.put(entry.put("at",System.currentTimeMillis()))
        c.prefs.edit().putString("optimizations",list.toString()).apply()
    }

    fun optimize(c:Context,auto:Boolean,stop:()->Boolean):JSONObject {
        val start=Monitor.read(c,false)
        val pss=Debug.getPss()*1024L
        val removed=clear(c,stop)
        val end=Monitor.read(c,false)
        val result=JSONObject().put("kind",if(auto) "Planlı" else "Əl ilə")
            .put("removed",removed).field("before",start.optional("available")).field("after",end.optional("available"))
            .put("pssBefore",pss).put("pssAfter",Debug.getPss()*1024L).put("stopped",stop())
        record(c,result)
        return result
    }
}
