package dev.nocturne.player.artists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.Band
import dev.nocturne.library.browse.Member
import dev.nocturne.library.browse.lastLineUp
import dev.nocturne.player.library.BandSettings
import dev.nocturne.player.ui.Glyphs

/** The group's members under its logo, folded away until asked for. */
@Composable
fun MembersList(
    band: Band,
    settings: BandSettings,
    rows: BandRows,
) {
    val playing = band.members.filter { it.isCurrent }
    // A band that has stopped shows who it ended with instead.
    val lead = if (settings.current) playing.ifEmpty { lastLineUp(band) } else emptyList()
    val former = if (settings.former) band.members.filterNot { it.isCurrent || it in lead } else emptyList()
    if (lead.isEmpty() && former.isEmpty()) return
    var open by rememberSaveable(band.key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(Side, Gap),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Members", style = MaterialTheme.typography.titleSmall)
            Icon(if (open) Glyphs.Up else Glyphs.Down, contentDescription = if (open) "Hide" else "Show")
        }
        if (open) {
            Group(if (playing.isEmpty()) "Last line-up:" else "Current members:", lead, rows)
            Group("Former members:", former, rows)
        }
    }
}

@Composable
private fun Group(
    title: String,
    members: List<Member>,
    rows: BandRows,
) {
    if (members.isEmpty()) return
    Text(
        title,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(Side, Gap),
    )
    for (member in members) {
        Row(
            Modifier.fillMaxWidth().padding(Side, Line),
            horizontalArrangement = Arrangement.spacedBy(Side),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MemberName(member.name, rows)
            Text(
                instruments(member),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** What they play now, or played if they have left. */
private fun instruments(member: Member): String {
    val now = member.roles.filter { line -> line.stints.any { it.to == 0 } }
    return now.ifEmpty { member.roles }.mapNotNull { it.instrument }.distinct().joinToString(", ")
}

private val Side = 16.dp
private val Gap = 6.dp
private val Line = 3.dp
