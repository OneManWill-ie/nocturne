@file:Suppress("MagicNumber") // colour values

package dev.nocturne.player.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import dev.nocturne.player.art.PageColours
import dev.nocturne.player.ui.menu.MenuLook
import dev.nocturne.player.ui.menu.MenuShape

/** The colour of everything that is on, playing or can be pressed. */
enum class Accent(val colour: Color) {
    Grey(Color(0xFFC4C4CC)),
    Amber(Color(0xFFFFB454)),
    Coral(Color(0xFFFF7A70)),
    Rose(Color(0xFFFF7EB6)),
    Violet(Color(0xFFB79CFF)),
    Blue(Color(0xFF7FB4FF)),
    Teal(Color(0xFF4FD8C4)),
    Green(Color(0xFF8FD670)),
    White(Color(0xFFE8E8EC)),
}

/** What the line under the player says about a lossy file besides its format. */
enum class LossyLine(val label: String) {
    Both("Sample rate and bitrate"),
    Bitrate("Bitrate"),
    SampleRate("Sample rate"),
}

/** What the line under the player says about a lossless file besides its format. */
enum class FlacLine(val label: String) {
    Resolution("Bit depth and sample rate"),
    Bitrate("Bitrate"),
    Both("Both"),
}

data class Appearance(
    val accent: Accent = Accent.Grey,
    /** Takes the accent from the playing song's cover, when it has a colour. */
    val fromCover: Boolean = false,
    /** On Now Playing, names too long to fit scroll past rather than being cut short. */
    val scrollNames: Boolean = true,
    val flacLine: FlacLine = FlacLine.Resolution,
    val lossyLine: LossyLine = LossyLine.Both,
    val pageColours: PageColours = PageColours.Blend,
    /** Pure black, which OLED screens leave unlit. */
    val black: Boolean = false,
    /** Names under the icons of the menus that come up when something is held. */
    val menuWords: Boolean = false,
    /** What the popup menus are made of, and how their buttons are laid out. */
    val menuLook: MenuLook = MenuLook.Cards,
    val menuShape: MenuShape = MenuShape.Tiles,
    /** Moving bars on the cover of the song the queue is on. */
    val queueBars: Boolean = true,
    /** The queue's row for that song fills as it plays. */
    val queueFill: Boolean = true,
    /** That fill runs from the top of the row down, not from left to right. */
    val queueFillDown: Boolean = false,
    /** Once the playing song scrolls out of the queue, its row stays at that edge. */
    val queuePin: Boolean = true,
    /** Whether songs can be given stars at all. */
    val stars: Boolean = true,
    /** A song with no picture of its own shows the one in its folder. */
    val folderArt: Boolean = true,
    /** How much of the blurred cover shows behind the screens; 0 for none. */
    val cover: Float = 0.35f,
)

val LocalAppearance = compositionLocalOf { Appearance() }

class AppearanceStore(context: Context) {
    private val preferences = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun load(): Appearance {
        val usual = Appearance()
        val accent = preferences.getString(ACCENT, null)
        val pages = preferences.getString(PAGE_COLOURS, null)
        val flac = preferences.getString(FLAC_LINE, null)
        val lossy = preferences.getString(LOSSY_LINE, null)
        val look = preferences.getString(MENU_LOOK, null)
        val shape = preferences.getString(MENU_SHAPE, null)
        return Appearance(
            accent = Accent.entries.firstOrNull { it.name == accent } ?: usual.accent,
            fromCover = preferences.getBoolean(FROM_COVER, usual.fromCover),
            scrollNames = preferences.getBoolean(SCROLL_NAMES, usual.scrollNames),
            flacLine = FlacLine.entries.firstOrNull { it.name == flac } ?: usual.flacLine,
            lossyLine = LossyLine.entries.firstOrNull { it.name == lossy } ?: usual.lossyLine,
            pageColours = PageColours.entries.firstOrNull { it.name == pages } ?: usual.pageColours,
            black = preferences.getBoolean(BLACK, usual.black),
            menuWords = preferences.getBoolean(MENU_WORDS, usual.menuWords),
            menuLook = MenuLook.entries.firstOrNull { it.name == look } ?: usual.menuLook,
            menuShape = MenuShape.entries.firstOrNull { it.name == shape } ?: usual.menuShape,
            queueBars = preferences.getBoolean(QUEUE_BARS, usual.queueBars),
            queueFill = preferences.getBoolean(QUEUE_FILL, usual.queueFill),
            queueFillDown = preferences.getBoolean(QUEUE_FILL_DOWN, usual.queueFillDown),
            queuePin = preferences.getBoolean(QUEUE_PIN, usual.queuePin),
            stars = preferences.getBoolean(STARS, usual.stars),
            folderArt = preferences.getBoolean(FOLDER_ART, usual.folderArt),
            cover = preferences.getFloat(COVER, usual.cover),
        )
    }

    fun save(appearance: Appearance) {
        preferences.edit()
            .putString(ACCENT, appearance.accent.name)
            .putBoolean(FROM_COVER, appearance.fromCover)
            .putBoolean(SCROLL_NAMES, appearance.scrollNames)
            .putString(FLAC_LINE, appearance.flacLine.name)
            .putString(LOSSY_LINE, appearance.lossyLine.name)
            .putString(PAGE_COLOURS, appearance.pageColours.name)
            .putBoolean(BLACK, appearance.black)
            .putBoolean(MENU_WORDS, appearance.menuWords)
            .putString(MENU_LOOK, appearance.menuLook.name)
            .putString(MENU_SHAPE, appearance.menuShape.name)
            .putBoolean(QUEUE_BARS, appearance.queueBars)
            .putBoolean(QUEUE_FILL, appearance.queueFill)
            .putBoolean(QUEUE_FILL_DOWN, appearance.queueFillDown)
            .putBoolean(QUEUE_PIN, appearance.queuePin)
            .putBoolean(STARS, appearance.stars)
            .putBoolean(FOLDER_ART, appearance.folderArt)
            .putFloat(COVER, appearance.cover)
            .apply()
    }

    /** [onChange] runs after every save until the returned function is called. */
    fun watch(onChange: (Appearance) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange(load()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private companion object {
        const val ACCENT = "accent"
        const val FROM_COVER = "from_cover"
        const val SCROLL_NAMES = "scroll_names"
        const val FLAC_LINE = "flac_line"
        const val LOSSY_LINE = "lossy_line"
        const val PAGE_COLOURS = "page_colours"
        const val BLACK = "black"
        const val MENU_WORDS = "menu_words"
        const val MENU_LOOK = "menu_look"
        const val MENU_SHAPE = "menu_shape"
        const val QUEUE_BARS = "queue_bars"
        const val QUEUE_FILL = "queue_fill"
        const val QUEUE_FILL_DOWN = "queue_fill_down"
        const val QUEUE_PIN = "queue_pin"
        const val STARS = "stars"
        const val FOLDER_ART = "folder_art"
        const val COVER = "cover"
    }
}

/** The saved look, kept current while the caller is on screen. */
@Composable
fun rememberAppearance(): Appearance {
    val context = LocalContext.current
    val store = remember(context) { AppearanceStore(context) }
    var appearance by remember { mutableStateOf(store.load()) }
    DisposableEffect(store) {
        val unwatch = store.watch { appearance = it }
        onDispose { unwatch() }
    }
    return appearance
}

/** Dark-first palette (spec-ui §5): near-black or black surfaces, one accent. */
fun colorsFor(
    appearance: Appearance,
    accent: Color = appearance.accent.colour,
): ColorScheme {
    val ground = if (appearance.black) Color.Black else Color(0xFF0E0E11)
    return darkColorScheme(
        primary = accent,
        onPrimary = lerp(Color.Black, accent, 0.15f),
        // Chosen chips, tonal buttons and unfilled slider tracks: clear of the dialogs' grey.
        secondaryContainer = lerp(Color.Black, accent, 0.35f),
        onSecondaryContainer = lerp(accent, Color.White, 0.6f),
        background = ground,
        onBackground = Color(0xFFF2F2F5),
        surface = ground,
        onSurface = Color(0xFFF2F2F5),
        surfaceVariant = if (appearance.black) Color(0xFF121214) else Color(0xFF1B1B20),
        onSurfaceVariant = Color(0xFFA3A3AE),
        surfaceContainer = if (appearance.black) Color(0xFF0B0B0D) else Color(0xFF18181D),
    )
}
