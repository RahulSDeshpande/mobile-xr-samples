package dev.sprig

import androidx.xr.runtime.math.Vector2
import dev.sprig.room.Outline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutlineTest {
    /** As the emulator reports its round coffee table. */
    private val table = Outline.of(
        listOf(
            Vector2(0f, -0.61f), Vector2(0f, 0.61f), Vector2(-0.61f, -0.02f), Vector2(0.61f, -0.02f),
            Vector2(0.49f, -0.37f), Vector2(0.49f, 0.39f), Vector2(-0.47f, 0.39f), Vector2(-0.47f, -0.39f),
        ),
    )

    /** An L-shaped floor. */
    private val floor = Outline.of(
        listOf(
            Vector2(0f, -4f), Vector2(4f, -4f), Vector2(4f, 4f),
            Vector2(-4f, 4f), Vector2(-4f, 0f), Vector2(0f, 0f),
        ),
    )

    @Test
    fun `goes around a table whose corners are shuffled`() {
        assertEquals(8, table.corners.size)
        assertTrue(Vector2(0f, 0f) in table)
        assertTrue(Vector2(0.35f, -0.35f) in table)
        assertTrue(Vector2(-0.35f, 0.35f) in table)
    }

    @Test
    fun `leaves out the corners of the rectangle around a round table`() {
        assertFalse(Vector2(0.58f, 0.58f) in table)
        assertFalse(Vector2(-0.58f, 0.58f) in table)
        assertFalse(Vector2(0.58f, -0.58f) in table)
    }

    @Test
    fun `keeps the inner corner of a floor`() {
        assertEquals(6, floor.corners.size)
        assertTrue(Vector2(2f, -2f) in floor)
        assertTrue(Vector2(-2f, 2f) in floor)
        assertFalse(Vector2(-2f, -2f) in floor)
    }

    @Test
    fun `contains nothing before the corners are known`() {
        assertFalse(Vector2(0f, 0f) in Outline.of(emptyList()))
        assertFalse(Vector2(0f, 0f) in Outline.of(listOf(Vector2(-1f, 0f), Vector2(1f, 0f))))
    }
}
