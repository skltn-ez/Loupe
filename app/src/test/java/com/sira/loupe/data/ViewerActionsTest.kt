package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerActionsTest {

    @Test
    fun `share mime picks video for videos and image for photos`() {
        assertEquals("video/*", ViewerActions.shareMime(isVideo = true))
        assertEquals("image/*", ViewerActions.shareMime(isVideo = false))
    }
}
