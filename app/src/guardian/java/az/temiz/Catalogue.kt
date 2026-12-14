package az.temiz

import android.Manifest.permission.*
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract as Docs
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as Col
import org.json.JSONArray
import org.json.JSONObject

internal object Access {
    fun permissions() = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(READ_MEDIA_IMAGES,READ_MEDIA_VIDEO,READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 -> arrayOf(READ_MEDIA_IMAGES,READ_MEDIA_VIDEO)
        else -> arrayOf(READ_EXTERNAL_STORAGE)
    }
    fun audio() = if (Build.VERSION.SDK_INT >= 33) READ_MEDIA_AUDIO else READ_EXTERNAL_STORAGE
    fun granted(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun media(c: Context) = (permissions().toList()+audio()).filter { granted(c,it) }
    fun roots(c: Context) = c.contentResolver.persistedUriPermissions.filter { it.isReadPermission }
        .map { it.uri }.sortedBy { it.toString() }
    fun scope(c: Context):String {
        val mediaAccess=media(c)
        val resources=mediaAccess + roots(c).map { it.toString() }
        if(mediaAccess.isEmpty()) return resources.joinToString("|")
        val version=runCatching { MediaStore.getVersion(c,MediaStore.VOLUME_EXTERNAL_PRIMARY) }.getOrNull()
        return (resources+listOf(version ?: "unknown",c.prefs.getLong("selection",0).toString())).joinToString("|")
    }
    fun describe(c: Context) = JSONObject().put("roots",JSONArray(roots(c).map {
        if (Docs.isTreeUri(it)) Docs.getTreeDocumentId(it) else Docs.getDocumentId(it)
    })).put("audio",granted(c,audio())).put("visual", when {
        permissions().take(2).all { granted(c,it) } -> "full"
        permissions().any { granted(c,it) } -> "partial"
        else -> "none"
    })
}

internal class Catalogue(private val c: Context, private val db: SQLiteDatabase) {
    private val resolver = c.contentResolver
    private val currentVersion by lazy {
        runCatching { MediaStore.getVersion(c,MediaStore.VOLUME_EXTERNAL_PRIMARY) }.getOrNull()
    }
    private val media = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val columns = arrayOf(Docs.Document.COLUMN_DOCUMENT_ID,Docs.Document.COLUMN_DISPLAY_NAME,
        Docs.Document.COLUMN_MIME_TYPE,Docs.Document.COLUMN_SIZE,Docs.Document.COLUMN_LAST_MODIFIED)

    fun start(): Long {
        val scope = Access.scope(c)
        val old = db.latest()
        if (old != null && old.isNull("ended") && scope == old.getString("scope")) {
            db.change("UPDATE runs SET state='running' WHERE id=?",old.getLong("id"))
            return old.getLong("id")
        }
        db.atomic {
            db.execSQL("UPDATE runs SET state='changed', ended=strftime('%s','now')*1000 WHERE ended IS NULL")
            db.execSQL("DELETE FROM queue")
            db.execSQL("DELETE FROM bands")
            db.execSQL("DELETE FROM similar")
            db.change("INSERT INTO runs(started,phase,state,scope) VALUES(?,'index','running',?)",System.currentTimeMillis(),scope)
            if (Access.media(c).isNotEmpty()) enqueue(media,"primary:")
            for (root in Access.roots(c)) {
                if (Docs.isTreeUri(root)) {
                    val id = Docs.getTreeDocumentId(root)
                    enqueue(Docs.buildDocumentUriUsingTree(root,id),id)
                } else enqueue(root,Docs.getDocumentId(root))
            }
        }
        return db.latest()!!.getLong("id")
    }

    private fun enqueue(uri: Uri,path: String) = db.change("INSERT OR IGNORE INTO queue(uri,path) VALUES(?,?)",uri.toString(),path)

    fun step(run: Long, stop: () -> Boolean): Int {
        val item = db.row("SELECT * FROM queue ORDER BY id LIMIT 1")
        if (item == null) {
            db.change("UPDATE runs SET phase='hash' WHERE id=? AND phase='index'",run)
            if (Duplicates.evaluate(c,db,run,stop)) return 1
            val free = Monitor.read(c).optional("free")
            db.atomic {
                db.change("""UPDATE runs SET ended=?, free=?,state=CASE WHEN scope='' THEN 'denied'
                    WHEN errors>0 THEN 'partial' ELSE 'done' END WHERE id=?""",System.currentTimeMillis(),free,run)
                db.change("DELETE FROM files WHERE run<>?",run)
            }
            return -1
        }
        val uri = Uri.parse(item.getString("uri"))
        val id = item.getLong("id")
        val pos = item.getLong("pos")
        val tree = uri != media && Docs.isTreeUri(uri)
        val target = if (tree) Docs.buildChildDocumentsUriUsingTree(uri,Docs.getDocumentId(uri)) else uri
        var count=0
        try {
            val cursor = if (uri == media) resolver.query(media,
                arrayOf(Col._ID,Col.DISPLAY_NAME,Col.MIME_TYPE,Col.SIZE,Col.DATE_MODIFIED,Col.RELATIVE_PATH,
                    MediaStore.Files.FileColumns.MEDIA_TYPE,Col.GENERATION_MODIFIED),
                "_id>? AND media_type IN (1,2,3) AND is_pending=0 AND is_trashed=0",arrayOf(pos.toString()),"_id ASC")
                else resolver.query(target,columns,null,null,null)
            requireNotNull(cursor).use { cur ->
                require(!cur.extras.getBoolean(Docs.EXTRA_LOADING))
                if (uri != media && pos>0) cur.moveToPosition(pos.toInt()-1)
                db.atomic {
                    var next = pos
                    var exhausted = false
                    while (count<100 && !stop()) {
                        if (!cur.moveToNext()) { exhausted=true; break }
                        if (uri == media) {
                            next=cur.getLong(0)
                            indexMedia(cur,run,next)
                        } else {
                            next++
                            indexDoc(cur,run,uri,tree)
                        }
                        count++
                    }
                    if (exhausted) {
                        if (next==0L && tree && Docs.getDocumentId(uri)!=Docs.getTreeDocumentId(uri)) {
                            val path = item.getString("path")
                            index(run,uri,path,null,path.substringAfterLast('/'),FileRules.DIR,0L,null,null)
                        }
                        db.change("DELETE FROM queue WHERE id=?",id)
                    } else db.change("UPDATE queue SET pos=? WHERE id=?",next,id)
                    db.change("UPDATE runs SET seen=seen+? WHERE id=?",count,run)
                }
            }
        } catch (_: Exception) {
            db.atomic {
                db.change("UPDATE runs SET errors=errors+1 WHERE id=?",run)
                db.change("DELETE FROM queue WHERE id=?",id)
            }
        }
        return count
    }

    private fun Cursor.number(i:Int) = if (isNull(i)) null else getLong(i)
    private fun indexMedia(cur:Cursor, run:Long, id:Long) {
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val base = when(cur.getInt(6)) {
            1 -> MediaStore.Images.Media.getContentUri(volume)
            2 -> MediaStore.Audio.Media.getContentUri(volume)
            else -> MediaStore.Video.Media.getContentUri(volume)
        }
        val name=cur.getString(1) ?: return
        val path="primary:"+(cur.getString(5) ?: "")+name
        index(run,ContentUris.withAppendedId(base,id),path,null,name,cur.getString(2) ?: "application/octet-stream",
            cur.number(3),cur.number(4)?.times(1000L),cur.number(7))
    }

    private fun indexDoc(cur:Cursor,run:Long,uri:Uri,tree:Boolean) {
        val docId=cur.getString(0)
        val name=cur.getString(1) ?: return
        val type=cur.getString(2) ?: "application/octet-stream"
        val child=if(tree) Docs.buildDocumentUriUsingTree(uri,docId) else uri
        val path=if(child.authority=="com.android.externalstorage.documents") docId else child.authority+":"+docId+"/"+name
        if(type==FileRules.DIR) {
            if(tree && !Protection.system(path)) enqueue(child,path)
        } else index(run,child,path,if(tree) uri.toString() else null,name,type,cur.number(3),cur.number(4),null)
    }

    private fun index(run:Long,uri:Uri,path:String,parent:String?,name:String,type:String,size:Long?,mtime:Long?,generation:Long?) {
        if(Protection.system(path)) return
        val old=db.row("SELECT * FROM files WHERE physical=?",path)
        if(old?.optLong("run")==run) return
        val version=if(uri.authority==MediaStore.AUTHORITY) currentVersion else null
        val same=old!=null && size!=null && mtime!=null && mtime>0 && old.optLong("bytes",-1)==size &&
            old.optLong("modified")==mtime && old.optString("uri")==uri.toString() &&
            (uri.authority!=MediaStore.AUTHORITY || (version!=null && old.optString("version")==version &&
                generation!=null && old.optLong("generation",-1)==generation))
        val tags=FileRules.tags(path,size,mtime,System.currentTimeMillis(),type==FileRules.DIR)
        db.change("""INSERT OR REPLACE INTO files
            (physical,uri,path,parent,name,mime,bytes,modified,tags,run,digest,visual,original,generation,version)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",path,uri.toString(),path,parent,name,type,size,mtime,tags,run,
            if(same) old?.optional("digest") else null, if(same) old?.optional("visual") else null,
            old?.optInt("original") ?: 0,generation,version)
    }
}
