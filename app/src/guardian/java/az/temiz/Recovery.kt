package az.temiz

import android.app.PendingIntent
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract as Docs
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as Col
import android.provider.OpenableColumns
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

internal class Recovery(private val c: Context, private val db: SQLiteDatabase) {
    private val cr=c.contentResolver
    private fun location(f: JSONObject)=Uri.parse(f.getString("uri"))
    private fun vault(id:Long)=File(c.noBackupFilesDir,"vault-$id.bin")
    fun item(id:Long) = db.row("SELECT * FROM recovery WHERE id=?",id)
    private fun reserve(f:JSONObject,state:String):Long {
        val uri=f.getString("uri")
        db.change("""INSERT INTO recovery(uri,path,parent,name,mime,bytes,tags,at,state)
            VALUES(?,?,?,?,?,?,?,?,?)""",uri,f.getString("path"),f.optional("parent"),f.getString("name"),
            f.getString("mime"),f.optional("bytes"),f.getString("tags"),System.currentTimeMillis(),state)
        return db.row("SELECT id FROM recovery WHERE uri=?",uri)!!.getLong("id")
    }
    private fun discard(id:Long) = db.change("DELETE FROM recovery WHERE id=?",id)
    private fun removeIndex(f:JSONObject) {
        db.change("DELETE FROM files WHERE path=?",f.getString("path"))
        db.execSQL("DELETE FROM similar WHERE a NOT IN (SELECT id FROM files) OR b NOT IN (SELECT id FROM files)")
    }
    private fun sha(uri:Uri) = cr.openInputStream(uri)!!.use { Fingerprints.sha(it) }

    // A durable entry and verified private copy must exist before requesting provider deletion.
    fun protectCopy(f:JSONObject) {
        val src=location(f)
        require(Protection.canChange(db,f))
        require(src.authority=="com.android.externalstorage.documents" && f.getString("mime")!=FileRules.DIR)
        val size=f.getLong("bytes")
        require(size>=0 && size < c.noBackupFilesDir.usableSpace-64L*1024*1024)
        val info=arrayOf(Docs.Document.COLUMN_DISPLAY_NAME,Docs.Document.COLUMN_SIZE,
            Docs.Document.COLUMN_LAST_MODIFIED,Docs.Document.COLUMN_FLAGS)
        require(cr.query(src,info,null,null,null)?.use {
            it.moveToFirst() && it.getString(0)==f.getString("name") && !it.isNull(1) && it.getLong(1)==size &&
                (f.isNull("modified") || it.getLong(2)==f.getLong("modified")) &&
                it.getInt(3) and Docs.Document.FLAG_SUPPORTS_DELETE != 0
        }==true)
        val id=reserve(f,"copying")
        val copy=vault(id)
        var ready=false
        try {
            require(copy.createNewFile())
            val hash=cr.openInputStream(src)!!.use { input ->
                FileOutputStream(copy).use { output ->
                    Fingerprints.sha(input,output).also { output.fd.sync() }
                }
            }
            check(copy.length()==size && copy.inputStream().use { Fingerprints.sha(it) }==hash)
            check(f.isNull("digest") || hash==f.getString("digest"))
            check(sha(src)==hash && Protection.canChange(db,f))
            db.change("UPDATE recovery SET state='vault',digest=? WHERE id=?",hash,id)
            ready=true
            check(Docs.deleteDocument(cr,src))
            db.atomic { removeIndex(f); db.event(f,"Seyfə köçürmə","Uğurlu") }
        } catch(e:Exception) {
            if(!ready && (!copy.exists() || copy.delete())) discard(id)
            throw e
        }
    }

    fun restoreCopy(f:JSONObject,dest:Uri) {
        require(f.getString("state")=="vault" && dest.scheme=="content")
        val id=f.getLong("id")
        val copy=vault(id)
        val digest=f.getString("digest")
        check(copy.inputStream().use { Fingerprints.sha(it) }==digest)
        // Only a new, empty document returned by ACTION_CREATE_DOCUMENT is accepted.
        val empty=cr.query(dest,arrayOf(OpenableColumns.SIZE),null,null,null)?.use {
            it.moveToFirst() && !it.isNull(0) && it.getLong(0)==0L
        }
        check(empty==true)
        cr.openOutputStream(dest,"w")!!.use { out -> copy.inputStream().use { Fingerprints.sha(it,out) } }
        check(sha(dest)==digest)
        db.atomic {
            db.change("UPDATE recovery SET state='restored' WHERE id=?",id)
            db.event(f,"Bərpa","Yoxlanıldı")
        }
    }

    fun purgeCopy(f:JSONObject) {
        require(f.getString("state") in setOf("vault","restored","copying") && Protection.canChange(db,f))
        val id=f.getLong("id")
        val file=vault(id)
        check(file.delete() || !file.exists())
        db.atomic { discard(id); db.event(f,"Seyfdən birdəfəlik silmə","Uğurlu") }
    }

    private data class MediaState(val trashed:Boolean,val expiry:Long?,val path:String,val bytes:Long?,val modified:Long?)
    private fun mediaState(uri:Uri):MediaState? {
        require(uri.authority==MediaStore.AUTHORITY)
        val args=Bundle().apply { putInt(MediaStore.QUERY_ARG_MATCH_TRASHED,MediaStore.MATCH_INCLUDE) }
        return requireNotNull(cr.query(uri,arrayOf(Col.IS_TRASHED,Col.DATE_EXPIRES,Col.RELATIVE_PATH,
            Col.DISPLAY_NAME,Col.SIZE,Col.DATE_MODIFIED),args,null)).use {
            if(!it.moveToFirst()) null else MediaState(it.getInt(0)==1,if(it.isNull(1)) null else it.getLong(1)*1000,
                "primary:"+it.getString(2)+it.getString(3),if(it.isNull(4)) null else it.getLong(4),
                if(it.isNull(5)) null else it.getLong(5)*1000)
        }
    }

    fun request(f:JSONObject,op:String):Pair<Long,PendingIntent> {
        val uri=location(f)
        val current=requireNotNull(mediaState(uri))
        if(op!="restore") require(Protection.canChange(db,f))
        require(current.trashed==(op!="trash"))
        if(op=="trash") {
            require(current.path==f.getString("path") && current.bytes==f.optional("bytes") &&
                current.modified==f.optional("modified"))
            if(!f.isNull("digest")) require(sha(uri)==f.getString("digest"))
        }
        val request=when(op) {
            "trash","restore" -> MediaStore.createTrashRequest(cr,listOf(uri),op=="trash")
            "purge" -> MediaStore.createDeleteRequest(cr,listOf(uri))
            else -> error("Unknown operation")
        }
        val id=if(op=="trash") reserve(f,"pending") else f.getLong("id")
        return id to request
    }

    fun result(id:Long,op:String,ok:Boolean):Boolean {
        val f=item(id) ?: return false
        if(!ok) {
            if(op=="trash") discard(id)
            db.event(f,op,"Ləğv edildi")
            return false
        }
        val current=mediaState(location(f))
        val success=when(op) {
            "trash" -> current?.trashed==true
            "restore" -> current?.trashed==false
            "purge" -> current==null
            else -> false
        }
        db.atomic {
            if(success) {
                if(op=="trash") {
                    db.change("UPDATE recovery SET state='media',expires=? WHERE id=?",current?.expiry,id)
                    removeIndex(f)
                } else discard(id)
            }
            db.event(f,op,if(success) "Təsdiqləndi" else "Nəticə təsdiqlənmədi")
        }
        return success
    }

    fun reconcile(id:Long) {
        val f=item(id) ?: return
        val state=f.getString("state")
        if(state!="pending" && state!="media") return
        val current=mediaState(location(f)) ?: error("Unavailable")
        if(current.trashed) {
            db.change("UPDATE recovery SET state='media',expires=? WHERE id=?",current.expiry,id)
            removeIndex(f)
        } else discard(id)
    }
}
