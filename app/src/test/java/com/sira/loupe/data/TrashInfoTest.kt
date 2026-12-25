package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrashInfoTest {

    private val day = 86_400L
    private val now = 1_000_000L

    private fun item(id: Long, expiresAt: Long?) = MediaItem(
        id = id,
        contentUri = "content://media/$id",
        isVideo = false,
        dateTaken = null,
        dateAdded = 0L,
        durationMs = 0L,
        width = 0,
        height = 0,
        bucketId = null,
        bucketName = null,
        expiresAt = expiresAt,
    )

    private fun daysLeft(expiresAt: Long?) = TrashInfo.daysLeft(item(1, expiresAt), now * 1000L)

    @Test
    fun `a started day counts in full`() {
        assertEquals(30, daysLeft(now + 30 * day))
        assertEquals(30, daysLeft(now + 30 * day - 5))
        assertEquals(29, daysLeft(now + 29 * day))
        assertEquals(1, daysLeft(now + day))
        assertEquals(1, daysLeft(now + 1))
    }

    @Test
    fun `is zero once due`() {
        assertEquals(0, daysLeft(now))
        assertEquals(0, daysLeft(now - 5 * day))
    }

    @Test
    fun `is unknown without a date`() {
        assertNull(daysLeft(null))
    }

    @Test
    fun `last trashed comes first`() {
        val sorted = TrashInfo.sort(listOf(item(1, 10L), item(2, null), item(3, 30L), item(4, 30L)))
        assertEquals(listOf(4L, 3L, 1L, 2L), sorted.map { it.id })
    }
}
