package com.khovakrishnapilato.pixelpaper.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until

internal val targetAppId: String
    get() = checkNotNull(InstrumentationRegistry.getArguments().getString("targetAppId")) { "targetAppId is not set" }

private const val WAIT_MILLIS = 5_000L
private const val MARGIN_SHARE = 5

/** Opens the app and gets past the tour, which is only there on a fresh install. */
internal fun MacrobenchmarkScope.openTable() {
    startActivityAndWait()
    device.wait(Until.findObject(By.text("Skip")), WAIT_MILLIS / 2)?.click()
    device.wait(Until.hasObject(By.desc("Settings")), WAIT_MILLIS)
}

/** With an empty library there is no grid to scroll, and the journey is only the way in. */
internal fun MacrobenchmarkScope.scrollTable() {
    // Found again before every fling: the header that slides away redraws the grid under the old handle.
    fun fling(direction: Direction) {
        // The tallest of what scrolls: the row of filters scrolls too, but sideways.
        device.wait(Until.hasObject(By.scrollable(true)), WAIT_MILLIS / 2)
        val grid = device.findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() } ?: return
        grid.setGestureMargin(device.displayWidth / MARGIN_SHARE)
        try {
            grid.fling(direction)
        } catch (_: StaleObjectException) {
            return
        }
        device.waitForIdle()
    }
    repeat(2) { fling(Direction.DOWN) }
    fling(Direction.UP)
}

internal fun MacrobenchmarkScope.visitSettings() {
    device.findObject(By.desc("Settings"))?.click()
    device.wait(Until.hasObject(By.text("Free up space")), WAIT_MILLIS)
    device.pressBack()
    device.wait(Until.hasObject(By.desc("Settings")), WAIT_MILLIS)
}

/** The search pill and the filters under it: the parts of the table every visit goes through. */
internal fun MacrobenchmarkScope.searchTable() {
    device.findObject(By.text("Search in Plico"))?.click()
    device.waitForIdle()
    device.findObject(By.focused(true))?.text = "deed"
    device.waitForIdle()
    device.pressBack()
    device.pressBack()
    device.wait(Until.hasObject(By.desc("Settings")), WAIT_MILLIS)
    listOf("Photos", "Documents", "All").forEach { filter ->
        device.findObject(By.text(filter))?.click()
        device.waitForIdle()
    }
}
