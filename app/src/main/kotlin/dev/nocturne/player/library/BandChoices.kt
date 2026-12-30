package dev.nocturne.player.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.BandInfo

/** What the user wants of the BANDMEMBERS tags; all off until asked for. */
data class BandSettings(
    val on: Boolean = false,
    val otherActivity: Boolean = false,
    val asArtists: Boolean = false,
    val memberList: Boolean = false,
    val labels: Boolean = false,
    /** Which members the list under the logo shows. */
    val current: Boolean = true,
    val former: Boolean = false,
) {
    // Each part counts only while the whole thing is on.
    val showsActivity: Boolean get() = on && otherActivity
    val showsAsArtists: Boolean get() = on && asArtists
    val showsList: Boolean get() = on && memberList
    val showsLabels: Boolean get() = on && labels

    /** What the catalogue is to work out. */
    fun info(): BandInfo? = if (on) BandInfo(membersAsArtists = asArtists) else null
}

object BandChoices {
    var settings by mutableStateOf(BandSettings())
        private set

    fun load(context: Context) {
        val kept = preferences(context)
        val usual = BandSettings()
        settings =
            BandSettings(
                on = kept.getBoolean(ON, usual.on),
                otherActivity = kept.getBoolean(ACTIVITY, usual.otherActivity),
                asArtists = kept.getBoolean(ARTISTS, usual.asArtists),
                memberList = kept.getBoolean(LIST, usual.memberList),
                labels = kept.getBoolean(LABELS, usual.labels),
                current = kept.getBoolean(CURRENT, usual.current),
                former = kept.getBoolean(FORMER, usual.former),
            )
    }

    fun set(
        context: Context,
        value: BandSettings,
    ) {
        preferences(context)
            .edit()
            .putBoolean(ON, value.on)
            .putBoolean(ACTIVITY, value.otherActivity)
            .putBoolean(ARTISTS, value.asArtists)
            .putBoolean(LIST, value.memberList)
            .putBoolean(LABELS, value.labels)
            .putBoolean(CURRENT, value.current)
            .putBoolean(FORMER, value.former)
            .apply()
        settings = value
    }

    private fun preferences(context: Context) = context.getSharedPreferences("bands", Context.MODE_PRIVATE)

    private const val ON = "on"
    private const val ACTIVITY = "other_activity"
    private const val ARTISTS = "as_artists"
    private const val LIST = "member_list"
    private const val LABELS = "labels"
    private const val CURRENT = "list_current"
    private const val FORMER = "list_former"
}
