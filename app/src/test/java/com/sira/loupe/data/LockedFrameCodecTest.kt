package com.sira.loupe.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LockedFrameCodecTest {

    @Test
    fun `every shape survives a save and load`() {
        FrameShape.entries.forEach { shape ->
            val frame = LockedFrame(FrameRect(0.1f, 0.25f, 1f / 3f, 0.7f), shape, 0.45f)
            assertEquals(frame, LockedFrameCodec.decode(LockedFrameCodec.encode(frame)))
        }
    }

    @Test
    fun `the whole video survives a save and load`() {
        val frame = LockedFrame(FrameRect.Whole, FrameShape.Original, 16f / 9f)
        assertEquals(frame, LockedFrameCodec.decode(LockedFrameCodec.encode(frame)))
    }

    @Test
    fun `junk is no frame`() {
        val junk = listOf(
            "",
            "hello",
            "0,0,1,1,Square", // too short
            "0,0,1,1,Square,1,1", // too long
            "0,0,x,1,Square,1",
            "0,0,1,1,Circle,1",
            "0,0,1,1,Square,x",
        )
        junk.forEach { assertNull(it, LockedFrameCodec.decode(it)) }
    }

    @Test
    fun `frames that can't be shown are no frame`() {
        val unusable = listOf(
            "0,0,0,1,Square,1", // empty
            "-0.1,0,0.5,0.5,Square,1", // starts outside the video
            "0.6,0,0.5,0.5,Square,1", // ends outside it
            "0,0.6,0.5,0.5,Square,1",
            "NaN,0,1,1,Square,1",
            "0,0,1,1,Square,0",
        )
        unusable.forEach { assertNull(it, LockedFrameCodec.decode(it)) }
    }
}
