package com.khovakrishnapilato.pixelpaper

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.data.edit.DraftStore
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The editor draws on the GPU what the computer has not got: its journeys are for a phone only. */
@RunWith(AndroidJUnit4::class)
class EditorJourneyTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val phone = Phone(rule)

    @get:Rule
    val rules = rule.opened(phone)

    private var id = 0L

    @Before
    fun edited() = with(phone) {
        id = lay("Map").single()
        tap("Map")
        tap(R.string.viewer_edit)
        sees(R.string.editor_flip)
    }

    private fun recipe() = phone.ask { checkNotNull(library.find(id)).recipe }

    private fun draft() = phone.container.drafts.read(DraftStore.photo(id))

    @Test
    fun whatIsSavedIsKeptAndLeavesNoDraft() = with(phone) {
        tap(R.string.editor_flip)
        until("a draft") { draft() != null }
        tap(text(R.string.editor_save))
        until("kept") { recipe() == Recipe(mirrored = true) }
        until("no draft") { draft() == null }
    }

    @Test
    fun undoGoesBackToThePhotographAsShot() = with(phone) {
        tap(R.string.editor_flip)
        until("a draft") { draft() != null }
        tap(R.string.action_undo)
        until("no draft") { draft() == null }
        assertEquals(Recipe(), recipe())
    }

    @Test
    fun anEditSurvivesTheAppBeingClosed() = with(phone) {
        tap(R.string.editor_flip)
        until("a draft") { draft() != null }
        rule.activityRule.scenario.recreate()
        sees(R.string.editor_flip)
        assertEquals(Recipe(mirrored = true), draft()?.recipe)
        assertNull("only what is saved changes the photograph", recipe().takeIf { it != Recipe() })
    }
}
