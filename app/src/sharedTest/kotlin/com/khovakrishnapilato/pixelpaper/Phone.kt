package com.khovakrishnapilato.pixelpaper

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import com.khovakrishnapilato.pixelpaper.ui.INTRO
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

/** The whole app, used as a person does: by what is written on the screen. The same on the computer and on a phone. */
class Phone(private val rule: AppRule) {
    val app: PixelPaperApp by lazy { ApplicationProvider.getApplicationContext() }
    val container get() = app.container

    fun text(@StringRes id: Int, vararg values: Any): String = app.getString(id, *values)

    /** Waits as long as a person would. On the computer the clock of the phone only moves when it is told to. */
    fun until(what: String, timeoutMillis: Long = PATIENCE_MILLIS, condition: () -> Boolean) {
        val end = System.nanoTime() + timeoutMillis * NANOS_PER_MILLI
        while (!condition()) {
            if (System.nanoTime() > end) throw AssertionError("Never: $what\n${screen()}")
            pass()
        }
    }

    /** The moment a person takes to look: the clock of the app stands still unless it is moved on. */
    fun look() = repeat(LOOK_STEPS) { pass() }

    private fun pass() {
        SystemClock.sleep(STEP_MILLIS)
        rule.mainClock.advanceTimeBy(STEP_MILLIS)
        rule.waitForIdle()
        Thread.sleep(1)
    }

    /** What was on the screen instead: without it a failure on another computer says nothing. */
    private fun screen() = rule.onAllNodes(isRoot()).printToString(maxDepth = Int.MAX_VALUE)

    private fun nodes(matcher: SemanticsMatcher) = rule.onAllNodes(matcher, useUnmergedTree = false)

    private fun named(name: String) = hasText(name, substring = true) or hasContentDescription(name, substring = true)

    fun sees(name: String) = until("seen: $name") { nodes(named(name)).fetchSemanticsNodes().isNotEmpty() }

    fun sees(@StringRes id: Int) = sees(text(id))

    /** Not only there, but where it can be seen. */
    fun shows(name: String) = until("shown: $name") {
        val found = nodes(named(name))
        List(found.fetchSemanticsNodes().size) { found[it] }.any { it.isDisplayed() }
    }

    fun seesNoMore(name: String) = until("gone: $name") { nodes(named(name)).fetchSemanticsNodes().isEmpty() }

    fun find(name: String): SemanticsNodeInteraction {
        // A person waits for the opening to lift before touching what lies under it.
        until("opening over") { nodes(hasTestTag(INTRO)).fetchSemanticsNodes().isEmpty() }
        sees(name)
        // "Restore" is the button of that name, not "Restore all" beside it.
        val exact = nodes(hasText(name) or hasContentDescription(name))
        return if (exact.fetchSemanticsNodes().isNotEmpty()) exact.onLast() else nodes(named(name)).onLast()
    }

    fun tap(name: String) {
        find(name).performClick()
        rule.waitForIdle()
    }

    fun tap(@StringRes id: Int) = tap(text(id))

    /** What TalkBack offers in place of a long press. */
    fun pick(name: String) {
        find(name).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnLongClick)
        rule.waitForIdle()
    }

    fun counts(name: String): Int = rule.onAllNodesWithText(name, substring = true).fetchSemanticsNodes().size

    fun progress(): Float? = nodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        .fetchSemanticsNodes().firstNotNullOfOrNull {
            it.config[SemanticsProperties.ProgressBarRangeInfo].takeIf { info ->
                info.range.endInclusive == 1f
            }?.current
        }

    /** Photographs on the table, the last one on top. */
    fun lay(vararg titles: String): List<Long> = runBlocking {
        titles.map { title ->
            container.library.add(container.files.newIncoming("jpg").drawPhoto(), title)
        }
    }

    fun <T> ask(question: suspend AppContainer.() -> T): T = runBlocking { container.question() }

    fun skipTour() = ask { settings.setTutorialSeen() }

    fun items(): Int = ask { library.count().first() }

    fun leftovers(): List<File> = with(container.files) {
        listOf(incoming, outgoing).flatMap { it.listFiles().orEmpty().toList() }
    }

    private companion object {
        const val PATIENCE_MILLIS = 20_000L
        const val STEP_MILLIS = 32L
        const val LOOK_STEPS = 15
        const val NANOS_PER_MILLI = 1_000_000L
    }
}

/**
 * On the computer the clock of the phone starts again at every test, but what draws the frames is one for all of them
 * and waits for the time it has already seen, and for a frame that was asked for and never drawn. So the last frames
 * go by before the next app is opened, and time only goes on, as it does on a phone.
 */
class Clock : TestWatcher() {
    override fun starting(description: Description) = SystemClock.sleep(maxOf(0, latest - SystemClock.uptimeMillis()))

    override fun finished(description: Description) {
        repeat(LAST_FRAMES) {
            SystemClock.sleep(FRAME_MILLIS)
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        latest = SystemClock.uptimeMillis()
    }

    private companion object {
        const val LAST_FRAMES = 10
        const val FRAME_MILLIS = 32L
        var latest = 0L
    }
}

/** The app open and ready, with the tour of the first time already seen unless [tour] is wanted. */
fun AppRule.opened(phone: Phone, tour: Boolean = false): RuleChain = RuleChain.outerRule(Clock())
    .around(before { if (!tour) phone.skipTour() })
    .around(this)
    .around(before { phone.until("open") { phone.container.ready.value } })

private fun before(block: () -> Unit) = object : ExternalResource() {
    override fun before() = block()
}

/** A job of a screen that goes wrong: the net under all of them must hold. */
fun CoroutineScope.launchFailing(failure: Throwable) {
    launch { throw failure }
}
