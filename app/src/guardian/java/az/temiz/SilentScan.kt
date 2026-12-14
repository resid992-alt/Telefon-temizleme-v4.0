package az.temiz

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import androidx.work.*
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal object Plan {
    private const val NAME = "guardian.periodic"
    fun configure(c: Context, minutes: Long, enabled: Boolean, charging: Boolean): Operation {
        require(minutes in 15..43200)
        val wm = WorkManager.getInstance(c)
        c.prefs.edit().putBoolean("scheduled",enabled).putLong("minutes",minutes)
            .putBoolean("charging",charging).apply()
        if (!enabled) {
            return wm.cancelUniqueWork(NAME)
        }
        val constraints = Constraints.Builder().setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true).setRequiresCharging(charging).build()
        val request = PeriodicWorkRequestBuilder<SilentScan>(minutes, TimeUnit.MINUTES)
            .setConstraints(constraints).setInitialDelay(minutes,TimeUnit.MINUTES).build()
        return wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

class SilentScan(c: Context, p: WorkerParameters) : Worker(c,p) {
    override fun doWork(): Result {
        val c = applicationContext
        if (!c.prefs.getBoolean("scheduled",false)) return Result.success()
        val sample = Monitor.read(c)
        if (!ScanEngine.busy.get() && !c.prefs.getBoolean("paused",false) &&
            sample.optInt("thermal",0) < 3) {
            ScanEngine.run(c, false) { isStopped || !c.prefs.getBoolean("scheduled",false) }
        }
        return Result.success()
    }
}

internal object ScanEngine {
    val busy = AtomicBoolean()
    private val abort = AtomicBoolean()

    fun pause(c: Context) {
        c.prefs.edit().putBoolean("paused",true).apply()
        abort.set(true)
    }

    fun run(c: Context, manual: Boolean, stopped: () -> Boolean = { false }) {
        if (!busy.compareAndSet(false,true)) return
        try {
            val db = Store.db(c)
            abort.set(false)
            if (manual) c.prefs.edit().putBoolean("paused",false).apply()
            if (c.prefs.getBoolean("paused",false)) return
            val begin = SystemClock.elapsedRealtime()
            val am = c.getSystemService(ActivityManager::class.java)
            val memory = ActivityManager.MemoryInfo()
            val scan = Catalogue(c,db)
            val run = scan.start()
            val limit = if (am.isLowRamDevice) 400 else 1500
            var count = 0
            var state = "limit"
            fun stop() = abort.get() || stopped() || SystemClock.elapsedRealtime()-begin >= 75000
            while (!stop() && count < limit) {
                am.getMemoryInfo(memory)
                if (memory.lowMemory) { state="memory"; break }
                val n = scan.step(run,::stop)
                if (n < 0) { state="done"; break }
                count += maxOf(n,1)
            }
            if (abort.get() || stopped()) state="paused"
            if (state != "done") db.change("UPDATE runs SET state=? WHERE id=? AND ended IS NULL",state,run)
        } catch (_: Exception) {
            runCatching { Store.db(c).execSQL("UPDATE runs SET state='error' WHERE ended IS NULL") }
        } finally { busy.set(false) }
    }
}
