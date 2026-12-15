package com.khovakrishnapilato.pixelpaper

import com.khovakrishnapilato.pixelpaper.ui.settings.callHome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the app says about itself, asked to the only one who can answer: Android. */
class PrivacyTest {
    @Test
    fun androidRefusesTheNetwork() {
        val answer = runBlocking { callHome() }
        assertTrue("Android answered $answer", "Permission denied" in answer)
    }
}
