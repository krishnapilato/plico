package com.khovakrishnapilato.pixelpaper

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.media.Step
import com.khovakrishnapilato.pixelpaper.media.Thumbnail
import com.khovakrishnapilato.pixelpaper.state.Progress
import com.khovakrishnapilato.pixelpaper.ui.components.WorkMessage
import com.khovakrishnapilato.pixelpaper.ui.components.hintAt
import com.khovakrishnapilato.pixelpaper.ui.theme.PixelPaperTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** A long job always says what it is doing, and always lets go. */
@RunWith(AndroidJUnit4::class)
class WorkOverlayTest {
    private val rule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(Clock()).around(rule)

    private val app: PixelPaperApp = ApplicationProvider.getApplicationContext()
    private var progress by mutableStateOf(Progress(R.string.work_creating))
    private var cancelled = 0

    private fun page(label: Int, done: Int, total: Int) = Progress(label, Step(done, total, Thumbnail("page $done")))

    @Test
    fun everyPageIsNamedAndTheWordsChangeOnTheWay() {
        rule.runOnUiThread {
            rule.activity.setContent { PixelPaperTheme { WorkMessage(progress) { cancelled++ } } }
        }
        val words = mapOf(
            R.string.work_gathering to R.array.work_gathering_hints,
            R.string.work_creating to R.array.work_creating_hints,
        )
        for ((label, array) in words) {
            val hints = app.resources.getStringArray(array)
            for (done in 1..TOTAL) {
                progress = page(label, done, TOTAL)
                rule.waitForIdle()
                rule.onNodeWithText(app.getString(label)).assertExists()
                rule.onNodeWithText(app.getString(R.string.work_page, done, TOTAL)).assertExists()
                rule.onNodeWithText(hints[hintAt(done, TOTAL, hints.size)]).assertExists()
            }
        }
        rule.onNodeWithText(app.getString(R.string.action_cancel)).performClick()
        assertEquals(1, cancelled)
    }

    @Test
    fun theWordsFollowThePagesFromTheFirstToTheLast() {
        for (total in 1..60) {
            val hints = (1..total).map { hintAt(it, total, HINTS) }
            assertEquals(hints.sorted(), hints)
            assertTrue(hints.all { it in 0 until HINTS })
            assertEquals(HINTS - 1, hints.last())
            if (total > 1) assertEquals(0, hints.first())
        }
    }

    private companion object {
        const val TOTAL = 12
        const val HINTS = 5
    }
}
