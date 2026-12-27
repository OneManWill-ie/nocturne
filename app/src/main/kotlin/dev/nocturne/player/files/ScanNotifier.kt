package dev.nocturne.player.files

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.nocturne.library.scan.ScanStatus
import dev.nocturne.player.R

/** The same news as the strip on screen, for when the app is out of sight. */
class ScanNotifier(private val context: Context) {
    val allowed: Boolean
        get() =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    // Checked by [allowed], which lint can't follow.
    @SuppressLint("MissingPermission")
    fun show(status: ScanStatus) {
        if (!allowed) return
        NotificationManagerCompat.from(context).notify(ID, notification(status))
    }

    fun notification(status: ScanStatus): Notification {
        val manager = NotificationManagerCompat.from(context)
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
        manager.createNotificationChannel(channel.setName("Library scans").build())
        val log = status.log.joinToString("\n")
        val builder =
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle(if (status.running) "Scanning library" else "Library scan finished")
                .setStyle(NotificationCompat.BigTextStyle().bigText(log))
                .setOnlyAlertOnce(true)
                .setOngoing(status.running)
                .setContentIntent(opening())
        if (status.running) {
            builder.setContentText("${status.done} of ${status.total}")
            builder.setProgress(status.total, status.done, status.total == 0)
        } else {
            builder.setContentText(status.log.last())
        }
        return builder.build()
    }

    /** Back to the app as it was left. A request code of its own keeps it apart from the player's. */
    private fun opening(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        // As a launcher would, so the app comes forward just as it was left.
        intent.setPackage(null)
        return PendingIntent.getActivity(context, OPEN_REQUEST, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        const val ID = 7001
        private const val CHANNEL = "scan"
        private const val OPEN_REQUEST = 1
    }
}
