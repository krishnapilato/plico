package com.khovakrishnapilato.pixelpaper.state

import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.UnreadableException
import com.khovakrishnapilato.pixelpaper.data.files.NotEnoughSpaceException
import com.khovakrishnapilato.pixelpaper.data.files.TooLargeException
import com.khovakrishnapilato.pixelpaper.media.NotEnoughMemoryException
import com.khovakrishnapilato.pixelpaper.media.Step
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StateTest {
    @Test
    fun `the order of picking is the order of the pages`() {
        val selection = Selection()
        listOf(5L, 9L, 2L).forEach(selection::toggle)
        assertEquals(2, selection.order(9))
        selection.toggle(5)
        assertEquals(listOf(9L, 2L), selection.ids)
        assertEquals(0, selection.order(5))
        selection.add(9)
        assertEquals(2, selection.size)
    }

    private val messages = Messages()

    /** As the app makes it, on the clock of the test. */
    private fun TestScope.work(): Work {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler) + guard(messages))
        return Work(scope) { currentTime }
    }

    @Test
    fun `the loading indicator stays for its whole time`() = runTest {
        val work = work()
        var finishedAt = -1L
        work.start(R.string.work_creating, minimumMillis = 4_000, onDone = { _: Unit -> finishedAt = currentTime }) {
            delay(100)
        }
        advanceTimeBy(3_900)
        assertNotNull(work.progress.value)
        advanceUntilIdle()
        assertEquals(4_000, finishedAt)
        assertNull(work.progress.value)
    }

    @Test
    fun `quick pages share the time evenly, and slow ones never wait`() = runTest {
        val work = work()
        val shown = mutableListOf<Pair<Int, Long>>()
        fun job(minimum: Long, pageMillis: Long) = work.start<Unit>(R.string.work_creating, minimum) { report ->
            for (page in 1..4) {
                report(Step(page, 4))
                shown += page to currentTime
                assertEquals(Step(page, 4), work.progress.value?.step)
                delay(pageMillis)
            }
        }
        job(minimum = 4_000, pageMillis = 1)
        advanceUntilIdle()
        assertEquals(listOf(1 to 0L, 2 to 1_000L, 3 to 2_000L, 4 to 3_000L), shown)
        assertEquals(4_000, currentTime)

        shown.clear()
        job(minimum = 4_000, pageMillis = 2_000)
        advanceUntilIdle()
        assertEquals(listOf(1 to 4_000L, 2 to 6_000L, 3 to 8_000L, 4 to 10_000L), shown)
        assertEquals(12_000, currentTime)
    }

    @Test
    fun `any job is seen for two seconds, and what is already done is never said to be cancelled`() = runTest {
        for (lasting in listOf(true, false)) {
            val work = work()
            var said = false
            val began = currentTime
            work.start(R.string.work_saving, lasting = lasting, onDone = { _: Unit -> said = true }) { delay(10) }
            advanceTimeBy(1_900)
            assertNotNull(work.progress.value)
            work.cancel()
            advanceUntilIdle()
            assertEquals(lasting, said)
            assertNull(work.progress.value)
            assertEquals("cancelling ends the wait", 1_900, currentTime - began)
        }
    }

    @Test
    fun `a brief job is only seen when it takes longer than a moment`() = runTest {
        for ((takes, ends) in listOf(300L to 300L, 1_200L to 2_000L, 3_000L to 3_000L)) {
            val work = work()
            val began = currentTime
            var endedAt = -1L
            work.start(R.string.work_preparing, brief = true, onDone = { _: Unit -> endedAt = currentTime }) { report ->
                report(Step(2, 2))
                delay(takes)
            }
            advanceTimeBy(200)
            assertEquals(true, work.progress.value?.hidden)
            assertFalse("one job at a time, seen or not", work.start<Unit>(R.string.work_saving) { })
            advanceTimeBy(900)
            assertEquals(if (takes > 1_000) false else null, work.progress.value?.hidden)
            advanceUntilIdle()
            assertEquals(ends, endedAt - began)
        }
    }

    @Test
    fun `a cancelled job says nothing and leaves room for the next`() = runTest {
        val work = work()
        var delivered = false
        var cleaned = false
        work.start(R.string.work_creating, onDone = { _: Unit -> delivered = true }) {
            try {
                delay(10_000)
            } finally {
                cleaned = true
            }
        }
        advanceTimeBy(100)
        work.cancel()
        advanceUntilIdle()
        assertTrue(cleaned)
        assertFalse(delivered)
        assertTrue(messages.pending.value.isEmpty())
        assertTrue(work.start<Unit>(R.string.work_creating) { })
        advanceUntilIdle()
    }

    @Test
    fun `one job at a time, and a failure is said once`() = runTest {
        val work = work()
        assertTrue(work.start<Unit>(R.string.work_creating) { throw NotEnoughSpaceException() })
        assertFalse(work.start<Unit>(R.string.work_creating) { })
        advanceUntilIdle()
        assertNull(work.progress.value)
        val message = messages.pending.value.single()
        assertEquals(UiText.Plain(R.string.error_space), message.text)
        messages.shown(message)
        assertTrue(messages.pending.value.isEmpty())
        // The app is still there for the next one.
        assertTrue(work.start<Unit>(R.string.work_creating) { })
        advanceUntilIdle()
        assertNull(work.progress.value)
    }

    @Test
    fun `what the phone does is said, what we got wrong is not hidden`() {
        val said = mapOf(
            NotEnoughSpaceException() to R.string.error_space,
            TooLargeException() to R.string.error_too_large,
            UnreadableException() to R.string.error_unreadable,
            NotEnoughMemoryException() to R.string.error_memory,
            OutOfMemoryError() to R.string.error_memory,
            IOException() to R.string.error_generic,
            SecurityException() to R.string.error_generic,
        )
        val guard = guard(messages)
        said.keys.forEach { guard.handleException(EmptyCoroutineContext, it) }
        assertEquals(said.values.map(UiText::Plain), messages.pending.value.map { it.text })
        assertThrows(IllegalStateException::class.java) {
            guard.handleException(EmptyCoroutineContext, IllegalStateException("ours"))
        }
    }
}
