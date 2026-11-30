package com.sira.loupe.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerRotationTest {

    @Test
    fun `cycles Auto Portrait Landscape Auto`() {
        assertEquals(ViewerRotation.Portrait, ViewerRotation.Auto.next())
        assertEquals(ViewerRotation.Landscape, ViewerRotation.Portrait.next())
        assertEquals(ViewerRotation.Auto, ViewerRotation.Landscape.next())
    }

    @Test
    fun `labels match wireframe`() {
        assertEquals("Auto", ViewerRotation.Auto.label)
        assertEquals("Portrait", ViewerRotation.Portrait.label)
        assertEquals("Landscape", ViewerRotation.Landscape.label)
    }
}
