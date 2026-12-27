package dev.nocturne.player.files

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Permission to change files in the library: saving ratings into music files
 * and editing playlist files both need it. Reading music does not, but on
 * Android 11+ .elrc files are hidden without it (.lrc files are not).
 */
object FileAccess {
    fun canWrite(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val state = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            state == PackageManager.PERMISSION_GRANTED
        }

    /** The system screen where "All files access" is switched on (Android 11+). */
    fun settingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.fromParts("package", context.packageName, null),
        )
}
