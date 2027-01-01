package dev.nocturne.player.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import dev.nocturne.playback.log.EventLog

/** "Not now" from the notification, and what Android has to say about an installation. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            NOT_NOW -> intent.getStringExtra(VERSION)?.let { Updates.notNow(context, it) }
            INSTALL_STATUS -> installStatus(intent)
            Intent.ACTION_MY_PACKAGE_REPLACED -> replaced(context)
        }
    }

    private fun installStatus(intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> asking(intent)?.let(Updates::confirm)
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updates.notInstalled(null)
            else -> {
                val said = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                EventLog.note("Update not installed: $status $said")
                Updates.notInstalled(problemWith(status))
            }
        }
    }

    private fun asking(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }

    private fun problemWith(status: Int): String =
        when (status) {
            PackageInstaller.STATUS_FAILURE_STORAGE -> "There isn't enough room to install it."
            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                "This copy of Nocturne was signed differently, so Android won't install the new one over it."
            else -> "Android didn't install it."
        }

    /** The new version is on: say so, as Android leaves the app closed. */
    private fun replaced(context: Context) {
        Installer.folder(context).deleteRecursively()
        val store = UpdateStore(context)
        if (store.installing == currentVersion(context)) UpdateNotices.installed(context, currentVersion(context))
        store.installing = null
        UpdateJob.schedule(context)
    }

    companion object {
        const val NOT_NOW = "dev.nocturne.player.update.NOT_NOW"
        const val INSTALL_STATUS = "dev.nocturne.player.update.INSTALL_STATUS"
        const val VERSION = "version"
    }
}
