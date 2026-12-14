package az.temiz

internal object FileRules {
    const val DAY = 86400000L
    const val BIG = 100L * 1024 * 1024
    const val DIR = "vnd.android.document/directory"
    fun tags(path: String, size: Long?, changed: Long?, now: Long, empty: Boolean = false): String {
        val p = "/" + path.substringAfter(':').lowercase()
        val ext = p.substringAfterLast('.', "")
        val age = changed?.takeIf { it > 0 }?.let { now-it } ?: 0
        val groups = mutableListOf<String>()
        if (empty) groups.add("empty") else {
            if (size != null && size >= BIG) groups.add("large")
            if (age >= 30*DAY && ("/download/" in p || "/downloads/" in p)) groups.add("old")
            if (ext in setOf("tmp","temp","part","crdownload","log","bak")) groups.add("temp")
            if (ext == "apk") groups.add("apk")
            if (listOf("whatsapp","telegram","viber","signal","org.telegram.messenger","com.whatsapp")
                    .any { "/$it/" in p || "/$it " in p }) groups.add("chat")
        }
        return groups.joinToString(",",",",",")
    }
}
