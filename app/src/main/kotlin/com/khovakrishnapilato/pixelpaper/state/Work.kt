package com.khovakrishnapilato.pixelpaper.state

import android.os.SystemClock
import androidx.annotation.StringRes
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.media.Report
import com.khovakrishnapilato.pixelpaper.media.Step
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/** [step] is null until the job says where it is; a [hidden] job may still end before anyone needs to see it. */
data class Progress(@param:StringRes val label: Int, val step: Step? = null, val hidden: Boolean = false)

/**
 * The long jobs: importing, making a PDF, handing files over. One at a time, in the scope of the app, so that
 * neither a rotation nor leaving the screen cuts one in half.
 */
class Work(
    /** Where a failure is said: see [guard]. */
    private val scope: CoroutineScope,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private val running = MutableStateFlow<Progress?>(null)
    val progress: StateFlow<Progress?> = running.asStateFlow()
    private var job: Job? = null

    /**
     * Starts [block] unless another job is running. Shown for at least [minimumMillis], which its steps share evenly: a
     * quick job lets every page be seen, a slow one never waits. [onDone] gets the result when the indicator goes away.
     * A [brief] job is only shown when it takes longer than a moment: what it opens is its own answer.
     * What a [lasting] job did stays: cancelled once it is over, it only stops waiting, and says what it did.
     */
    fun <T> start(
        @StringRes label: Int,
        minimumMillis: Long = Limits.LOADING_MILLIS,
        lasting: Boolean = false,
        brief: Boolean = false,
        onDone: (T) -> Unit = {},
        block: suspend (report: Report) -> T,
    ): Boolean {
        if (!running.compareAndSet(null, Progress(label, hidden = brief))) return false
        job = scope.launch {
            try {
                val began = now()
                val pace = if (brief) 0 else minimumMillis
                val appearing = launch {
                    delay(Limits.MOMENT_MILLIS)
                    running.update { it?.copy(hidden = false) }
                }
                val result = block { step ->
                    if (step.total > 0) delay(began + pace * (step.done - 1) / step.total - now())
                    running.update { it?.copy(step = step) }
                }
                appearing.cancel()
                try {
                    if (running.value?.hidden == false) delay(began + minimumMillis - now())
                } catch (stopped: CancellationException) {
                    if (!lasting) throw stopped
                }
                running.value = null
                onDone(result)
            } finally {
                running.value = null
                // The finished job no longer holds what it was given, nor the screen that gave it.
                if (job === coroutineContext.job) job = null
            }
        }
        return true
    }

    fun cancel() {
        job?.cancel()
    }
}
