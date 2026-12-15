package com.khovakrishnapilato.pixelpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import java.io.File

/** A sheet with a few dark lines on it, as a camera would leave it: small, so that a test is quick. */
fun File.drawPhoto(width: Int = 600, height: Int = 800, paper: Int = Color.WHITE): File {
    val bitmap = createBitmap(width, height)
    Canvas(bitmap).apply {
        drawColor(paper)
        val ink = Paint().apply { color = Color.BLACK }
        for (line in 1..8) drawRect(width * 0.1f, height * line / 10f, width * 0.9f, height * line / 10f + 8f, ink)
    }
    outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    bitmap.recycle()
    return this
}
