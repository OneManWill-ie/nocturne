package dev.nocturne.player.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.player.library.BandChoices

/** What is made of the BANDMEMBERS tag. */
@Composable
fun BandsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = BandChoices.settings
    val note = Modifier.padding(SettingSide, 0.dp)
    SettingsColumn("Band members", onBack) {
        SettingSwitch("Band member info", settings.on) { BandChoices.set(context, settings.copy(on = it)) }
        SettingNote(
            "Read from a BANDMEMBERS tag on a group's songs, one line to a person: Name|instrument|years, " +
                "as in \"Jane Doe|drums|2014–2018, 2020–present\".",
            note,
        )
        SettingSwitch("Members' other activity", settings.otherActivity, settings.on) {
            BandChoices.set(context, settings.copy(otherActivity = it))
        }
        SettingNote("What else they've done, at the bottom of artist and album pages.", note)
        SettingSwitch("Show members as artists", settings.asArtists, settings.on) {
            BandChoices.set(context, settings.copy(asArtists = it))
        }
        SettingNote("Everyone named is in the Artists tab, with the group's songs from their time in it.", note)
        SettingSwitch("Members list under the logo", settings.memberList, settings.on) {
            BandChoices.set(context, settings.copy(memberList = it))
        }
        SettingNote("On a group's page. Its three dots choose current and former members.", note)
        SettingSwitch("\"(of Band)\" labels for featured musicians", settings.labels, settings.on) {
            BandChoices.set(context, settings.copy(labels = it))
        }
        SettingNote("Under songs on album pages.", note)
    }
}
