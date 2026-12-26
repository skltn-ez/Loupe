package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoTextTest {

    private fun box(left: Float, top: Float, width: Float = 80f, height: Float = 20f) = Quad(
        Spot(left, top),
        Spot(left + width, top),
        Spot(left + width, top + height),
        Spot(left, top + height),
    )

    // Two lines of two words, and a QR code to their right.
    private val words = listOf(
        PhotoWord("Open", box(0f, 0f), line = 0),
        PhotoWord("daily", box(100f, 0f), line = 0),
        PhotoWord("until", box(0f, 40f), line = 1),
        PhotoWord("nine", box(100f, 40f), line = 1),
    )
    private val code = PhotoCode("https://example.com", box(300f, 0f, 100f, 100f))
    private val text = PhotoText(500, 200, words, listOf(code))

    @Test
    fun `a word is found on it and just beside it`() {
        assertEquals(1, text.wordAt(Spot(120f, 10f), reach = 0f))
        assertEquals(2, text.wordAt(Spot(10f, 65f), reach = 8f))
        assertNull(text.wordAt(Spot(10f, 90f), reach = 8f))
    }

    @Test
    fun `a dragging finger gets the nearest word however far`() {
        assertEquals(3, text.wordAt(Spot(480f, 190f)))
    }

    @Test
    fun `no words, nothing to find`() {
        val empty = PhotoText(10, 10, emptyList(), emptyList())
        assertNull(empty.wordAt(Spot(1f, 1f)))
        assertNull(empty.codeAt(Spot(1f, 1f), 100f))
    }

    @Test
    fun `a code is found within reach`() {
        assertEquals(code, text.codeAt(Spot(350f, 50f), reach = 0f))
        assertEquals(code, text.codeAt(Spot(295f, 50f), reach = 6f))
        assertNull(text.codeAt(Spot(290f, 50f), reach = 6f))
    }

    @Test
    fun `tilted shapes count by their real sides`() {
        val diamond = Quad(Spot(50f, 0f), Spot(100f, 50f), Spot(50f, 100f), Spot(0f, 50f))
        assertTrue(diamond.contains(Spot(50f, 50f)))
        assertFalse(diamond.contains(Spot(5f, 5f)))
        assertEquals(31.8f, diamond.distanceTo(Spot(5f, 0f)), 0.1f)
    }

    @Test
    fun `text keeps the line breaks of the photo`() {
        assertEquals("Open daily\nuntil nine", text.textOf(0..3))
        assertEquals("daily\nuntil", text.textOf(1..2))
        assertEquals("nine", text.textOf(3..3))
    }

    @Test
    fun `one shape a line, from its first chosen word to its last`() {
        assertEquals(
            listOf(box(100f, 0f), box(0f, 40f, width = 180f)),
            text.shapesOf(1..3),
        )
    }

    @Test
    fun `Devanagari wins only where there is some`() {
        val latin = listOf(PhotoWord("Open", box(0f, 0f), 0))
        val misread = listOf(PhotoWord("Ope।", box(0f, 0f), 0))
        val nepali = listOf(PhotoWord("नमस्ते", box(0f, 0f), 0))
        assertEquals(latin, PhotoText.better(latin, misread))
        assertEquals(nepali, PhotoText.better(latin, nepali))
        assertEquals(misread, PhotoText.better(emptyList(), misread))
    }

    @Test
    fun `web addresses can be opened`() {
        assertEquals("https://example.com/a?b=c#d", PhotoCode.webLink(" https://example.com/a?b=c#d\n"))
        assertEquals("http://example.com", PhotoCode.webLink("HTTP://example.com"))
        assertEquals("https://192.168.1.1:8080/", PhotoCode.webLink("https://192.168.1.1:8080/"))
        assertEquals("https://नेपाल.com/क", PhotoCode.webLink("https://नेपाल.com/क"))
    }

    @Test
    fun `anything else is only text`() {
        for (other in listOf(
            "", "Table 4", "WIFI:S:Cafe;T:WPA;P:secret;;", "tel:+9771234567", "example.com",
            "javascript:alert(1)", "intent://scan/#Intent;end", "file:///sdcard/a", "https://",
            "https://example.com/a b", "https://example.com/\u202Egpj.exe", "https://exa\u200Bmple.com",
        )) {
            assertNull(other, PhotoCode.webLink(other))
        }
    }
}
