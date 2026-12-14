package az.temiz

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

class DeviceTest {
    private val ins=InstrumentationRegistry.getInstrumentation()
    private val c=ins.targetContext
    private val db=Store.db(c)

    @Test fun offlineWorkflow() {
        assertEquals("az.temiz.cleaner",c.packageName)
        assertEquals(PackageManager.PERMISSION_DENIED,c.checkSelfPermission(Manifest.permission.INTERNET))
        val service=c.packageManager.getServiceInfo(ComponentName(c,CleanTileService::class.java),0)
        assertEquals(Manifest.permission.BIND_QUICK_SETTINGS_TILE,service.permission)
        // The package-added broadcast may arrive after instrumentation starts on a fresh device.
        val widget=ComponentName(c,CleanWidgetProvider::class.java)
        val manager=AppWidgetManager.getInstance(c)
        val deadline=android.os.SystemClock.elapsedRealtime()+15000
        while(manager.installedProviders.none { it.provider==widget } &&
            android.os.SystemClock.elapsedRealtime()<deadline) Thread.sleep(250)
        assertTrue("Guardian widget is missing from AppWidgetManager",
            manager.installedProviders.any { it.provider==widget })
        Plan.configure(c,1440,true,true).result.get(10,TimeUnit.SECONDS)
        val wm=WorkManager.getInstance(c)
        assertTrue(wm.getWorkInfosForUniqueWork("guardian.periodic").get(10,TimeUnit.SECONDS).any { !it.state.isFinished })
        Plan.configure(c,1440,false,true).result.get(10,TimeUnit.SECONDS)
        assertTrue(wm.getWorkInfosForUniqueWork("guardian.periodic").get(10,TimeUnit.SECONDS).none { !it.state.isFinished })
        assertTrue(Access.media(c).isEmpty())
        val p=c.prefs
        val notifications=c.getSystemService(android.app.NotificationManager::class.java)
        fun awaitNotice(visible:Boolean) {
            repeat(50) {
                if(notifications.activeNotifications.any { it.id==Status.ID }==visible) return
                Thread.sleep(100)
            }
            fail("Notification visibility expected $visible")
        }
        p.edit().putString("notice","silent").apply()
        if(Build.VERSION.SDK_INT>=33) {
            assertFalse(Status.allowed(c))
            Status.show(c,"Denied")
            awaitNotice(false)
            ins.uiAutomation.grantRuntimePermission(c.packageName,Manifest.permission.POST_NOTIFICATIONS)
        }
        Status.show(c,"Checking")
        awaitNotice(true)
        val note=notifications.activeNotifications.first { it.id==Status.ID }.notification
        assertEquals(3,note.actions.size)
        assertNotNull(note.contentIntent)
        p.edit().putString("notice","active").apply()
        Status.show(c,"Finished")
        awaitNotice(false)
        Status.show(c,"Working",true)
        awaitNotice(true)
        p.edit().putString("notice","off").apply()
        Status.show(c,"Off")
        awaitNotice(false)
        val sample=org.json.JSONObject().put("disk",2000000000L).put("free",150000000L)
            .put("temp",26.0).put("thermal",0).put("battery",80)
        assertNull(SilentScan.reason(sample,true))
        assertNotNull(SilentScan.reason(sample.put("free",900000000L),true))
        assertNotNull(SilentScan.reason(sample.put("temp",43),false))
        assertNotNull(SilentScan.reason(sample.put("temp",25).put("battery",10),false))
        assertFalse(Optimizer.global(c))
        assertTrue(Optimizer.blocked(c,"com.android.settings"))
        p.edit().putStringSet("protectedApps",setOf("guarded.fixture")).apply()
        assertTrue(Optimizer.blocked(c,"guarded.fixture"))
        CacheQueue.select(c,org.json.JSONArray().put("com.android.settings").put("guarded.fixture"))
        assertEquals(0,CacheQueue.entries(c).length())
        p.edit().putString("cacheQueue","[\"cancel.fixture\"]").apply()
        CacheQueue.finish(c,"cancel.fixture",false)
        assertEquals(0,CacheQueue.entries(c).length())
        val folder=java.io.File(c.cacheDir,"guardian-icons").apply { mkdirs() }
        val icon=java.io.File(folder,"a".repeat(64)+".png").apply { writeBytes(ByteArray(2048)) }
        val unrelated=java.io.File(folder,"not-managed.txt").apply { writeText("must remain") }
        assertEquals(0L,Optimizer.clear(c){true})
        assertTrue(icon.exists())
        val measured=Optimizer.optimize(c,false){false}
        assertTrue(measured.getLong("removed")>=2048L)
        assertTrue(measured.getLong("before")>0 && measured.getLong("after")>0)
        assertFalse(icon.exists())
        assertEquals("must remain",unrelated.readText())
        assertEquals(0L,Optimizer.clear(c){false})
        val old=c.getSharedPreferences("s",0)
        old.edit().putStringSet("wl",setOf("legacy.fixture")).commit()
        ScanEngine.run(c,true)
        assertEquals("denied",db.latest()!!.getString("state"))
        ScanEngine.pause(c)
        val before=db.latest()!!.getLong("id")
        ScanEngine.run(c,false)
        assertEquals(before,db.latest()!!.getLong("id"))
        val activity=ins.startActivitySync(Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        fun eval(source:String):String {
            val q=ArrayBlockingQueue<String>(1)
            ins.runOnMainSync {
                val view=activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as WebView
                view.evaluateJavascript(source){ q.offer(it ?: "") }
            }
            return q.poll(5,TimeUnit.SECONDS) ?: "timeout"
        }
        fun waitFor(check:String) {
            repeat(60) {
                if(eval(check)=="true") return
                Thread.sleep(200)
            }
            fail("UI assertion $check failed. "+eval("document.body.innerText"))
        }
        waitFor("document.body.innerText.includes('Resurs istifadəsi')")
        waitFor("Array.from(document.querySelectorAll('.meter')).every(m=>m.querySelector('b').getBoundingClientRect().bottom<m.getBoundingClientRect().bottom)")
        waitFor("document.querySelectorAll('nav button').length===4")
        for(key in listOf("ram","cache")) {
            eval("document.getElementById('$key-gauge').click()")
            waitFor("!!document.querySelector('main section') && document.querySelector('h1').textContent===pages['$key']")
            eval("go('home')")
            waitFor("!!document.getElementById('ram-gauge')")
        }
        for(theme in listOf("light","amoled","dark")) {
            eval("act('theme',{theme:'$theme'})")
            waitFor("document.documentElement.dataset.theme==='$theme'")
        }
        for(page in listOf("deep","clean","safe","dup","monitor","plan","recover","settings","home")) {
            eval("go('$page')")
            waitFor("!!document.querySelector('main section') && document.querySelector('h1').textContent===pages['$page']")
        }
        assertEquals(setOf("legacy.fixture"),old.getStringSet("wl",null))
        ins.runOnMainSync { activity.finish() }

        val permission=if(Build.VERSION.SDK_INT>=33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
        ins.uiAutomation.grantRuntimePermission(c.packageName,permission)
        val resolver=c.contentResolver
        val collection=MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uris=mutableListOf<android.net.Uri>()
        try {
            for(i in 1..3) {
                val values=ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME,"guardian-test-$i.png")
                    put(MediaStore.Images.Media.MIME_TYPE,"image/png")
                    put(MediaStore.Images.Media.IS_PENDING,1)
                }
                val uri=resolver.insert(collection,values)!!
                uris.add(uri)
                val bitmap=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(if(i==3) 0xff334455.toInt() else 0xff223344.toInt())
                resolver.openOutputStream(uri)!!.use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                resolver.update(uri,ContentValues().apply {put(MediaStore.Images.Media.IS_PENDING,0)},null,null)
            }
            val scan=Catalogue(c,db)
            val run=scan.start()
            assertTrue(scan.step(run){false}>=3)
            db.change("UPDATE runs SET state='limit' WHERE id=?",run)
            assertEquals(run,scan.start())
            ScanEngine.run(c,true)
            assertEquals("done",db.latest()!!.getString("state"))
            val exact=Dashboard.read(c,db,"dup","",0)
            assertTrue(exact.getLong("copies")>0)
            val f=exact.getJSONArray("items").getJSONObject(0)
            assertFalse(f.isNull("digest"))
            assertTrue(Dashboard.read(c,db,"dup","similar",0).getJSONArray("items").length()>=2)
            Protection.keep(db,f)
            assertFalse(Protection.canChange(db,db.row("SELECT * FROM files WHERE id=?",f.getLong("id"))!!))
            ScanEngine.run(c,true)
            assertEquals("done",db.latest()!!.getString("state"))
            assertEquals(exact.getLong("copies"),Dashboard.read(c,db,"dup","",0).getLong("copies"))
            val again=db.row("SELECT * FROM files WHERE uri=?",f.getString("uri"))!!
            assertEquals(1,again.getInt("original"))
            assertEquals(f.getString("digest"),again.getString("digest"))
            val other=db.row("SELECT * FROM files WHERE original=0 AND digest=? LIMIT 1",f.getString("digest"))!!
            val recovery=Recovery(c,db)
            val (id,_)=recovery.request(other,"trash")
            assertFalse(recovery.result(id,"trash",false))
            assertNull(recovery.item(id))
            val (rid,_)=recovery.request(other,"trash")
            fun trash(on:Boolean) {
                val v=ContentValues().apply { put(MediaStore.MediaColumns.IS_TRASHED,if(on)1 else 0) }
                assertEquals(1,resolver.update(android.net.Uri.parse(other.getString("uri")),v,null,null))
            }
            trash(true)
            assertTrue(recovery.result(rid,"trash",true))
            assertEquals("media",recovery.item(rid)!!.getString("state"))
            trash(false)
            assertTrue(recovery.result(rid,"restore",true))
            assertNull(recovery.item(rid))
        } finally { uris.forEach { resolver.delete(it,null,null) } }
    }
}
