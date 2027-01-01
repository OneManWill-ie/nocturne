@file:Suppress("MagicNumber") // colour values

package dev.nocturne.player.ui.menu

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import dev.nocturne.player.ui.LocalAppearance

/** What the menus are made of. */
enum class MenuLook(val label: String, val detail: String) {
    Cards("Tiles and cards", "Solid, with the groups clearly apart and a band of the cover's colour"),
    Glass("Cover glass", "Filled with the blurred cover of what the menu is for"),
    Frost("Floating frost", "A card in the middle, with the screen blurred behind (Android 12 and later)"),
}

/** How a menu's buttons and choices are laid out. */
enum class MenuShape(val label: String, val detail: String) {
    Tiles("Tiles", "Square buttons with the first one filled, rows in cards"),
    Round("Round buttons", "Circles in a row, rows in blocks"),
    Art("Big cover", "A large picture in the middle, the buttons in one bar under it"),
}

/** The fills of a menu: what it lies on, the blocks its rows are in, and its buttons. */
class MenuColours(val sheet: Color, val block: Color, val tile: Color)

internal val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun menuColours(): MenuColours {
    val scheme = MaterialTheme.colorScheme
    val black = scheme.background == Color.Black
    return when (LocalAppearance.current.menuLook) {
        MenuLook.Cards ->
            MenuColours(
                sheet = if (black) Color.Black else Color(0xFF141419),
                block = if (black) Color(0xFF141418) else Color(0xFF222329),
                tile = if (black) Color(0xFF1F2026) else Color(0xFF2C2E37),
            )
        MenuLook.Glass ->
            // Darkened, not lightened: over a pale cover the words need something solid behind them.
            MenuColours(scheme.surfaceContainer, Color.Black.copy(alpha = 0.34f), Color.Black.copy(alpha = 0.42f))
        MenuLook.Frost ->
            MenuColours(
                // Nearly solid where nothing behind can be blurred.
                sheet = Color(0xFF3A3D46).copy(alpha = if (canBlur) 0.55f else 0.97f),
                block = Color.White.copy(alpha = 0.08f),
                tile = Color.White.copy(alpha = 0.12f),
            )
    }
}

/** How many menus are up that want the app behind them blurred. */
private object MenuVeil {
    var count by mutableIntStateOf(0)
}

/** While this is on screen, the app behind is blurred, where the phone can. */
@Composable
fun BlursBehind() {
    DisposableEffect(Unit) {
        MenuVeil.count++
        onDispose { MenuVeil.count-- }
    }
}

/** Goes on the whole app: it blurs while a menu above asks it to. */
fun Modifier.menuBlur(): Modifier =
    composed {
        val radius by animateFloatAsState(if (MenuVeil.count > 0) VEIL_RADIUS else 0f, tween(VEIL_MS), label = "veil")
        graphicsLayer {
            renderEffect = if (canBlur && radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
        }
            // Shaded as well, or a pale screen behind leaves the popup's words hard to read.
            .drawWithContent {
                drawContent()
                drawRect(Color.Black.copy(alpha = VEIL_SHADE * radius / VEIL_RADIUS))
            }
    }

private const val VEIL_RADIUS = 40f
private const val VEIL_SHADE = 0.35f
private const val VEIL_MS = 180
