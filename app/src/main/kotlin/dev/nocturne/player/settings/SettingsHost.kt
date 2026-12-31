package dev.nocturne.player.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import dev.nocturne.player.DetailKind
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState

/** What a setting needs from the app around it, wherever it is drawn. */
class SettingsHost(
    val state: LibraryState,
    val actions: LibraryActions,
    /** Goes to another page, leaving whatever the setting was drawn in. */
    val open: (DetailKind, String) -> Unit,
)

val LocalSettingsHost = staticCompositionLocalOf<SettingsHost> { error("Settings drawn without a host") }

/** A way to a page of its own, saying [value] beside its name. */
fun link(
    title: String,
    kind: DetailKind,
    detail: String = "",
    value: @Composable () -> String = { "" },
): Entry =
    Entry(title, detail) { name ->
        val host = LocalSettingsHost.current
        SettingLink(name, detail, value()) { host.open(kind, "") }
    }
