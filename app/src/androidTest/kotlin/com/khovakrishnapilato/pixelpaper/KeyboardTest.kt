package com.khovakrishnapilato.pixelpaper

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real keyboard, sent away as people do: with the gesture to go back. */
@RunWith(AndroidJUnit4::class)
class KeyboardTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val phone = Phone(rule)
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @get:Rule
    val rules = rule.opened(phone)

    /** An emulator has the keys of the computer, and would show none of its own. */
    @Before
    fun shownAnyway() {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("settings put secure show_ime_with_hard_keyboard 1").close()
    }

    private fun shown(): Boolean = rule.runOnUiThread {
        ViewCompat.getRootWindowInsets(rule.activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
    }

    private fun sendAway() {
        phone.until("the keyboard") { shown() }
        phone.look()
        device.pressBack()
        phone.until("no keyboard") { !shown() }
    }

    @Test
    fun theSettingsComeBackWhenTheSearchIsLeft() = with(phone) {
        lay("Map")
        tap(R.string.table_search)
        seesNoMore(text(R.string.settings_title))
        sendAway()
        sees(R.string.settings_title)
        tap(R.string.settings_title)
        sees(R.string.storage_title)
    }

    @Test
    fun aNameIsKeptWhenTheKeyboardIsSentAway() = with(phone) {
        val id = ask { checkNotNull(library.gather(lay("One"), "Old name")) }
        tap("Document Old name")
        tap(R.string.action_rename)
        rule.onNode(hasSetTextAction()).performTextReplacement("Deed")
        sendAway()
        until("renamed") { ask { library.find(id) }?.title == "Deed" }
        sees(R.string.action_rename)
    }
}
