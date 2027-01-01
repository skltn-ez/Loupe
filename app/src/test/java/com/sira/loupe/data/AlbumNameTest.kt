package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumNameTest {

    @Test
    fun `empty names are a problem with no message`() {
        assertEquals("", AlbumName.problem(""))
        assertEquals("", AlbumName.problem("   "))
    }

    @Test
    fun `names of 1 and 60 characters are valid`() {
        assertNull(AlbumName.problem("a"))
        assertNull(AlbumName.problem("a".repeat(60)))
    }

    @Test
    fun `a name of 61 characters is too long`() {
        assertEquals(
            "Use ${AlbumName.MAX_LENGTH} characters or fewer.",
            AlbumName.problem("a".repeat(61)),
        )
    }

    @Test
    fun `length is counted after trimming`() {
        assertNull(AlbumName.problem("  ${"a".repeat(60)}  "))
        assertNull(AlbumName.problem("  b  "))
    }

    @Test
    fun `each forbidden character is a problem`() {
        for (char in "/\\:*?\"<>|") {
            assertEquals("A name can't contain / \\ : * ? \" < > | or control characters.",
                AlbumName.problem("Trip${char}2027"))
        }
    }

    @Test
    fun `control characters are a problem`() {
        assertEquals(
            "A name can't contain / \\ : * ? \" < > | or control characters.",
            AlbumName.problem("Trip\u0007"),
        )
        assertEquals(
            "A name can't contain / \\ : * ? \" < > | or control characters.",
            AlbumName.problem("Trip\nTwo"),
        )
    }

    @Test
    fun `a leading dot is a problem`() {
        assertEquals("A name can't start with a dot.", AlbumName.problem(".hidden"))
        assertNull(AlbumName.problem("my.album"))
    }

    @Test
    fun `place is Pictures and the trimmed name`() {
        assertEquals(FolderPlace("primary", "Pictures/Trip/"), AlbumName.place("primary", "  Trip  "))
    }

    @Test
    fun `label is the last folder`() {
        assertEquals("Camera", AlbumName.label(FolderPlace("primary", "DCIM/Camera/")))
        assertEquals("Trip", AlbumName.label(FolderPlace("primary", "Pictures/Trip/")))
    }
}
