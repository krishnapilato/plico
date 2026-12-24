package com.khovakrishnapilato.pixelpaper.media

import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.edit.Crop
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.data.files.ImageSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How large a page is drawn, on phones with much memory, little and none. */
class RendererTest {
    private val large = ImageSize(8_160, 6_144)

    private fun scale(
        free: Long,
        recipe: Recipe = Recipe(),
        longSide: Int = Limits.EXPORT_PIXELS,
        size: ImageSize = large,
    ) = Renderer.scaleFor(size, recipe, longSide, free)

    @Test
    fun `with memory to spare a page keeps every pixel`() {
        assertEquals(1.0, scale(free = 8 * GIB), 0.0)
        assertEquals(1.0, scale(free = 8 * GIB, size = ImageSize(640, 480)), 0.0)
        assertEquals(0.25, scale(free = 8 * GIB, longSide = 2_040), 1e-9)
    }

    @Test
    fun `what is drawn fits in what is free`() {
        listOf(GIB / 4, GIB / 2, GIB, 2 * GIB).zipWithNext().forEach { (less, more) ->
            assertTrue(scale(less) <= scale(more))
            val scale = scale(less)
            val bytes = 3 * 4.0 * large.pixels * scale * scale
            assertTrue("$bytes of $less", bytes <= less || scale * large.width <= Limits.LIGHT_PIXELS + 1)
        }
    }

    @Test
    fun `with no memory at all the page can still be read`() {
        listOf(0L, -1L, -GIB, Long.MIN_VALUE).forEach { free ->
            assertEquals(Limits.LIGHT_PIXELS.toDouble() / large.width, scale(free), 1e-9)
            assertEquals(1.0, scale(free, size = ImageSize(800, 600)), 1e-9)
        }
    }

    @Test
    fun `a small part of a photograph is drawn from all its pixels`() {
        val part = Recipe(crop = Crop(0.4f, 0.4f, 0.6f, 0.6f))
        assertEquals(1.0, scale(free = 8 * GIB, recipe = part, longSide = Limits.LIGHT_PIXELS), 1e-9)
    }

    @Test
    fun `two pages are drawn at once only where neither gets smaller for it`() {
        val two = List(2) { large to Recipe() }
        fun room(free: Long) = Renderer.hasRoomFor(two, Limits.EXPORT_PIXELS, free)
        assertTrue(room(8 * GIB))
        listOf(2 * GIB, GIB, 0L, -GIB).forEach { assertFalse("$it", room(it)) }
        // What is just enough for two leaves the second all its pixels, with the first already in memory.
        val enough = (1L..80L).map { it * GIB / 10 }.first(::room)
        assertEquals(1.0, scale(enough - 3 * 4 * large.pixels), 0.0)
    }

    private companion object {
        const val GIB = 1024L * 1024 * 1024
    }
}
