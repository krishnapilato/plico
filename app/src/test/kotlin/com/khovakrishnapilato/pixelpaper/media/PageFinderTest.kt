package com.khovakrishnapilato.pixelpaper.media

import com.khovakrishnapilato.pixelpaper.data.edit.Point
import kotlin.math.abs
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageFinderTest {
    private val width = 200
    private val height = 260

    /** A light four sided page with lines of dark writing, on a dark table. */
    private fun photo(corners: List<Point>, paper: Int = 225, ground: Int = 50): IntArray = IntArray(width * height) {
        val x = it % width + 0.5f
        val y = it / width + 0.5f
        val inside = (0 until 4).all { index ->
            val a = corners[index]
            val b = corners[(index + 1) % 4]
            (b.x - a.x) * (y - a.y) - (b.y - a.y) * (x - a.x) >= 0
        }
        val writing = inside && (it / width) % 6 < 2 && (it % width) % 5 != 0
        when {
            writing -> 30
            inside -> paper
            else -> ground
        }
    }

    private fun near(found: Point, expected: Point) =
        abs(found.x * width - expected.x) < 4 && abs(found.y * height - expected.y) < 4

    @Test
    fun findsATiltedPage() {
        val page = listOf(Point(40f, 30f), Point(170f, 45f), Point(160f, 230f), Point(25f, 215f))
        val found = PageFinder.find(photo(page), width, height)
        assertNotNull(found)
        found!!.points.zip(page).forEach { (at, expected) -> assertTrue("$at for $expected", near(at, expected)) }
    }

    @Test
    fun findsNothingOnAnEvenPicture() {
        assertNull(PageFinder.find(IntArray(width * height) { 128 + it % 7 }, width, height))
    }

    @Test
    fun findsNothingWhenThePageFillsTheFrame() {
        val page = listOf(Point(1f, 1f), Point(199f, 1f), Point(199f, 259f), Point(1f, 259f))
        assertNull(PageFinder.find(photo(page), width, height))
    }

    @Test
    fun findsNothingWithoutContrast() {
        val page = listOf(Point(40f, 30f), Point(170f, 45f), Point(160f, 230f), Point(25f, 215f))
        assertNull(PageFinder.find(photo(page, paper = 140, ground = 115), width, height))
    }
}
