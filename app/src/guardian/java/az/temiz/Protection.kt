package az.temiz

import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.util.Locale

internal object Protection {
    fun system(path:String):Boolean {
        val parts=path.substringAfter(':').replace('\\','/').lowercase(Locale.ROOT).split('/')
        return parts.any { it in setOf("..","android_secure",".android_secure",".thumbnails",".trash","lost.dir",
            "system","security","keystore","obb","data","backup","backups","vault","secrets","passwords") } ||
            ("android" in parts && "media" !in parts) ||
            parts.last().substringAfterLast('.') in setOf("key","pem","kdbx","p12","keystore","jks","gpg","pfx")
    }
    fun covered(path:String,rule:String,folder:Boolean) = path.equals(rule,true) ||
        (folder && path.startsWith(rule.trimEnd('/')+"/",true))
    fun blocked(db:SQLiteDatabase,path:String):Boolean {
        if(system(path)) return true
        db.rawQuery("SELECT path,folder FROM exclusions",null).use {
            while(it.moveToNext()) if(covered(path,it.getString(0),it.getInt(1)==1)) return true
        }
        return false
    }
    fun canChange(db:SQLiteDatabase,f:JSONObject) = f.optInt("original")==0 && f.getString("mime")!=FileRules.DIR &&
        !blocked(db,f.getString("path"))
    fun exclude(db:SQLiteDatabase,f:JSONObject,folder:Boolean) {
        val path=f.getString("path")
        val target=if(folder && f.getString("mime")!=FileRules.DIR) {
            require('/' in path)
            path.substringBeforeLast('/')
        } else path
        db.change("INSERT OR REPLACE INTO exclusions(path,folder) VALUES(?,?)",target,if(folder) 1 else 0)
        db.event(f,if(folder) "Qovluq qorundu" else "Fayl qorundu","Aktiv")
    }
    fun keep(db:SQLiteDatabase,f:JSONObject) = db.atomic {
        if(!f.isNull("digest")) db.change("UPDATE files SET original=0 WHERE digest=?",f.getString("digest"))
        db.change("UPDATE files SET original=1 WHERE id=?",f.getLong("id"))
        db.event(f,"Orijinal seçildi","Qorunur")
    }
}
