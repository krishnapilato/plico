package com.khovakrishnapilato.pixelpaper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.TableSort
import com.khovakrishnapilato.pixelpaper.data.ThemeChoice
import com.khovakrishnapilato.pixelpaper.data.edit.Look
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.data.files.replaceWhole
import java.io.File
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every other screen: what it shows is true, and what it offers is done. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val phone = Phone(rule)

    @get:Rule
    val rules = rule.opened(phone)

    private fun rename(name: String) = rule.onNode(hasSetTextAction()).run {
        performTextReplacement(name)
        performImeAction()
    }

    @Test
    fun spaceIsGivenBack() = with(phone) {
        val (_, second) = lay("First", "Second")
        ask { library.trash(listOf(second)) }
        val old = File(container.files.thumbnails, "old.webp")
        old.replaceWhole { it.writeBytes(ByteArray(4_096)) }
        tap(R.string.settings_title)
        tap(R.string.storage_title)
        sees(R.string.storage_used)
        tap(R.string.storage_cache_action)
        sees(R.string.storage_cache_cleared)
        // The message lies over the button below for as long as it stays.
        seesNoMore(text(R.string.storage_cache_cleared))
        assertFalse(old.exists())

        tap(R.string.trash_empty_action)
        sees(R.string.trash_confirm_title)
        tap(R.string.trash_empty_action)
        until("emptied") { ask { library.find(second) } == null }
        until("its file is gone too") { container.files.originals.listFiles().orEmpty().size == 1 }
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("First", substring = true))
        tap("First")
        sees(R.string.viewer_edit)
    }

    @Test
    fun theSearchAndTheFiltersStayWhileTheTableScrolls() = with(phone) {
        lay(*Array(40) { "Sheet $it" })
        sees("Sheet 39")
        val still = listOf(R.string.table_search, R.string.table_documents).map { text(it) }
        val before = still.map { find(it).getUnclippedBoundsInRoot() }
        rule.onNodeWithTag("grid").performScrollToIndex(39)
        shows("Sheet 2")
        assertEquals(before, still.map { find(it).getUnclippedBoundsInRoot() })
    }

    @Test
    fun aNewOrderIsReadFromTheTop() = with(phone) {
        lay(*Array(40) { "Sheet %02d".format(it) })
        shows("Sheet 39")
        // At the top, a new order shows its own first, and not the one that was there.
        tap(R.string.table_sort)
        tap(R.string.sort_oldest)
        shows("Sheet 00")
        // From further down too.
        rule.onNodeWithTag("grid").performScrollToIndex(40)
        shows("Sheet 39")
        tap(R.string.table_sort)
        tap(R.string.sort_newest)
        shows("Sheet 39")
        // What comes in while the top is shown is seen.
        lay("Just taken")
        shows("Just taken")
    }

    @Test
    fun whatBringsPagesInComesOutOfTheCamera() = with(phone) {
        lay("Map")
        sees("Map")
        val (photos, pdfs) = listOf(R.string.table_import_photos, R.string.table_import_pdf).map { text(it) }
        seesNoMore(photos)
        pick(text(R.string.table_camera))
        sees(photos)
        sees(pdfs)
        // A tap on the table only puts it away: the photograph under the finger is not opened.
        tap("Map")
        seesNoMore(photos)
        sees(R.string.settings_title)

        tap(R.string.table_camera)
        sees(R.string.camera_permission_title)
        // It goes back into its button, and the table is there to be touched again.
        tap(R.string.action_back)
        seesNoMore(text(R.string.camera_permission_title))
        sees(R.string.table_camera)
    }

    @Test
    fun theCameraIsPulledDownIntoItsButton() = with(phone) {
        lay("Map")
        sees("Map")
        tap(R.string.table_camera)
        sees(R.string.camera_permission_title)
        look()
        val title = rule.onNodeWithText(text(R.string.camera_permission_title))
        // Let go early, it opens again.
        title.performTouchInput { swipe(center, center + Offset(0f, 60.dp.toPx()), durationMillis = 1_000) }
        look()
        sees(R.string.camera_permission_title)
        seesNoMore(text(R.string.settings_title))
        title.performTouchInput { swipe(center, center + Offset(0f, 300.dp.toPx()), durationMillis = 300) }
        seesNoMore(text(R.string.camera_permission_title))
        sees("Map")
    }

    @Test
    fun theOrderIsChosenAndRemembered() = with(phone) {
        lay("Beta", "Alpha")
        sees("Alpha")
        tap(R.string.table_sort)
        tap(R.string.sort_name)
        until("remembered") { ask { settings.values.first() }.sort == TableSort.NAME }
        fun left(name: String) = find(name).fetchSemanticsNode().boundsInRoot.left
        until("in order") { left("Alpha") < left("Beta") }
    }

    @Test
    fun aPhotographIsTurnedNamedAndThrownAway() = with(phone) {
        val id = lay("Map").single()
        tap("Map")
        tap(R.string.viewer_rotate)
        until("turned") { ask { library.find(id) }?.recipe == Recipe(rotation = 90) }
        tap(R.string.action_details)
        sees(text(R.string.details_resolution_value, 600, 800))
        tap("Map")
        rename("x".repeat(Limits.TITLE_LENGTH * 2))
        until("named, within the limit") { ask { library.find(id) }?.title?.length == Limits.TITLE_LENGTH }
    }

    @Test
    fun aPageIsTakenOutOfItsDocument() = with(phone) {
        val id = ask { checkNotNull(library.gather(lay("One", "Two"), "Deed")) }
        tap("Document Deed")
        sees(R.string.document_reorder_hint)
        tap("Page 2")
        tap(R.string.viewer_remove_page)
        sees(R.string.confirm_remove_page_title)
        tap(R.string.viewer_remove_page)
        until("taken out") { ask { library.pagesOf(id) }.size == 1 }
        assertEquals("the photographs stay", 3, items())
    }

    @Test
    fun copiedLightIsPastedOnWhatIsPicked() = with(phone) {
        val (first, second) = lay("First", "Second")
        container.copied.value = Recipe(look = Look.CLEAN)
        pick("First")
        tap(R.string.editor_paste)
        until("pasted") { ask { library.find(first) }?.recipe?.look == Look.CLEAN }
        assertEquals(Recipe(), ask { library.find(second) }?.recipe)
    }

    @Test
    fun theLookIsDarkUntilAnotherIsChosen() = with(phone) {
        assertEquals(ThemeChoice.DARK, ask { settings.values.first() }.theme)
        tap(R.string.settings_title)
        sees(R.string.theme_dark)
        tap(R.string.settings_theme)
        tap(R.string.theme_light)
        until("remembered") { ask { settings.values.first() }.theme == ThemeChoice.LIGHT }
        tap(R.string.action_back)
        sees(R.string.theme_light)
        rule.activityRule.scenario.recreate()
        sees(R.string.theme_light)
    }

    @Test
    fun everyNameInTheCreditsOpensItsLicense() = with(phone) {
        tap(R.string.settings_title)
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text(R.string.settings_licenses)))
        tap(R.string.settings_licenses)
        for ((name, license) in listOf(
            "Ink" to "Apache License",
            "LibYuv" to "Copyright 2011 The LibYuv Project Authors",
            "Checker Framework" to "Permission is hereby granted",
        )) {
            rule.onNode(hasText(name)).performScrollTo()
            tap(name)
            sees(license)
            rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))[0]
                .performSemanticsAction(SemanticsActions.Dismiss)
            seesNoMore(license)
        }
    }
}
