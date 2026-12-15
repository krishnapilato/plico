package com.khovakrishnapilato.pixelpaper

import android.net.Uri
import androidx.core.net.toUri
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.data.Preference
import com.khovakrishnapilato.pixelpaper.data.TableSort
import com.khovakrishnapilato.pixelpaper.state.Delivery
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

/** What the app remembers and what it hands over, when the other side does not behave. */
@RunWith(AndroidJUnit4::class)
class ContainerTest {
    private val app: PixelPaperApp = ApplicationProvider.getApplicationContext()
    private val container = app.container

    private fun until(condition: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000
        while (!condition()) {
            check(System.nanoTime() < end) { "Never" }
            ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            Thread.sleep(1)
        }
    }

    @Test
    fun `choices are read back, and an unreadable file costs only them`() = runBlocking {
        app.preferencesDataStoreFile("settings").run {
            checkNotNull(parentFile).mkdirs()
            writeBytes(ByteArray(64) { 0xFF.toByte() })
        }
        assertEquals(Preference(), container.settings.values.first())
        container.settings.setSort(TableSort.LARGEST)
        container.settings.setShelfmark("  Ms.   12 ", folio = 7)
        assertEquals(
            Preference(sort = TableSort.LARGEST, shelfmark = "Ms. 12", nextFolio = 7),
            container.settings.values.first(),
        )
    }

    @Test
    fun `a copy is written only where another app offers a place`() {
        val copy = container.files.newOutgoing("Deed", "pdf").apply { writeText("pages") }
        val own = File(app.filesDir, "own").apply { writeText("mine") }
        container.handover.saveTo(copy, Uri.fromFile(own))
        until { container.work.progress.value == null }
        assertEquals("mine", own.readText())
        assertTrue("still there to try again", copy.exists())

        val place = "content://elsewhere/deed".toUri()
        val written = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStream(place, written)
        container.handover.saveTo(copy, place)
        until { !copy.exists() }
        assertEquals("pages", written.toString())
    }

    @Test
    fun `a delivery is taken once, and only by who it is for`() {
        val (first, second) = List(2) { Delivery.Save(File("$it")) }
        container.handover.offer(first)
        container.handover.offer(second)
        container.handover.taken(first)
        assertEquals(second, container.handover.pending.value)
        container.handover.taken(second)
        assertNull(container.handover.pending.value)
    }
}
