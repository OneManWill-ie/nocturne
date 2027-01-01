@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.nocturne.player.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nocturne.player.ui.LocalAppearance
import kotlinx.coroutines.launch

/**
 * A popup that comes up over the screen: [header] says what it is about and
 * [body] is what can be done, ending it by calling what it is handed. It rises
 * from the bottom, or floats in the middle in the frosted look. To [watch] what
 * it changes, it always stays low, over a light shade.
 */
@Composable
fun PopupSheet(
    artPath: String?,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    watch: Boolean = false,
    body: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    if (!watch && LocalAppearance.current.menuLook == MenuLook.Frost) {
        FloatingCard(artPath, onDismiss, header, body)
    } else {
        Rising(artPath, onDismiss, header, watch, body)
    }
}

@Composable
private fun Rising(
    artPath: String?,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    watch: Boolean,
    body: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }
    val look = LocalAppearance.current.menuLook
    val fill = menuColours().sheet
    val tallest = if (watch) (LocalConfiguration.current.screenHeightDp * WATCHED).dp else Dp.Unspecified
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        // Nothing is blurred under a sheet, so a frosted one here is solid.
        containerColor = fill.copy(alpha = 1f),
        scrimColor = if (watch) Color.Black.copy(alpha = LIGHT) else BottomSheetDefaults.ScrimColor,
        shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
        // Drawn with the header instead, so the cover or its colour reaches the top.
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Box(Modifier.heightIn(max = tallest)) {
            if (look == MenuLook.Glass) GlassPicture(artPath, Modifier.matchParentSize())
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()) {
                HeaderBand(artPath) {
                    Grab()
                    header()
                }
                body(close)
                Box(Modifier.height(EndGap))
            }
        }
    }
}

@Composable
private fun ColumnScope.Grab() {
    Box(
        Modifier.align(Alignment.CenterHorizontally)
            .padding(vertical = GrabGap)
            .size(GrabWidth, GrabHeight)
            .clip(RoundedCornerShape(GrabHeight))
            .background(Color.White.copy(alpha = GRAB)),
    )
}

private val SheetCorner = 28.dp
private val EndGap = 12.dp
private val GrabGap = 12.dp
private val GrabWidth = 36.dp
private val GrabHeight = 4.dp
private const val GRAB = 0.35f
private const val WATCHED = 0.62f
private const val LIGHT = 0.2f
