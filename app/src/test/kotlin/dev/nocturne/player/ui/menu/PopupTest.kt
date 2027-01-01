package dev.nocturne.player.ui.menu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PopupTest {
    /**
     * Popups are built from `ui/menu` so that a look or layout reaches every one.
     * A new one goes on PopupSheet, PopupDialog, PopupPanel or PopMenu.
     */
    @Test
    fun noPopupIsBuiltOutsideTheSharedPackage() {
        val sources = File("src/main/kotlin")
        val own = Regex("""(?<![A-Za-z])(AlertDialog|BasicAlertDialog|Dialog|ModalBottomSheet|DropdownMenu|Popup)\(""")
        val files = sources.walk().filter { it.extension == "kt" }.toList()
        assertTrue("no sources found in ${sources.absolutePath}", files.size > 50)
        val strays =
            files.filterNot { it.invariantSeparatorsPath.contains("/ui/menu/") }
                .filter { own.containsMatchIn(it.readText()) }
                .map { it.name }
        assertEquals(emptyList<String>(), strays)
    }

    @Test
    fun shortAnswersShareARow() {
        assertFalse(stacks(listOf("Done")))
        assertFalse(stacks(listOf("Disable", "Cancel", "OK")))
        assertFalse(stacks(listOf("Cancel", "Save as written", "Save")))
    }

    @Test
    fun wordyAnswersStack() {
        assertTrue(stacks(listOf("Choose a different file", "Use it in place")))
        assertTrue(stacks(listOf("In the song's tags", "As a file beside the song")))
    }
}
