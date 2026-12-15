package com.khovakrishnapilato.pixelpaper.ui.document

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khovakrishnapilato.pixelpaper.AppContainer
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.db.ItemEntity
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.db.PageEntity
import com.khovakrishnapilato.pixelpaper.data.files.FileFormat
import com.khovakrishnapilato.pixelpaper.data.files.TooLargeException
import com.khovakrishnapilato.pixelpaper.media.PdfPages
import com.khovakrishnapilato.pixelpaper.media.PdfWeight
import com.khovakrishnapilato.pixelpaper.media.Step
import com.khovakrishnapilato.pixelpaper.media.writeJpeg
import com.khovakrishnapilato.pixelpaper.state.Delivery
import com.khovakrishnapilato.pixelpaper.state.Message
import com.khovakrishnapilato.pixelpaper.state.UiText
import com.khovakrishnapilato.pixelpaper.ui.formatDate
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Null while the first answer is on its way; [Gone] when the document is not there any more. */
sealed interface DocumentState {
    data object Gone : DocumentState

    data class Open(val item: ItemEntity, val pages: List<PageEntity>) : DocumentState
}

class DocumentViewModel(private val container: AppContainer, private val id: Long) :
    ViewModel(container.guardedScope()) {
    private val library = container.library

    val state: StateFlow<DocumentState?> = combine(library.item(id), library.pages(id)) { item, pages ->
        if (item == null || item.deletedAt != null) DocumentState.Gone else DocumentState.Open(item, pages)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), null)

    /** The weight of the PDF a document makes, as it is and lighter; worked out again when its pages change. */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val weight: StateFlow<PdfWeight?> = library.pages(id)
        .map { pages -> pages.map { File(it.path) to it.recipe } }
        .distinctUntilChanged()
        .debounce(WEIGHT_DELAY_MILLIS)
        .mapLatest { pages ->
            try {
                container.exporter.estimate(pages)
            } catch (_: IOException) {
                null
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), null)

    /** The PDF is made lighter: smaller pictures, compressed more. */
    var lighter by mutableStateOf(false)

    fun rename(title: String) {
        viewModelScope.launch { library.rename(id, title) }
    }

    fun reorder(pageIds: List<Long>) {
        viewModelScope.launch { library.reorder(id, pageIds) }
    }

    fun trash() {
        val ids = listOf(id)
        viewModelScope.launch {
            library.trash(ids)
            container.messages.post(
                Message(UiText.Counted(R.plurals.moved_to_trash, 1)) { library.restore(ids) },
            )
        }
    }

    /**
     * The pages of a PDF as pictures in a new document, which can be edited, reordered and redacted. The PDF stays as
     * it is; text in the pages can no longer be selected.
     */
    fun openPages(item: ItemEntity, onOpened: (Long) -> Unit) {
        val path = item.path ?: return
        container.work.start(
            label = R.string.document_opening_pages,
            onDone = onOpened,
        ) { report ->
            withContext(Dispatchers.IO) {
                if (item.pageCount > Limits.MAX_PAGES) throw TooLargeException()
                container.files.requireSpace(item.sizeBytes * SPACE_FACTOR)
                val pages = mutableListOf<File>()
                try {
                    repeat(item.pageCount) { index ->
                        ensureActive()
                        report(Step(index + 1, item.pageCount))
                        pages += container.files.newIncoming(FileFormat.JPEG.extension)
                        draw(File(path), index, pages.last())
                    }
                    library.albumOf(pages, item.title.ifEmpty { formatDate(item.createdAt) })
                } finally {
                    // Those that became originals are no longer here; the others are not left to fill the phone.
                    pages.forEach { it.delete() }
                }
            }
        }
    }

    private fun draw(pdf: File, index: Int, target: File) {
        val bitmap = PdfPages.render(pdf, index, Limits.PDF_PAGE_PIXELS)
        try {
            target.outputStream().use { bitmap.writeJpeg(it, PAGE_QUALITY) }
        } finally {
            bitmap.recycle()
        }
    }

    fun share(item: ItemEntity) = write(item) { Delivery.Share(listOf(it)) }

    fun save(item: ItemEntity) = write(item) { Delivery.Save(it) }

    fun print(item: ItemEntity) = write(item) { Delivery.Print(it, nameOf(item)) }

    private fun write(item: ItemEntity, deliver: (File) -> Delivery) {
        container.work.start(
            label = R.string.work_creating,
            minimumMillis = Limits.LOADING_MILLIS,
            onDone = { container.handover.offer(deliver(it)) },
        ) { report -> container.exporter.export(item, nameOf(item), lighter && item.kind == ItemKind.ALBUM, report) }
    }

    private fun nameOf(item: ItemEntity): String = item.title.ifEmpty { formatDate(item.createdAt) }

    private companion object {
        const val STOP_MILLIS = 5_000L
        const val PAGE_QUALITY = 95
        const val SPACE_FACTOR = 4
        const val WEIGHT_DELAY_MILLIS = 600L
    }
}
