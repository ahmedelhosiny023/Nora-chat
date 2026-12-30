package com.manzouma.app.data

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.manzouma.app.ui.screens.dotAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The pattern's geometry, checked without a screen: a finger in the middle of a dot picks it,
 * a finger between dots picks nothing, and a finger outside the grid picks nothing.
 */
class PatternLockTest {

    private val box = Size(300f, 300f) // three cells of 100

    @Test
    fun `the middle of each dot is that dot`() {
        assertEquals(0, dotAt(Offset(50f, 50f), box))
        assertEquals(1, dotAt(Offset(150f, 50f), box))
        assertEquals(2, dotAt(Offset(250f, 50f), box))
        assertEquals(4, dotAt(Offset(150f, 150f), box))
        assertEquals(8, dotAt(Offset(250f, 250f), box))
    }

    @Test
    fun `between the dots is nothing, so a passing line does not grab a dot`() {
        assertNull(dotAt(Offset(100f, 100f), box))
        assertNull(dotAt(Offset(50f, 100f), box))
    }

    @Test
    fun `outside the grid is nothing`() {
        assertNull(dotAt(Offset(-5f, 50f), box))
        assertNull(dotAt(Offset(50f, 320f), box))
        assertNull(dotAt(Offset(50f, 50f), Size.Zero))
    }
}
