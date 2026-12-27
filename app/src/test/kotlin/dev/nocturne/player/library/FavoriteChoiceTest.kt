package dev.nocturne.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteChoiceTest {
    @Test
    fun theWordSaysWhatTappingWillDo() {
        assertEquals("Favorite", favoriteChoice(isFavorite = false) {}.word)
        assertEquals("Unfavorite", favoriteChoice(isFavorite = true) {}.word)
    }
}
