package az.temiz

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal object CacheQueue {
    fun entries(c:Context)=JSONArray(c.prefs.getString("cacheQueue","[]"))
    private fun save(c:Context,list:JSONArray) { c.prefs.edit().putString("cacheQueue",list.toString()).apply() }
    fun select(c:Context,list:JSONArray) {
        require(list.length()<=40)
        val safe=(0 until list.length()).map { list.getString(it) }.distinct().filter { Optimizer.canManage(c,it) }
        save(c,JSONArray(safe))
    }
    fun finish(c:Context,pkg:String,completed:Boolean) {
        val list=entries(c)
        if(list.optString(0)!=pkg) return
        val before=c.prefs.getLong("queueBefore",-1)
        val after=Optimizer.cache(c,pkg)
        Optimizer.record(c,JSONObject().put("kind",if(completed) "Sistem ayarları" else "Ləğv edildi")
            .put("pkg",pkg).field("cacheBefore",before.takeIf { it>=0 }).field("cacheAfter",after))
        if(completed) list.remove(0) else while(list.length()>0)list.remove(0)
        save(c,list)
        c.prefs.edit().remove("queueBefore").remove("openedPkg").apply()
    }
}
