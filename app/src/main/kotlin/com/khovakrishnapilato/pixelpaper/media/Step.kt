package com.khovakrishnapilato.pixelpaper.media

/**
 * Where a long job is: the page in hand, of how many, and the sheet itself when there is one to show. [together] are
 * the first sheets of a job that takes them all at once.
 */
data class Step(
    val done: Int,
    val total: Int,
    val sheet: Thumbnail? = null,
    val together: List<Thumbnail> = emptyList(),
)

/** How a job says it. It may wait, so that the pages of a quick job can still be seen going by. */
typealias Report = suspend (Step) -> Unit
