package az.temiz

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Size
import java.util.concurrent.CancellationException

internal object Duplicates {
    fun thumbnail(c:Context,uri:Uri,side:Int): Bitmap {
        val cr=c.contentResolver
        return try { cr.loadThumbnail(uri,Size(side,side),null) } catch (_: Exception) {
            val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it,null,options) }
            require(options.outWidth>0 && options.outHeight>0)
            while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>side*2) options.inSampleSize*=2
            options.inJustDecodeBounds=false
            cr.openInputStream(uri)!!.use { requireNotNull(BitmapFactory.decodeStream(it,null,options)) }
        }
    }
    private fun visual(c:Context,uri:Uri):Long {
        val source=thumbnail(c,uri,96)
        val tiny=Bitmap.createScaledBitmap(source,9,8,true)
        val pixels=IntArray(72)
        tiny.getPixels(pixels,0,9,0,0,9,8)
        if (source!==tiny) source.recycle()
        tiny.recycle()
        return Fingerprints.dHash(pixels)
    }

    fun evaluate(c:Context,db:SQLiteDatabase,run:Long,stop:()->Boolean):Boolean {
        val f=db.row("""SELECT id,uri,mime,bytes,digest,visual FROM files
            WHERE run=? AND evaluated=0 ORDER BY id LIMIT 1""",run) ?: return false
        val id=f.getLong("id")
        val uri=Uri.parse(f.getString("uri"))
        val size=f.optLong("bytes",-1)
        var digest=f.optional("digest") as? String
        var hash=if(f.isNull("visual")) null else f.getLong("visual")
        var incomplete=false
        if(size>0 && digest==null && db.row("SELECT 1 FROM files WHERE run=? AND bytes=? AND id<>? LIMIT 1",run,size,id)!=null) {
            try {
                digest=c.contentResolver.openInputStream(uri)!!.use { Fingerprints.sha(it,null,stop) }
            } catch (_: CancellationException) { return true }
              catch (_: Exception) { incomplete=true }
        }
        if(hash==null && f.getString("mime").startsWith("image/")) {
            try { hash=visual(c,uri) } catch (_: Exception) { incomplete=true }
        }
        val value=hash
        db.atomic {
            db.change("UPDATE files SET evaluated=1,digest=?,visual=? WHERE id=?",digest,value,id)
            if(value!=null) {
                val bands=Fingerprints.bands(value)
                val clause=bands.mapIndexed { i,n -> "(band=$i AND value=$n)" }.joinToString(" OR ")
                val rows=db.queryRows("""SELECT id,visual,digest FROM files WHERE id IN
                    (SELECT DISTINCT file FROM bands WHERE $clause LIMIT 513) LIMIT 513""")
                if (rows.length()>512) incomplete=true
                for(i in 0 until minOf(rows.length(),512)) {
                    val other=rows.getJSONObject(i)
                    if(digest!=null && other.optString("digest")==digest) continue
                    val distance=Fingerprints.distance(value,other.getLong("visual"))
                    if(distance<=4) {
                        db.change("INSERT INTO similar VALUES(?,?,?)",other.getLong("id"),id,distance)
                        break // One representative pair per new image bounds space for flat colours.
                    }
                }
                bands.forEachIndexed { i,n -> db.change("INSERT INTO bands VALUES(?,?,?)",id,i,n) }
            }
            if(incomplete) db.change("UPDATE runs SET errors=errors+1 WHERE id=?",run)
        }
        return true
    }
}
