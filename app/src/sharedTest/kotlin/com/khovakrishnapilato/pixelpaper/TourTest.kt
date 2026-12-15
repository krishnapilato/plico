package com.khovakrishnapilato.pixelpaper

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The only time the app speaks first. */
@RunWith(AndroidJUnit4::class)
class TourTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val phone = Phone(rule)

    @get:Rule
    val rules = rule.opened(phone, tour = true)

    @Test
    fun theFirstTimeThereIsATour() = with(phone) {
        listOf(
            R.string.tutorial_1_title,
            R.string.tutorial_2_title,
            R.string.tutorial_3_title,
            R.string.tutorial_4_title,
        ).forEach {
            sees(it)
            tap(R.string.tutorial_next)
        }
        sees(R.string.tutorial_5_title)
        tap(R.string.tutorial_start)
        sees(R.string.table_empty_title)
        until("remembered") { ask { settings.values.first() }.tutorialSeen }
    }

    @Test
    fun itCanBeSkipped() = with(phone) {
        tap(R.string.tutorial_skip)
        sees(R.string.table_empty_title)
        until("remembered") { ask { settings.values.first() }.tutorialSeen }
    }
}
