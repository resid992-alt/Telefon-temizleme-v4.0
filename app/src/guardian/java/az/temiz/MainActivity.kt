package az.temiz

import android.annotation.SuppressLint
import android.app.*
import android.app.job.JobScheduler
import android.content.Intent
import android.net.Uri
import android.os.*
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.webkit.*
import android.widget.ImageView
import android.widget.Toast
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io=Executors.newSingleThreadExecutor()
    private val scans=Executors.newSingleThreadExecutor()
    private lateinit var web:WebView
    private val db by lazy { Store.db(applicationContext) }
    private val recovery by lazy { Recovery(applicationContext,db) }
    private var pendingId=-1L
    private var pendingOp=""
    private var confirming=false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        pendingId=state?.getLong("id",-1) ?: -1
        pendingOp=state?.getString("op") ?: ""
        web=WebView(this)
        setContentView(web)
        web.settings.apply {
            javaScriptEnabled=true
            allowFileAccess=false
            allowContentAccess=false
            blockNetworkLoads=true
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        web.webViewClient=object:WebViewClient() {
            override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=true
            override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest)=
                WebResourceResponse("text/plain","utf-8",ByteArrayInputStream(ByteArray(0)))
        }
        web.addJavascriptInterface(Bridge(),"Guardian")
        fun asset(file:String)=assets.open(file).bufferedReader().use { it.readText() }
        val page=asset("index.html").replace("/*STYLE*/",asset("style.css")).replace("/*CODE*/",asset("app.js"))
        web.loadDataWithBaseURL("https://guardian.invalid/",page,"text/html","UTF-8",null)
        // Stop only the obsolete v4 timers. Existing preferences and WebView data remain untouched.
        for(i in 1..2) {
            val target=Intent().setClassName(this,"az.temiz.CleanReceiver")
            val pi=PendingIntent.getBroadcast(this,i,target,PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if(pi!=null) getSystemService(AlarmManager::class.java).cancel(pi)
        }
        val scheduler=getSystemService(JobScheduler::class.java)
        listOf(4091,4092).forEach { id ->
            if(scheduler.getPendingJob(id)?.service?.className=="az.temiz.CleanJobService") scheduler.cancel(id)
        }
    }
    override fun onResume() {
        super.onResume()
        js("window.refresh && refresh()")
        CleanWidgetProvider.refresh(this)
    }
    override fun onSaveInstanceState(outState:Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("id",pendingId)
        outState.putString("op",pendingOp)
    }
    override fun onDestroy() {
        web.removeJavascriptInterface("Guardian")
        web.destroy()
        io.shutdown()
        scans.shutdown()
        super.onDestroy()
    }
    private fun ui(block:()->Unit) = runOnUiThread {
        if(!isFinishing && !isDestroyed) try { block() } catch (_:Exception) { message("Bu əməliyyat cihazda əlçatan deyil") }
    }
    private fun js(script:String) = ui { web.evaluateJavascript(script,null) }
    private fun message(s:String) = runOnUiThread {
        if(!isDestroyed) Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    }
    private fun later(block:()->Unit) {
        if(io.isShutdown) return
        io.execute {
            try { block() } catch (_:Exception) { message("Əməliyyat təsdiqlənmədi. İcazəni, faylı və boş yeri yoxlayın.") }
            js("window.refresh && refresh()")
        }
    }

    inner class Bridge {
        @JavascriptInterface fun request(token:Int,page:String,filter:String,offset:Int) {
            if(io.isShutdown) return
            io.execute {
                val data=try { Dashboard.read(this@MainActivity,db,page,filter,offset.coerceIn(0,10000000)) }
                    catch (_:Exception) { JSONObject().put("error",true) }
                js("window.receive && receive($token,"+JSONObject.quote(data.toString())+")")
            }
        }
        @JavascriptInterface fun act(action:String,raw:String) {
            if(raw.length>4096) return
            val args=runCatching { JSONObject(raw) }.getOrNull() ?: return
            val id=args.optLong("id",-1)
            when(action) {
                "scan" -> if(!ScanEngine.busy.get() && !scans.isShutdown) scans.execute {
                    ScanEngine.run(applicationContext,true)
                    js("window.refresh && refresh()")
                }
                "stop" -> ScanEngine.pause(applicationContext)
                "visual" -> ui { requestPermissions(Access.permissions(),1) }
                "audio" -> ui { requestPermissions(arrayOf(Access.audio()),2) }
                "folder","document" -> ui {
                    val tree=action=="folder"
                    val intent=Intent(if(tree) Intent.ACTION_OPEN_DOCUMENT_TREE else Intent.ACTION_OPEN_DOCUMENT)
                    if(!tree) intent.addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
                    intent.putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    startActivityForResult(intent,10)
                }
                "release" -> later {
                    val uri=Access.roots(this@MainActivity).first { it.toString()==args.getString("uri") }
                    val grant=contentResolver.persistedUriPermissions.first { it.uri==uri }
                    val write=if(grant.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0
                    contentResolver.releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or write)
                }
                "usage" -> ui { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                "storage" -> ui { startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                "app" -> ui {
                    val pkg=args.optString("pkg",packageName)
                    require(pkg.matches(Regex("[a-zA-Z0-9_.]+")))
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.fromParts("package",pkg,null)))
                }
                "theme" -> later {
                    val theme=args.getString("theme")
                    require(theme in setOf("dark","light","amoled"))
                    prefs.edit().putString("theme",theme).apply()
                }
                "plan" -> later { Plan.configure(applicationContext,args.getLong("minutes"),
                    args.getBoolean("enabled"),args.getBoolean("charging")) }
                "unprotect" -> later { db.change("DELETE FROM exclusions WHERE path=?",args.getString("path")) }
                "recheck" -> later { recovery.reconcile(id) }
                "preview","protect","protectFolder","original","unlock","trash","restore","purge" -> later {
                    val f=record(id,action)
                    when(action) {
                        "preview" -> preview(f)
                        "protect","protectFolder" -> Protection.exclude(db,f,action=="protectFolder")
                        "original" -> Protection.keep(db,f)
                        "unlock" -> db.change("UPDATE files SET original=0 WHERE id=?",id)
                        else -> ui { ask(f,action) }
                    }
                }
            }
        }
    }
    private fun record(id:Long,op:String):JSONObject {
        if(op=="restore" || op=="purge") return requireNotNull(recovery.item(id))
        val last=requireNotNull(db.latest())
        require(last.getString("scope")==Access.scope(this))
        return requireNotNull(db.row("SELECT * FROM files WHERE id=? AND run=?",id,last.getLong("id")))
    }
    private fun preview(f:JSONObject) {
        val uri=Uri.parse(f.getString("uri"))
        val mime=f.getString("mime")
        val bitmap=if(mime.startsWith("image/") || mime.startsWith("video/"))
            Duplicates.thumbnail(this,uri,640) else null
        val note=if(mime.startsWith("text/")) contentResolver.openInputStream(uri)!!.bufferedReader().use {
            val chars=CharArray(2048)
            String(chars,0,it.read(chars).coerceAtLeast(0))
        } else mime
        ui {
            val dialog=AlertDialog.Builder(this).setTitle(f.getString("name")).setPositiveButton("Bağla",null)
            if(bitmap!=null) dialog.setView(ImageView(this).apply { adjustViewBounds=true; setImageBitmap(bitmap) })
            else dialog.setMessage(note+"\n"+f.getString("path"))
            dialog.show()
        }
    }
    private fun ask(f:JSONObject,op:String) {
        if(confirming || pendingId>=0) return
        val media=Uri.parse(f.getString("uri")).authority==MediaStore.AUTHORITY
        val note=when(op) {
            "purge" -> "Birdəfəlik silinsin? Bu nüsxəni geri qaytarmaq mümkün olmayacaq."
            "restore" -> if(media) "Sistem zibil qutusundan bərpa edilsin?" else "Yeni boş fayl seçin. Seyfdəki nüsxə ayrıca silinənədək qalacaq."
            else -> if(media) "Android zibil qutusuna köçürülsün? Sistem müddət bitəndə faylı silə bilər."
                else "Lokal seyfə köçürülsün? Nüsxə yoxlandıqdan sonra mənbə silinəcək. Tətbiq silinsə və ya məlumatları təmizlənsə, seyf itəcək. Bu əməliyyat yer boşaltmır."
        }
        confirming=true
        fun confirm(second:Boolean) {
            AlertDialog.Builder(this).setTitle(if(second) "Şəxsi fayl ola bilər" else "Təsdiq")
                .setMessage(f.getString("path")+"\n\n"+if(second) "Faylı yoxladınız? "+note else note)
                .setNegativeButton("İmtina") { _,_ -> confirming=false }
                .setOnCancelListener { confirming=false }
                .setPositiveButton(if(second) "Təsdiq edirəm" else "Davam et") { _,_ ->
                    if(!second && op!="restore") confirm(true) else {
                        confirming=false
                        later { perform(f,op,media) }
                    }
                }.show()
        }
        confirm(false)
    }

    private fun perform(f:JSONObject,op:String,media:Boolean) {
        require(ScanEngine.busy.compareAndSet(false,true))
        try {
            val id=f.getLong("id")
            val current=record(id,op)
            require(current.getString("uri")==f.getString("uri"))
            if(media) {
                val (rid,request)=recovery.request(current,op)
                ui {
                    pendingId=rid
                    pendingOp=op
                    try { startIntentSenderForResult(request.intentSender,11,null,0,0,0) }
                    catch(e:Exception) { pendingId=-1; throw e }
                }
            } else when(op) {
                "trash" -> { recovery.protectCopy(current); message("Nüsxə yoxlanıldı və seyfə köçürüldü") }
                "restore" -> ui {
                    val i=Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(current.getString("mime")).putExtra(Intent.EXTRA_TITLE,current.getString("name"))
                        .putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                    startActivityForResult(i,12)
                    pendingId=id
                    pendingOp=op
                }
                "purge" -> { recovery.purgeCopy(current); message("Seyfdəki nüsxə silindi") }
            }
        } catch(e:Exception) { db.event(f,op,"Təsdiqlənmədi"); throw e }
        finally { ScanEngine.busy.set(false) }
    }
    override fun onRequestPermissionsResult(code:Int,p:Array<out String>,r:IntArray) {
        super.onRequestPermissionsResult(code,p,r)
        if(code==1) prefs.edit().putLong("selection",System.currentTimeMillis()).apply()
        js("refresh()")
    }
    override fun onActivityResult(code:Int,result:Int,data:Intent?) {
        super.onActivityResult(code,result,data)
        val ok=result==RESULT_OK
        if(code==10) {
            if(ok && data!=null) later {
                val flags=data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                val clip=data.clipData
                val uris=if(clip!=null) List(clip.itemCount) { clip.getItemAt(it).uri } else listOfNotNull(data.data)
                uris.forEach { uri ->
                    require(uri.scheme=="content" && (DocumentsContract.isTreeUri(uri) || DocumentsContract.isDocumentUri(this,uri)))
                    contentResolver.takePersistableUriPermission(uri,flags)
                }
                message("Giriş saxlandı. Skanı başladın.")
            }
        } else if(code==11 || code==12) {
            val id=pendingId
            val op=pendingOp
            pendingId=-1
            later {
                if(code==11) {
                    val verified=recovery.result(id,op,ok)
                    message(if(verified) "Əməliyyat təsdiqləndi" else "Əməliyyat təsdiqlənmədi")
                } else if(ok) {
                    recovery.restoreCopy(requireNotNull(recovery.item(id)),requireNotNull(data?.data))
                    message("Bərpa edildi. SHA-256 uyğun gəlir.")
                }
            }
        }
    }
}
