package dev.nocturne.player.update

import android.content.Context
import dev.nocturne.library.update.Release
import dev.nocturne.library.update.isNewer
import dev.nocturne.library.update.parseRelease

/** The choice about updates, and what has been found out about them. */
class UpdateStore(private val context: Context) {
    private val preferences = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    /** Whether new versions are looked for without being asked. */
    var enabled: Boolean
        get() = preferences.getBoolean("enabled", true)
        set(value) = preferences.edit().putBoolean("enabled", value).apply()

    /** The version "Not now" was said to, which isn't brought up again. */
    var skipped: String?
        get() = preferences.getString("skipped", null)
        set(value) = preferences.edit().putString("skipped", value).apply()

    /** The version a notification has already been put up for. */
    var told: String?
        get() = preferences.getString("told", null)
        set(value) = preferences.edit().putString("told", value).apply()

    /** The version being installed, so that it can be said once it is on. */
    var installing: String?
        get() = preferences.getString("installing", null)
        set(value) = preferences.edit().putString("installing", value).apply()

    var checkedAt: Long
        get() = preferences.getLong("checked_at", 0L)
        private set(value) = preferences.edit().putLong("checked_at", value).apply()

    /** Keeps GitHub's last answer about the newest release. */
    fun answered(
        text: String,
        now: Long,
    ) {
        preferences.edit().putString("latest", text).apply()
        checkedAt = now
    }

    /** The release found last time, if it is later than the one running. */
    fun available(): Release? {
        val release = preferences.getString("latest", null)?.let(::parseRelease) ?: return null
        return release.takeIf { isNewer(it.version, currentVersion(context)) }
    }
}

/** The version that is running, as 1.2.3. */
fun currentVersion(context: Context): String {
    val own = context.packageManager.getPackageInfo(context.packageName, 0)
    return own.versionName.orEmpty()
}
