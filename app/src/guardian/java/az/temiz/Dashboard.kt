package az.temiz

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject

internal object Dashboard {
    private val groups=listOf("large","old","temp","apk","chat","empty")
    private const val EXACT="""SELECT digest,COUNT(*) n,MAX(bytes) size FROM files
        WHERE run=? AND digest IS NOT NULL AND evaluated=1 GROUP BY digest HAVING COUNT(*)>1"""

    fun read(c:Context,db:SQLiteDatabase,page:String,filter:String,offset:Int):JSONObject {
        val prefs=c.prefs
        val busy=ScanEngine.busy.get()
        val last=db.latest()
        val sameScope=last!=null && last.getString("scope")==Access.scope(c)
        val run=if(sameScope) last!!.getLong("id") else -1L
        val data=JSONObject().put("page",page).put("theme",prefs.getString("theme","dark"))
            .put("busy",busy).put("stale",last!=null && !sameScope).put("access",Access.describe(c))
            .put("paused",prefs.getBoolean("paused",false)).field("scan",last?.apply { remove("scope") })
            .put("stats",db.row("""SELECT COUNT(*) n,SUM(bytes) bytes,
                SUM(CASE WHEN evaluated=1 THEN 1 ELSE 0 END) hashed FROM files WHERE run=?""",run))
        if(!busy && last?.optString("state")=="running") last.put("state","paused")
        data.put("notice",Status.choice(c)).put("canNotify",Status.allowed(c))
            .put("stage",prefs.getString("stage","Gözləmədə")).put("next",prefs.getLong("next",0L))
            .put("onlyLow",prefs.getBoolean("onlyLow",false)).put("autoOwn",prefs.getBoolean("autoOwn",false))
            .put("enabled",prefs.getBoolean("scheduled",false))
            .put("operations",JSONArray(prefs.getString("optimizations","[]")))
        if(page=="ram" || page=="cache") data.put("center",Optimizer.list(c,page,filter,offset))
        if(page in listOf("home","monitor","plan","cache","ram")) {
            val sample=Monitor.read(c)
            data.put("sample",sample)

            if(page=="home") {
                val history=sample.getJSONArray("history")
                val lows=(maxOf(0,history.length()-3) until history.length()).map {
                    val m=history.getJSONObject(it)
                    !m.isNull("available") && !m.isNull("ram") && m.getLong("available")<m.getLong("ram")/10
                }
                val old=db.row("SELECT COUNT(*) n FROM files WHERE run=? AND bytes>=? AND modified BETWEEN 1 AND ?",
                    run,FileRules.BIG,System.currentTimeMillis()-90*FileRules.DAY)!!.getLong("n")
                val previous=db.queryRows("SELECT ended,free FROM runs WHERE state='done' AND free IS NOT NULL ORDER BY id DESC LIMIT 2")
                val growth=if(previous.length()==2) {
                    val a=previous.getJSONObject(0)
                    val b=previous.getJSONObject(1)
                    if(a.getLong("ended")-b.getLong("ended") in 1..FileRules.DAY) b.getLong("free")-a.getLong("free") else null
                } else null
                val copies=duplicateBytes(db,run)
                val advice=Rules.evaluate(sample.optional("free") as? Long,sample.optional("disk") as? Long,
                    sample.optional("temp") as? Double,lows,old,copies,growth)
                data.put("advice",JSONArray(advice.map { JSONObject().put("code",it.code).put("why",it.why)
                    .put("benefit",it.benefit).put("risk",it.risk) })).put("copies",copies)
            }
        }

        when(page) {
            "plan" -> data.put("minutes",prefs.getLong("minutes",1440)).put("enabled",prefs.getBoolean("scheduled",false))
                .put("charging",prefs.getBoolean("charging",false))
                .put("runs",db.queryRows("SELECT started,state,seen,errors FROM runs ORDER BY id DESC LIMIT 15"))
            "safe","settings" -> data.put("excluded",db.queryRows("SELECT * FROM exclusions ORDER BY path"))
                .put("grants",JSONArray(Access.roots(c).map { it.toString() }))
            "recover" -> {
                data.put("items",db.queryRows("SELECT * FROM recovery ORDER BY id DESC LIMIT 21 OFFSET ?",offset))
                data.put("events",db.queryRows("SELECT * FROM events ORDER BY id DESC LIMIT 21 OFFSET ?",offset))
            }
            "clean","deep","dup" -> {
                val totals=JSONObject()
                for(tag in groups) totals.put(tag,db.row("SELECT COUNT(*) n,SUM(bytes) bytes FROM files WHERE run=? AND tags LIKE ?",run,"%,$tag,%"))
                data.put("totals",totals).put("copies",duplicateBytes(db,run))
                val rows=when {
                    page=="dup" && filter=="similar" -> {
                        val pairs=db.queryRows("""SELECT a,b,distance FROM similar JOIN files ON files.id=similar.b
                            WHERE files.run=? ORDER BY b LIMIT 11 OFFSET ?""",run,offset/2)
                        val out=JSONArray()
                        for(i in 0 until pairs.length()) {
                            val pair=pairs.getJSONObject(i)
                            for(k in listOf("a","b")) {
                                db.row("SELECT * FROM files WHERE id=?",pair.getLong(k))?.let {
                                    out.put(it.put("distance",pair.getInt("distance")))
                                }
                            }
                        }
                        out
                    }
                    page=="dup" -> db.queryRows("""SELECT f.* FROM files f JOIN ($EXACT) g ON f.digest=g.digest
                        WHERE f.run=? AND f.evaluated=1 ORDER BY g.size DESC,f.digest,f.original DESC,f.id LIMIT 21 OFFSET ?""",run,run,offset)
                    filter in groups -> db.queryRows("SELECT * FROM files WHERE run=? AND tags LIKE ? ORDER BY bytes DESC,id LIMIT 21 OFFSET ?",run,"%,$filter,%",offset)
                    else -> db.queryRows("SELECT * FROM files WHERE run=? ORDER BY bytes DESC,id LIMIT 21 OFFSET ?",run,offset)
                }
                for(i in 0 until rows.length()) {
                    val f=rows.getJSONObject(i)
                    val authority=Uri.parse(f.getString("uri")).authority
                    f.put("blocked",Protection.blocked(db,f.getString("path")))
                        .put("media",authority==MediaStore.AUTHORITY)
                        .put("canTrash",Protection.canChange(db,f) && (authority==MediaStore.AUTHORITY ||
                            (authority=="com.android.externalstorage.documents" && !f.isNull("bytes"))))
                }
                data.put("items",rows)
            }
        }
        return data
    }
    private fun duplicateBytes(db:SQLiteDatabase,run:Long) =
        db.row("SELECT COALESCE(SUM((n-1)*size),0) n FROM ($EXACT)",run)!!.getLong("n")
}
