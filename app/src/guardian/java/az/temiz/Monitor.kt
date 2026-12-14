package az.temiz

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.*
import android.os.Process
import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.field(name: String, value: Any?) = put(name, value ?: JSONObject.NULL)
internal val Context.prefs get() = getSharedPreferences("guardian5", Context.MODE_PRIVATE)

internal object Monitor {
    private var previousCpu: Pair<Long, Long>? = null

    private fun processLoad(): Double? {
        val at = SystemClock.elapsedRealtime()
        val ticks = Process.getElapsedCpuTime()
        val old = previousCpu
        if (old != null && at - old.first < 1000) return null
        previousCpu = at to ticks
        if (old == null || ticks < old.second) return null
        // CPU time for this process only, normalised to a single logical core.
        return (ticks - old.second) * 100.0 / (at - old.first)
    }
    fun usage(c: Context) = runCatching {
        c.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun apps(c: Context): JSONArray {
        val result = JSONArray()
        val pm = c.packageManager
        val stats = c.getSystemService(StorageStatsManager::class.java)
        val all = usage(c)
        val packages = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.applicationInfo }.distinctBy { it.packageName }
        for (a in packages) {
            if (!all && a.packageName != c.packageName) continue
            val sizes = runCatching {
                stats.queryStatsForPackage(a.storageUuid, a.packageName, Process.myUserHandle())
            }.getOrNull()
            result.put(JSONObject().put("name", a.loadLabel(pm).toString()).put("pkg", a.packageName)
                .field("total", sizes?.let { it.appBytes + it.dataBytes }).field("cache", sizes?.cacheBytes)
                .put("system", a.flags and ApplicationInfo.FLAG_SYSTEM != 0))
        }
        return result
    }

    private fun network(c: Context): String? = runCatching {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val net = cm.activeNetwork ?: return@runCatching "Bağlantı yoxdur"
        val caps = cm.getNetworkCapabilities(net) ?: return@runCatching null
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobil"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Digər şəbəkə"
        } + if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) " · internet var" else " · internet təsdiqlənməyib"
    }.getOrNull()

    @Synchronized fun read(c: Context, record: Boolean = true): JSONObject {
        val now = System.currentTimeMillis()
        val ram = runCatching {
            ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
                .takeIf { it.totalMem > 0 && it.availMem in 0..it.totalMem }
        }.getOrNull()
        val disk = runCatching { StatFs(Environment.getDataDirectory().path).takeIf { it.totalBytes > 0 } }.getOrNull()
        val b = runCatching { c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        fun value(key: String) = b?.takeIf { it.hasExtra(key) }?.getIntExtra(key, -1)
        val level = value(BatteryManager.EXTRA_LEVEL)
        val scale = value(BatteryManager.EXTRA_SCALE)
        val charge = when (value(BatteryManager.EXTRA_STATUS)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Şarj olunur"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Batareyadan işləyir"
            BatteryManager.BATTERY_STATUS_FULL -> "Tam dolub"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Şarj olunmur"
            else -> null
        }
        val thermal = runCatching { c.getSystemService(PowerManager::class.java).currentThermalStatus }.getOrNull()
        val cpuTemp = runCatching {
            c.getSystemService(HardwarePropertiesManager::class.java).getDeviceTemperatures(
                HardwarePropertiesManager.DEVICE_TEMPERATURE_CPU, HardwarePropertiesManager.TEMPERATURE_CURRENT)
                .filter { it.isFinite() && it != HardwarePropertiesManager.UNDEFINED_TEMPERATURE }.maxOrNull()
        }.getOrNull()
        val sample = JSONObject().put("time", now)
            .field("ram", ram?.totalMem).field("available", ram?.availMem)
            .field("disk", disk?.totalBytes).field("free", disk?.availableBytes)
            .field("battery", if (scale != null && scale > 0 && level != null && level in 0..scale) level * 100 / scale else null)
            .field("charge", charge).field("temp", value(BatteryManager.EXTRA_TEMPERATURE)?.div(10.0))
            .field("thermal", thermal).field("cores", Runtime.getRuntime().availableProcessors().takeIf { it > 0 })
            .field("cpuTemp", cpuTemp).field("cpuLoad", if (record) processLoad() else null)
        val history = runCatching { JSONArray(c.prefs.getString("samples","[]")) }.getOrDefault(JSONArray())
        if (record && (history.length() == 0 || now - history.getJSONObject(history.length()-1).getLong("time") >= 60_000)) {
            while (history.length() >= 168) history.remove(0)
            history.put(JSONObject(sample.toString()))
            c.prefs.edit().putString("samples", history.toString()).apply()
        }
        return sample.field("network", network(c)).put("usage", usage(c)).put("history", history)
    }
}
