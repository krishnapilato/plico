package com.khovakrishnapilato.pixelpaper

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.files.NotEnoughSpaceException
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What people do with the app, from the first time they open it, on the real screens, database and files. */
@RunWith(AndroidJUnit4::class)
class JourneyTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val phone = Phone(rule)

    @get:Rule
    val rules = rule.opened(phone)

    @Test
    fun photographsBecomeADocumentOnePageAtATime() = with(phone) {
        lay("First", "Second", "Third")
        sees("Third")
        listOf("Second", "First", "Third").forEach(::pick)
        rule.onNodeWithTag("create").assertExists()
        tap(R.string.table_create_document)

        sees(R.string.work_gathering)
        val seen = mutableListOf<Float>()
        for (page in 1..3) {
            sees(text(R.string.work_page, page, 3))
            progress()?.let(seen::add)
        }
        assertEquals("the band only closes", seen.sorted(), seen)
        seesNoMore(text(R.string.work_gathering))

        sees("3 pages")
        val document = ask { library.largest(10).first() }.size
        assertEquals("the photographs stay on the table", 3, document)
        assertEquals(4, items())
    }

    @Test
    fun aPdfThatIsCancelledLeavesNothing() = with(phone) {
        lay("First", "Second")
        pick("First")
        pick("Second")
        tap(R.string.table_create_document)
        sees(text(R.string.work_page, 1, 2))
        tap(R.string.action_cancel)
        seesNoMore(text(R.string.work_gathering))
        assertEquals(2, items())
        // What was picked is still picked: one tap tries again.
        sees(R.string.table_create_document)
    }

    @Test
    fun turningThePhoneLosesNothing() = with(phone) {
        lay("First", "Second")
        pick("Second")
        rule.activityRule.scenario.recreate()
        pick("First")
        tap(R.string.table_create_document)
        sees(text(R.string.work_page, 1, 2))
        rule.activityRule.scenario.recreate()
        sees("2 pages")
        assertEquals(3, items())
    }

    @Test
    fun aDocumentIsRenamedThrownAwayAndGivenBack() = with(phone) {
        val id = ask { checkNotNull(library.gather(lay("One"), "Old name")) }
        tap("Document Old name")
        tap(R.string.action_rename)
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).run {
            performTextReplacement("  Deed of sale ")
            performImeAction()
        }
        until("renamed") { ask { library.find(id) }?.title == "Deed of sale" }

        tap(R.string.action_trash)
        sees(R.string.confirm_trash_title)
        tap(R.string.action_trash)
        sees(R.string.action_undo)
        assertEquals(1, items())
        tap(R.string.action_undo)
        until("given back") { items() == 2 }
        sees("Deed of sale")
    }

    @Test
    fun theTrashDeletesOnlyWhenAsked() = with(phone) {
        val (first, second) = lay("First", "Second")
        ask { library.trash(listOf(first, second)) }
        sees(R.string.table_empty_title)
        tap(R.string.settings_title)
        tap(R.string.trash_title)
        pick("First")
        tap(R.string.action_restore)
        until("restored") { items() == 1 }
        ask { library.trash(listOf(first)) }
        tap(R.string.trash_restore_all)
        until("all restored") { items() == 2 }
        ask { library.trash(listOf(second)) }
        until("trashed again") { items() == 1 }
        tap(R.string.trash_empty_action)
        sees(R.string.trash_confirm_title)
        tap(R.string.action_cancel)
        assertEquals(
            1,
            ask { library.totals().first() }.count { it.trashed },
        )
        tap(R.string.trash_empty_action)
        tap(R.string.action_delete_forever)
        sees(R.string.trash_empty)
        assertNull(ask { library.find(second) })
        until("its file is gone too") { container.files.originals.listFiles().orEmpty().size == 1 }
    }

    @Test
    fun searchingFiltersAsItIsTyped() = with(phone) {
        lay("Herbal", "Map of the coast")
        sees("Herbal")
        rule.onNodeWithTag("search").performTextInput("coast")
        seesNoMore("Herbal")
        sees("Map of the coast")
        rule.onNodeWithTag("search").performTextInput("%")
        sees(R.string.table_nothing_title)
        tap(R.string.table_search_clear)
        sees("Herbal")
        tap(R.string.table_documents)
        sees(R.string.table_nothing_title)
        tap(R.string.table_photos)
        sees("Herbal")
    }

    @Test
    fun choicesAreKept() = with(phone) {
        tap(R.string.settings_title)
        tap(R.string.settings_compact)
        until("kept") { ask { settings.values.first() }.compactGrid }
        tap(R.string.settings_camera_grid)
        until("kept") { !ask { settings.values.first() }.cameraGrid }
        rule.activityRule.scenario.recreate()
        sees(R.string.settings_compact)
    }

    @Test
    fun aFullPhoneIsSaidAndTheAppGoesOn() = with(phone) {
        lay("First")
        sees("First")
        container.scope.launchFailing(NotEnoughSpaceException())
        sees(R.string.error_space)
        container.work.start<Unit>(R.string.work_saving) { throw OutOfMemoryError("for the test") }
        sees(R.string.error_memory)
        tap("First")
        sees(R.string.viewer_edit)
        assertEquals(ItemKind.PHOTO, ask { library.find(library.newestIds(1).single()) }?.kind)
    }
}
