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
import com.khovakrishnapilato.pixelpaper.ui.theme.PixelPaperTheme
import org.junit.Assert.assertEquals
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
    fun everyPageIsNamedAndTheWordsStay() {
        rule.runOnUiThread {
            rule.activity.setContent { PixelPaperTheme { WorkMessage(progress) { cancelled++ } } }
        }
        for (done in 1..TOTAL) {
            progress = page(R.string.work_creating, done, TOTAL)
            rule.waitForIdle()
            rule.onNodeWithText(app.getString(R.string.work_creating)).assertExists()
            rule.onNodeWithText(app.getString(R.string.work_page, done, TOTAL)).assertExists()
            rule.onNodeWithText(app.getString(R.string.work_creating_hint)).assertExists()
        }
        rule.onNodeWithText(app.getString(R.string.action_cancel)).performClick()
        assertEquals(1, cancelled)
    }

    /** Nothing is written page by page when a document is made, so nothing counts them. */
    @Test
    fun gatheringCountsNoPages() {
        progress = Progress(R.string.work_gathering, Step(3, 3, together = List(3) { Thumbnail("page $it") }))
        rule.runOnUiThread {
            rule.activity.setContent { PixelPaperTheme { WorkMessage(progress) { cancelled++ } } }
        }
        rule.waitForIdle()
        rule.onNodeWithText(app.getString(R.string.work_gathering_hint)).assertExists()
        rule.onNodeWithText(app.getString(R.string.work_page, 3, 3)).assertDoesNotExist()
        rule.onNodeWithText(app.getString(R.string.work_count, 3, 3)).assertDoesNotExist()
    }

    private companion object {
        const val TOTAL = 12
    }
}
