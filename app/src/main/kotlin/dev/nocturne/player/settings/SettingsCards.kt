package dev.nocturne.player.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.nocturne.player.ui.Glyphs

/** A headed block of rows. */
@Composable
fun SettingsCard(
    heading: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (heading.isNotEmpty()) {
        Text(
            heading.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = HeadingSide, top = HeadingTop, bottom = HeadingGap),
        )
    }
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = CardSide)
                .clip(RoundedCornerShape(CardCorner))
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = CARD_FILL))
                .padding(vertical = CardPad),
        content = content,
    )
}

/** A line between two rows of a card. */
@Composable
fun SettingDivider() {
    HorizontalDivider(Modifier.padding(horizontal = SettingSide), color = Color.White.copy(alpha = LINE))
}

/** The name over a setting's own choices. */
@Composable
fun SettingHeading(title: String) {
    Text(title, Modifier.padding(SettingSide, ChoiceGap), style = MaterialTheme.typography.bodyLarge)
}

/** A row that leads somewhere or does something: [value] says how it stands. */
@Composable
fun SettingLink(
    title: String,
    detail: String = "",
    value: String = "",
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .alpha(if (enabled) 1f else GREYED)
                .padding(SettingSide, LinkGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RadioGap),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) SettingNote(detail)
        }
        if (value.isNotEmpty()) SettingNote(value, Modifier.widthIn(max = ValueWidth))
        // The back arrow's glyph, turned to point onwards.
        Icon(
            Glyphs.Down,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ChevronSize).rotate(ONWARDS),
        )
    }
}

/** A few short choices side by side, the chosen one filled. */
@Composable
fun <T> SettingPick(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(SettingSide, ChoiceGap)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Row(
            Modifier.fillMaxWidth()
                .padding(top = ChoiceGap)
                .clip(RoundedCornerShape(PickCorner))
                .background(Color.Black.copy(alpha = TROUGH))
                .padding(CardPad),
        ) {
            for ((option, name) in options) {
                val chosen = option == selected
                val scheme = MaterialTheme.colorScheme
                Text(
                    name,
                    modifier =
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(PickCorner))
                            .background(if (chosen) scheme.primary else Color.Transparent)
                            .selectable(chosen, role = Role.RadioButton) { onSelect(option) }
                            .padding(vertical = ChoiceGap),
                    color = if (chosen) scheme.onPrimary else scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private val HeadingSide = 28.dp
private val HeadingTop = 16.dp
private val HeadingGap = 6.dp
private val CardSide = 12.dp
private val CardCorner = 18.dp
private val CardPad = 4.dp
internal val LinkGap = 10.dp
private val ValueWidth = 130.dp
private val ChevronSize = 18.dp
private val PickCorner = 10.dp
private const val ONWARDS = -90f
private const val CARD_FILL = 0.85f
private const val LINE = 0.08f
private const val TROUGH = 0.35f
