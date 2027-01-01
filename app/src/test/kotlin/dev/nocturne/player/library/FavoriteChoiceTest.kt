package dev.nocturne.player.library

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteChoiceTest {
    @Test
    fun theWordSaysWhatTappingWillDo() {
        assertEquals("Favourite", favoriteChoice(isFavorite = false) {}.word)
        assertEquals("Unfavourite", favoriteChoice(isFavorite = true) {}.word)
    }
}
