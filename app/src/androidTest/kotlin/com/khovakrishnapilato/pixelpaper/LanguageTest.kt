package com.khovakrishnapilato.pixelpaper

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Android keeps the language and hands it back to the screen: only a real one answers. */
@RunWith(AndroidJUnit4::class)
class LanguageTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val phone = Phone(rule)

    @get:Rule
    val rules = rule.opened(phone)

    @Test
    fun theAppSpeaksItalianAndBack() = with(phone) {
        tap("Settings")
        tap("Language")
        tap("Italiano")
        sees("Lingua")
        tap("English")
        sees("Language")
    }
}
