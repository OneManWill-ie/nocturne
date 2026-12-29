package dev.nocturne.player.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsFileTest {
    private val stored: StoredSettings =
        mapOf(
            "appearance" to mapOf("black" to true, "cover" to 0.35f, "accent" to "Grey"),
            "artists" to mapOf("separators" to setOf("/", " & "), "mark" to "\"; \\"),
            "history" to mapOf("percent" to 50),
            "library" to
                mapOf("music_folder" to "/a/Music", "favorites_playlist" to "/a/Music/lists/Favs.m3u8"),
            "lastfm" to mapOf("api_key" to "key", "secret" to "", "session_key" to "signed-in"),
            "translations" to mapOf("song" to "cache"),
        )

    @Test
    fun whatIsExportedComesBackTheSame() {
        val back = readSettings(writeSettings(stored, "/a/Music", withKeys = false), "/b/Songs")!!

        assertEquals(stored["appearance"], back["appearance"])
        assertEquals(stored["artists"], back["artists"])
        assertEquals(stored["history"], back["history"])
        assertEquals(mapOf("favorites_playlist" to "/b/Songs/lists/Favs.m3u8"), back["library"])
        assertNull(back["translations"])
    }

    @Test
    fun theSignInNeverTravelsAndApiKeysOnlyWhenAsked() {
        val without = writeSettings(stored, "/a/Music", withKeys = false)
        val with = writeSettings(stored, "/a/Music", withKeys = true)

        assertFalse(with.contains("signed-in"))
        assertFalse(with.contains("/a/Music"))
        assertEquals(emptyMap<String, Any>(), readSettings(without, "/b")!!["lastfm"])
        assertEquals(mapOf("api_key" to "key"), readSettings(with, "/b")!!["lastfm"])
    }

    @Test
    fun anEditedFileCannotSetWhatStaysHere() {
        val text =
            """{"app":"Nocturne","format":1,"settings":{
               "library":{"music_folder":{"text":"/elsewhere"}},
               "lastfm":{"session_key":{"text":"theirs"}},
               "made_up":{"a":{"int":1}}}}"""

        assertEquals(mapOf("library" to emptyMap<String, Any>(), "lastfm" to emptyMap()), readSettings(text, "/b"))
    }

    @Test
    fun anotherSortOfFileIsRefused() {
        assertNull(readSettings("#EXTM3U", "/b"))
        assertNull(readSettings("""{"app":"Other","format":1}""", "/b"))
        assertNull(readSettings("""{"app":"Nocturne","format":2}""", "/b"))
    }

    @Test
    fun importingPutsBackWhatTheFileDoesNotName() {
        val now = mapOf("music_folder" to "/b", "swipe_back" to true, "folder_levels" to false)

        val change = changeFor("library", now, mapOf("folder_levels" to true)) { true }

        assertEquals(SettingsChange(setOf("swipe_back"), mapOf("folder_levels" to true)), change)
    }

    @Test
    fun importingLeavesKeysAndAMissingFavoritesAlone() {
        val keys = changeFor("lastfm", mapOf("api_key" to "mine"), emptyMap()) { true }
        val favorites =
            changeFor("library", mapOf("favorites_playlist" to "/b/mine.m3u"), mapOf("favorites_playlist" to "/x")) {
                false
            }

        assertEquals(SettingsChange(emptySet(), emptyMap()), keys)
        assertEquals(SettingsChange(emptySet(), emptyMap()), favorites)
    }

    @Test
    fun aValueOfTheWrongKindIsNotPut() {
        val change = changeFor("history", mapOf("percent" to 50), mapOf("percent" to "half")) { true }

        assertTrue(change.put.isEmpty())
    }

    @Test
    fun aRecordOfWhatWasDoneIsAddedToNotReplaced() {
        val now = mapOf("used_tags" to setOf("MINE"))

        val named = changeFor("lyrics", now, mapOf("used_tags" to setOf("THEIRS"))) { true }
        val unnamed = changeFor("lyrics", now, emptyMap()) { true }

        assertEquals(setOf("MINE", "THEIRS"), named.put["used_tags"])
        assertEquals(SettingsChange(emptySet(), emptyMap()), unnamed)
    }

    @Test
    fun everySettingHeldInMemoryIsAppliedAfterAnImport() {
        val holder = Regex("""(?m)^(?:internal )?object (\w+)[^\n]*\{(?:\n(?!\}).*)*?\n\s+fun load\(context: Context\)""")
        val held =
            File("src/main").walk().filter { it.extension == "kt" }
                .flatMap { holder.findAll(it.readText().replace("\r", "")).map { match -> match.groupValues[1] } }
                .toSet()
        val applied = File("src/main/kotlin/dev/nocturne/player/settings/HeldSettings.kt").readText()

        assertTrue("AlbumVersions" in held)
        assertEquals(emptySet<String>(), held.filterNot { "$it.load(context)" in applied }.toSet())
    }

    @Test
    fun everyPreferenceFileInTheAppIsAccountedFor() {
        val named = Regex("""getSharedPreferences\("([a-z_]+)"""")
        val found =
            listOf("src/main", "../core")
                .flatMap { File(it).walk().filter { file -> file.extension == "kt" }.toList() }
                .flatMap { named.findAll(it.readText()).map { match -> match.groupValues[1] }.toList() }
                .toSet()

        assertTrue("library" in found)
        assertEquals(emptySet<String>(), found - SettingsFiles.toSet() - CacheFiles)
    }
}
