package dev.nocturne.player.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.nocturne.player.art.LocalCover

/**
 * A question, or a small form, in the middle of the screen: [content] under
 * [title], then [answers] as buttons, the last of them the main one.
 */
@Composable
fun PopupDialog(
    title: String,
    onDismiss: () -> Unit,
    answers: List<PopAnswer>,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val header: @Composable () -> Unit = { PopupTitle(title, icon = icon) }
    FloatingCard(LocalCover.current, onDismiss, header) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Side, Gap),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) { content() }
        }
        PopupButtons(answers)
    }
}

private val Side = 20.dp
private val Gap = 8.dp
