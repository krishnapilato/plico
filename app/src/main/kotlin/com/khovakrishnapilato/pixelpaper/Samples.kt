package com.khovakrishnapilato.pixelpaper

import android.content.res.AssetManager
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.edit.Adjustment
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.data.files.FileFormat
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Lays sample sheets on an empty table. The release builds have the pictures; debug and benchmarks do not. */
internal class Samples(private val container: AppContainer, private val assets: AssetManager) {
    suspend fun lay() {
        if (container.library.count().first() > 0) return
        layAll()
    }

    private suspend fun layAll() {
        val library = container.library
        val photos = NAMES.mapIndexed { index, name -> library.add(copy("%02d.jpg".format(index + 1)), name) }

        val notes = library.gather(photos.slice(NOTES), "Physics notes")
        library.gather(photos.slice(KITCHEN), "Friday dinner")
        library.setItemRecipe(
            photos[NOVEL],
            Recipe().with(Adjustment.LIGHT, LIGHTER).with(Adjustment.CONTRAST, LIGHTER),
        )
        notes?.let { library.find(it) }?.let { item ->
            val written = container.exporter.export(item, "Physics notes, as sent")
            library.add(shelve(written), "Physics notes, as sent")
        }
        library.trash(listOf(photos.last()))
    }

    private suspend fun copy(name: String): File = withContext(Dispatchers.IO) {
        assets.open(name).use {
            container.files.receive(it, FileFormat.JPEG.extension, Limits.MAX_IMAGE_BYTES)
        }
    }

    private suspend fun shelve(file: File): File = withContext(Dispatchers.IO) {
        file.copyTo(container.files.newIncoming(FileFormat.PDF.extension))
    }

    private companion object {
        const val NOVEL = 5
        const val LIGHTER = 20
        val NOTES = listOf(1, 2, 10)
        val KITCHEN = listOf(3, 0, 4)
        val NAMES = listOf(
            "Shopping list",
            "Physics notes",
            "Newton's laws",
            "Lemon pancakes",
            "Receipt",
            "Novel, page 87",
            "Directions to Anna's",
            "Invoice",
            "Week planner",
            "Letter to the landlord",
            "Fractions homework",
            "To do",
        )
    }
}
