package com.khovakrishnapilato.pixelpaper.data.files

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID

/**
 * Written aside and renamed: what is found at this path is always whole, even when the phone is full or the app is
 * closed half way.
 */
@Throws(IOException::class)
inline fun File.replaceWhole(write: (File) -> Unit) {
    val part = File(parentFile, "${UUID.randomUUID()}.part")
    parentFile?.mkdirs()
    try {
        write(part)
        Files.move(part.toPath(), toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
    } finally {
        part.delete()
    }
}
