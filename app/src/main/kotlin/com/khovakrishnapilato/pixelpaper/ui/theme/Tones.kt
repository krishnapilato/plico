package com.khovakrishnapilato.pixelpaper.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Google's own colours, as its apps use them, each drawn a little towards the blue of Plico (Material's
 * harmonize) and taken at the tones of the dark scheme: 80 for [color], 30 for [container], 20 for [onColor].
 * The blue comes out as the primary itself.
 */
data class Tone(val color: Color, val container: Color, val onColor: Color)

object Tones {
    val Blue = Tone(Color(0xFFADC6FF), Color(0xFF2B4678), Color(0xFF102F60))
    val Violet = Tone(Color(0xFFCCBDFF), Color(0xFF4A3E76), Color(0xFF33275E))
    val Rose = Tone(Color(0xFFFFB2BA), Color(0xFF72333C), Color(0xFF561D27))
    val Sage = Tone(Color(0xFF8ED5B1), Color(0xFF005237), Color(0xFF003825))
    val Ochre = Tone(Color(0xFFF8BB71), Color(0xFF663E00), Color(0xFF472A00))
    val Teal = Tone(Color(0xFF8DCFF2), Color(0xFF004D67), Color(0xFF003548))

    /** In this order the neighbours on the table never share a colour. */
    val All = listOf(Blue, Sage, Violet, Ochre, Teal, Rose)
}
