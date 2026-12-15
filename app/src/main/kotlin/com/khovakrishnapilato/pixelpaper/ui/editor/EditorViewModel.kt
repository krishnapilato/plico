package com.khovakrishnapilato.pixelpaper.ui.editor

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khovakrishnapilato.pixelpaper.AppContainer
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.edit.Corners
import com.khovakrishnapilato.pixelpaper.data.edit.DraftStore
import com.khovakrishnapilato.pixelpaper.data.edit.Edit
import com.khovakrishnapilato.pixelpaper.data.edit.EditHistory
import com.khovakrishnapilato.pixelpaper.data.edit.Mark
import com.khovakrishnapilato.pixelpaper.data.edit.MarkCodec
import com.khovakrishnapilato.pixelpaper.data.edit.MarkTool
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.media.PageFinder
import com.khovakrishnapilato.pixelpaper.media.PaperMap
import com.khovakrishnapilato.pixelpaper.media.decode
import com.khovakrishnapilato.pixelpaper.media.within
import com.khovakrishnapilato.pixelpaper.ui.viewer.DocumentSource
import com.khovakrishnapilato.pixelpaper.ui.viewer.ShotSource
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class EditorTab { CROP, LIGHT, COLOR, PAPER, DRAW }

/** The photograph as the editor holds it: decoded once, at the size of a screen. */
@Immutable
class Negative(val photo: Bitmap, val paper: Bitmap)

/**
 * One edit in progress. What changes under a finger is snapshot state read only while drawing, so moving a slider
 * redraws the picture and recomposes next to nothing; steps are kept when the finger lifts; the row is written once,
 * at the end.
 */
class EditorViewModel(private val container: AppContainer, private val source: ShotSource, private val id: Long) :
    ViewModel(container.guardedScope()) {
    var negative by mutableStateOf<Negative?>(null)
        private set
    private var history by mutableStateOf(EditHistory.of(Edit()))
    private var draft by mutableStateOf<Edit?>(null)
    private var failed by mutableStateOf(false)

    /** The sheet as it was found in the photograph, offered as the first corners of the perspective. */
    var foundPage by mutableStateOf<Corners?>(null)
        private set

    var tab by mutableStateOf(EditorTab.CROP)
    var perspective by mutableStateOf(false)
    var comparing by mutableStateOf(false)

    /** Width to height, or null when the crop is free. */
    var ratio by mutableStateOf<Float?>(null)
        private set
    var tool by mutableStateOf<MarkTool?>(MarkTool.PEN)
    var color by mutableIntStateOf(MARK_COLORS.first())
    var thickness by mutableFloatStateOf(DEFAULT_THICKNESS)

    val edit: Edit get() = draft ?: history.current
    val recipe: Recipe get() = edit.recipe
    val marks: List<Mark> get() = edit.marks
    val canUndo by derivedStateOf { history.canUndo }
    val canRedo by derivedStateOf { history.canRedo }
    val isChanged by derivedStateOf { history.isChanged }
    val isUnreadable: Boolean get() = failed
    val inDocument: Boolean get() = source is DocumentSource

    /** Where the unsaved edit of this photograph or page is kept. */
    private val draftKey = if (source is DocumentSource) DraftStore.page(id) else DraftStore.photo(id)

    /** The last step to keep on disk. */
    private val unsaved = MutableStateFlow<EditHistory?>(null)

    init {
        viewModelScope.launch { open() }
    }

    /** Writes the last step, one at a time: the newest wins. */
    private val writer: Job = viewModelScope.launch(Dispatchers.IO) {
        unsaved.filterNotNull().collectLatest { steps ->
            try {
                if (steps.isChanged) {
                    container.drafts.write(draftKey, steps.current)
                } else {
                    container.drafts.delete(draftKey)
                }
            } catch (_: IOException) {
                // A full disk: the edit on screen is not lost, only its copy for later.
            }
        }
    }

    private suspend fun open() {
        try {
            val shot = source.shot(id).first() ?: return
            val (bitmap, paper, marks) = withContext(Dispatchers.IO) {
                val photo = decode(File(shot.path), software = false, within(Limits.EDITOR_PIXELS))
                Triple(photo, PaperMap.of(photo), container.marks.load(shot.recipe.marks))
            }
            val saved = Edit(shot.recipe, marks)
            val draft = withContext(Dispatchers.IO) { container.drafts.read(draftKey) }
            // Saved as it was, and the unsaved edit one undo away from it.
            history = if (draft == null || draft == saved) EditHistory.of(saved) else EditHistory.of(saved).push(draft)
            if (history.isChanged) container.messages.post(R.string.editor_restored)
            negative = Negative(bitmap, paper)
            // Found on the picture as decoded: only worth offering while the recipe has not turned it.
            if (shot.recipe.rotation == 0 && !shot.recipe.mirrored) {
                foundPage = withContext(Dispatchers.IO) { PageFinder.of(File(shot.path)) }
            }
        } finally {
            // Whatever stopped it, and a photograph deleted in the meantime too: never a wait without an end.
            failed = negative == null
        }
    }

    /** While a finger is down: shown, not kept. */
    fun preview(change: (Recipe) -> Recipe) {
        draft = edit.copy(recipe = change(recipe))
    }

    /** The finger lifted. */
    fun keep() {
        draft?.let { step(history.push(it)) }
        draft = null
    }

    /** Every kept step goes to disk too. */
    private fun step(next: EditHistory) {
        history = next
        unsaved.value = next
    }

    fun apply(change: (Recipe) -> Recipe) {
        preview(change)
        keep()
    }

    fun setMarks(change: (List<Mark>) -> List<Mark>) {
        step(history.push(edit.copy(marks = change(marks).take(MarkCodec.MAX_MARKS))))
        draft = null
    }

    fun chooseRatio(value: Float?) {
        ratio = value
    }

    fun undo() {
        draft = null
        step(history.undo())
    }

    fun redo() {
        draft = null
        step(history.redo())
    }

    /** Back to the photograph as shot: a step like any other, so it can be undone. */
    fun reset() {
        draft = null
        step(history.push(Edit()))
    }

    fun save(everyPage: Boolean, onSaved: () -> Unit) {
        keep()
        val final = history.current
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) { container.marks.save(final.marks) }
            val recipe = final.recipe.copy(marks = name)
            source.setRecipe(id, recipe)
            if (everyPage && source is DocumentSource) source.adjustAll(recipe)
            forget()
            onSaved()
        }
    }

    /** Saved or discarded: there is nothing left to come back to. */
    fun forget() {
        // In the scope of the app, as the screen is about to close; and after the last write, or it would come back.
        container.scope.launch(Dispatchers.IO) {
            writer.cancelAndJoin()
            container.drafts.delete(draftKey)
        }
    }

    fun copyAdjustments() {
        container.copied.value = recipe
        container.messages.post(R.string.editor_copied)
    }

    companion object {
        const val DEFAULT_THICKNESS = 0.006f

        /** The colours of the app as inks, deep enough for paper; then black and white. A mark keeps its own. */
        val MARK_COLORS = listOf(
            0xFFAB4C5B.toInt(),
            0xFFF0AB53.toInt(),
            0xFF007A54.toInt(),
            0xFF3F69B5.toInt(),
            0xFF705DB3.toInt(),
            0xFF1C1B1F.toInt(),
            0xFFF4F1EA.toInt(),
        )
    }
}
