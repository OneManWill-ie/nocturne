package dev.nocturne.player

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RotationTest {
    @Test
    fun turningThePhoneKeepsTheScreen() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val handled = Regex("android:configChanges=\"([^\"]*)\"").find(manifest)?.groupValues?.get(1)
        val changes = handled.orEmpty().split('|')
        for (change in listOf("orientation", "screenSize", "screenLayout", "smallestScreenSize")) {
            assertTrue(change, change in changes)
        }
    }
}
