package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaLinkTest {

    private fun parse(path: String, isVideo: Boolean = false, authority: String? = "media") =
        MediaLink.parse(authority, path.split("/"), isVideo)

    @Test
    fun `the table decides between photo and video`() {
        assertEquals(MediaLink(42, false), parse("external/images/media/42", isVideo = true))
        assertEquals(MediaLink(42, true), parse("external_primary/video/media/42"))
    }

    @Test
    fun `file links go by the type the app gave`() {
        assertEquals(MediaLink(7, true), parse("external/file/7", isVideo = true))
        assertEquals(MediaLink(7, false), parse("external/file/7", isVideo = false))
    }

    @Test
    fun `other links are not library items`() {
        assertNull(parse("external/images/media/42", authority = "com.example.files"))
        assertNull(parse("external/images/media/42", authority = null))
        assertNull(parse("external/images/media"))
        assertNull(parse("external/audio/media/42"))
        assertNull(parse("picker/0/com.example/media/42"))
        assertNull(MediaLink.parse("media", emptyList(), false))
    }
}
