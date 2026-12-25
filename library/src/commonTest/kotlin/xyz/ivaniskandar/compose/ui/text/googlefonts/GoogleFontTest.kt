package xyz.ivaniskandar.compose.ui.text.googlefonts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class GoogleFontTest {
    @Test
    fun googleFontRequiresNonBlankName() {
        assertFailsWith<IllegalArgumentException> {
            GoogleFont("")
        }
        assertFailsWith<IllegalArgumentException> {
            GoogleFont("   ")
        }
        val font = GoogleFont("Inter")
        assertEquals("Inter", font.name)
        assertEquals(true, font.bestEffort)
    }

    @Test
    fun googleFontImplementsStructuralEquality() {
        val a = GoogleFont("Inter", bestEffort = true)
        val b = GoogleFont("Inter", bestEffort = true)
        val c = GoogleFont("Inter", bestEffort = false)
        val d = GoogleFont("Roboto", bestEffort = true)

        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(a, c)
        assertNotEquals(a, d)
    }
}
