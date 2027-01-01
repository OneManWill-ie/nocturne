package dev.nocturne.player.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import dev.nocturne.library.update.Release
import dev.nocturne.library.update.receive
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Fetching a release and giving it to Android's package installer. */
object Installer {
    private const val TIMEOUT_MS = 30_000
    private const val NAME = "nocturne.apk"

    /** Where downloads are put, emptied once one is installed. */
    fun folder(context: Context): File = File(context.cacheDir, "updates")

    /** The release's file, or null if what came wasn't it. */
    fun download(
        context: Context,
        release: Release,
        onProgress: (Float) -> Unit,
    ): File? {
        val file = File(folder(context).apply { mkdirs() }, NAME)
        val connection = URL(release.apkUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("The server answered ${connection.responseCode}")
            }
            val whole = connection.inputStream.use { receive(it, file, release, onProgress) }
            return file.takeIf { whole }
        } finally {
            connection.disconnect()
        }
    }

    /** Whether [file] is this app, and a later build of it. Android checks the signature itself. */
    fun isUpdate(
        context: Context,
        file: File,
    ): Boolean {
        val packages = context.packageManager
        val new = packages.getPackageArchiveInfo(file.path, 0) ?: return false
        val old = packages.getPackageInfo(context.packageName, 0)
        return new.packageName == context.packageName &&
            PackageInfoCompat.getLongVersionCode(new) > PackageInfoCompat.getLongVersionCode(old)
    }

    /** Whether Android has been told to let Nocturne install apps, which is asked for once. */
    fun allowed(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Starts the installation; what comes of it arrives at [UpdateReceiver]. */
    fun commit(
        context: Context,
        file: File,
    ) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite(NAME, 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val status = Intent(context, UpdateReceiver::class.java).setAction(UpdateReceiver.INSTALL_STATUS)
            // Android fills in what happened, so it must be able to change it.
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or mutable
            session.commit(PendingIntent.getBroadcast(context, id, status, flags).intentSender)
        }
    }
}
