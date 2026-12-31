@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.nocturne.player.ui.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import dev.nocturne.player.art.loadCoverColour
import dev.nocturne.player.art.rememberBackdrop
import dev.nocturne.player.ui.LocalAppearance
import kotlinx.coroutines.launch

/**
 * A menu that comes up over the screen: [header] says what it is about and [body]
 * is what can be done, ending the menu by calling what it is handed. It rises
 * from the bottom, or floats in the middle in the frosted look.
 */
@Composable
fun PopupSheet(
    artPath: String?,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    body: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    if (LocalAppearance.current.menuLook == MenuLook.Frost) {
        Floating(onDismiss, header, body)
    } else {
        Rising(artPath, onDismiss, header, body)
    }
}

@Composable
private fun Rising(
    artPath: String?,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    body: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }
    val glass = LocalAppearance.current.menuLook == MenuLook.Glass
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = menuColours().sheet,
        shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
        // Drawn with the header instead, so the cover or its colour reaches the top.
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Box {
            if (glass) GlassPicture(artPath, Modifier.matchParentSize())
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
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
private fun Floating(
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    body: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(DIM) }
        BlursBehind()
        val shown = remember { Animatable(0f) }
        LaunchedEffect(Unit) { shown.animateTo(1f, tween(APPEAR_MS)) }
        Box(
            modifier = Modifier.fillMaxSize().clickable(null, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(FloatCorner)
            Column(
                modifier =
                    Modifier.systemBarsPadding()
                        .padding(FloatMargin)
                        .widthIn(max = FloatWidth)
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = shown.value
                            scaleX = APPEAR_FROM + (1f - APPEAR_FROM) * shown.value
                            scaleY = scaleX
                        }
                        .clip(shape)
                        .background(menuColours().sheet)
                        .border(1.dp, Color.White.copy(alpha = EDGE), shape)
                        // A tap between two buttons shouldn't count as one outside.
                        .clickable(null, indication = null) {}
                        .verticalScroll(rememberScrollState()),
            ) {
                Column(Modifier.padding(top = FloatTop)) { header() }
                body(onDismiss)
                Box(Modifier.height(EndGap))
            }
        }
    }
}

/** The thing's cover, blurred, under a shade that keeps the words readable. */
@Composable
private fun GlassPicture(
    artPath: String?,
    modifier: Modifier,
) {
    val art = rememberBackdrop(artPath)
    Box(modifier) {
        art?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                // A blur washes the colour out; this puts it back.
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(RICHER) }),
            )
        }
        val shade = Brush.verticalGradient(listOf(Color.Black.copy(SHADE_TOP), Color.Black.copy(SHADE_BOTTOM)))
        Box(Modifier.fillMaxSize().background(shade))
    }
}

/** The top of a menu, with a band of the cover's colour behind it in the cards look. */
@Composable
private fun HeaderBand(
    artPath: String?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = LocalAppearance.current.menuLook
    val sheet = menuColours().sheet
    var colour by remember(artPath) { mutableStateOf<Int?>(null) }
    LaunchedEffect(artPath) { colour = artPath?.let { loadCoverColour(it) } }
    val band =
        if (look == MenuLook.Cards) {
            val tone = colour?.let(::Color) ?: Color.White
            val strong = if (colour == null) PLAIN_BAND else BAND
            val colours = listOf(lerp(sheet, tone, strong), lerp(sheet, tone, strong * BAND_END))
            Modifier.background(Brush.linearGradient(colours))
        } else {
            Modifier
        }
    Column(Modifier.fillMaxWidth().then(band).padding(bottom = BandGap), content = content)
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
private val FloatCorner = 30.dp
private val FloatMargin = 18.dp
private val FloatWidth = 420.dp
private val FloatTop = 18.dp
private val EndGap = 12.dp
private val BandGap = 6.dp
private val GrabGap = 12.dp
private val GrabWidth = 36.dp
private val GrabHeight = 4.dp
private const val GRAB = 0.35f
private const val EDGE = 0.18f
private const val DIM = 0.25f
private const val APPEAR_MS = 160
private const val APPEAR_FROM = 0.92f
private const val SHADE_TOP = 0.35f
private const val SHADE_BOTTOM = 0.72f
private const val RICHER = 1.6f
private const val BAND = 0.34f
private const val PLAIN_BAND = 0.07f
private const val BAND_END = 0.3f
