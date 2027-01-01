package dev.nocturne.library.browse

import org.junit.Assert.assertEquals
import org.junit.Test

class CreditsTest {
    private val side = "(of Side Lot)"

    @Test
    fun namesWithNothingShiftedWhenNoBandIsShared() {
        val credits = listOf(Credit("Guest", false), Credit("Kit Park", false, side), Credit("The Band", true))
        assertEquals("Guest;Kit Park (of Side Lot);The Band", creditNames(credits))
    }

    @Test
    fun twoOfOneBandAreBoth() {
        val credits = listOf(Credit("Kit Park", false, side), Credit("Sam Lee", false, side))
        assertEquals("Kit Park and Sam Lee (both of Side Lot)", creditNames(credits))
    }

    @Test
    fun threeAreAll() {
        val credits = listOf("A", "B", "C").map { Credit(it, false, side) }
        assertEquals("A, B and C (all of Side Lot)", creditNames(credits))
    }

    @Test
    fun theAlbumsOwnLeadAndOthersFollowTheGroup() {
        val credits =
            listOf(
                Credit("Guest", false),
                Credit("Kit Park", false, side),
                Credit("The Band", true),
                Credit("Jo Bloggs", false, "(of Elsewhere)"),
                Credit("Sam Lee", false, side),
            )
        assertEquals(
            "The Band;Kit Park and Sam Lee (both of Side Lot);Guest;Jo Bloggs (of Elsewhere)",
            creditNames(credits),
        )
    }
}
