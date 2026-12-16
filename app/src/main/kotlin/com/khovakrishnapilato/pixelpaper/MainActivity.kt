package com.khovakrishnapilato.pixelpaper

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.khovakrishnapilato.pixelpaper.ui.Intro
import com.khovakrishnapilato.pixelpaper.ui.PixelPaperRoot
import com.khovakrishnapilato.pixelpaper.ui.theme.PixelPaperTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val dark = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        super.onCreate(savedInstanceState)
        val container = (application as PixelPaperApp).container
        // The system splash only shows the white circle: the intro takes over at once, at the same place.
        splashScreen.setOnExitAnimationListener { it.remove() }
        setContent {
            PixelPaperTheme {
                // Once per start: turning the phone does not play it again.
                var intro by rememberSaveable { mutableStateOf(true) }
                Box {
                    PixelPaperRoot(container)
                    if (intro) Intro(container.ready, onDone = { intro = false })
                }
            }
        }
    }
}
