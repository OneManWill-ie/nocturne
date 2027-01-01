package dev.nocturne.player.ui.menu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import dev.nocturne.player.ui.LocalAppearance

/**
 * A popup along the foot of the screen with a list of its own, which [content]
 * gives the weight to. It is drawn in the app's own window, not a dialog's: on
 * Android 16 a dialog's ran off the foot of the screen.
 */
@Composable
fun PopupPanel(
    artPath: String?,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = LocalAppearance.current.menuLook
    val tallest = (LocalConfiguration.current.screenHeightDp * SHARE).dp
    val outside = remember { MutableInteractionSource() }
    val inside = remember { MutableInteractionSource() }
    val frosted = look == MenuLook.Frost
    if (frosted) BlursBehind()
    BackHandler(onBack = onDismiss)
    val dim = if (frosted && canBlur && LocalBlurs.current) 0f else DIM
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = dim))
            .clickable(outside, indication = null, onClick = onDismiss)
            .safeDrawingPadding()
            .padding(Margin),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val shape = RoundedCornerShape(Corner)
        Box(
            Modifier.widthIn(max = Widest).fillMaxWidth().heightIn(max = tallest)
                .clip(shape)
                .background(popupFill())
                .border(1.dp, Color.White.copy(alpha = EDGE), shape)
                // Taps on the card's bare parts stay on it.
                .clickable(inside, indication = null) {},
        ) {
            if (look == MenuLook.Glass) GlassPicture(artPath, Modifier.matchParentSize())
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Column {
                    HeaderBand(artPath) { header() }
                    content()
                }
            }
        }
    }
}

private val Margin = 8.dp
private val Corner = 28.dp
private val Widest = 560.dp
private const val SHARE = 0.75f
private const val DIM = 0.6f
private const val EDGE = 0.14f
