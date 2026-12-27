package dev.nocturne.player

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.nocturne.library.scan.ScanStatus
import dev.nocturne.player.files.ScanNotifier
import dev.nocturne.player.files.Scans
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps a scan the user asked for going once the app is out of sight: without
 * it Android may freeze or close the app, leaving part of the library unread.
 * The scan itself is [Scans]'.
 */
class ScanService : Service() {
    private val scope = MainScope()
    private var awake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val notifier = ScanNotifier(this)
        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        val first = notifier.notification(Scans.status ?: ScanStatus(""))
        ServiceCompat.startForeground(this, ScanNotifier.ID, first, type)
        stayAwake()
        scope.launch {
            Scans.asked?.join()
            // The strip may have been put away already; its notification goes too then.
            val end = Scans.status
            val keep = if (end == null) ServiceCompat.STOP_FOREGROUND_REMOVE else ServiceCompat.STOP_FOREGROUND_DETACH
            ServiceCompat.stopForeground(this@ScanService, keep)
            end?.let(notifier::show)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    // Android 15 limits how long this kind of service may run.
    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) = stopSelf()

    override fun onDestroy() {
        scope.cancel()
        awake?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun stayAwake() {
        if (awake != null) return
        val power = getSystemService(PowerManager::class.java)
        awake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nocturne:scan").apply { acquire(AWAKE_MS) }
    }

    companion object {
        fun start(context: Context) {
            // Refused if the app isn't in front; the scan runs all the same.
            runCatching { ContextCompat.startForegroundService(context, Intent(context, ScanService::class.java)) }
        }

        private const val AWAKE_MS = 3_600_000L
    }
}
