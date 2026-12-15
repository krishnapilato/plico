package com.khovakrishnapilato.pixelpaper.state

import android.database.SQLException
import androidx.annotation.StringRes
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.UnreadableException
import com.khovakrishnapilato.pixelpaper.data.files.NotEnoughSpaceException
import com.khovakrishnapilato.pixelpaper.data.files.TooLargeException
import com.khovakrishnapilato.pixelpaper.media.NotEnoughMemoryException
import java.io.IOException
import kotlinx.coroutines.CoroutineExceptionHandler

/**
 * The net under everything the app launches. What the phone can do to an app (a full disk, a short memory, a file whose
 * owner took it back) is said and survived. Anything else is a mistake of ours and still stops it: hidden mistakes are
 * never put right.
 */
fun guard(messages: Messages): CoroutineExceptionHandler = CoroutineExceptionHandler { _, failure ->
    messages.post(describe(failure) ?: throw failure)
}

/** What to say about a failure, or null when it is not one the phone can cause. */
@StringRes
fun describe(failure: Throwable): Int? = when (failure) {
    is NotEnoughSpaceException -> R.string.error_space
    is TooLargeException -> R.string.error_too_large
    is UnreadableException -> R.string.error_unreadable
    is NotEnoughMemoryException, is OutOfMemoryError -> R.string.error_memory
    is IOException, is SQLException, is SecurityException -> R.string.error_generic
    else -> null
}
