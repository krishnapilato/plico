package com.khovakrishnapilato.pixelpaper.ui.settings

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** As at the end of a film: the names go by on their own, a finger holds them, and each one opens its license. */
@Composable
fun CreditsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var reading by rememberSaveable { mutableStateOf<License?>(null) }
    val scroll = rememberScrollState()
    var held by remember { mutableStateOf(false) }
    Roll(scroll, held || reading != null)
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_licenses)) },
                navigationIcon = { ActionIcon(R.drawable.ic_back, R.string.action_back, onBack) },
            )
        },
    ) { padding ->
        BoxWithConstraints(
            Modifier.padding(padding).fadedEdges(MaterialTheme.colorScheme.surface).holding { held = it },
        ) {
            val screen = maxHeight
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = 24.dp),
            ) {
                Opening(Modifier.heightIn(min = screen * OPENING))
                Part.entries.groupBy { it.role }.forEach { (role, parts) -> Role(role, parts) { reading = it } }
                Card(Modifier.heightIn(min = screen)) {
                    Text(
                        stringResource(R.string.credits_end),
                        style = MaterialTheme.typography.displaySmall,
                    )
                }
            }
        }
    }
    reading?.let { LicenseSheet(it) { reading = null } }
}

/**
 * Goes by itself unless animations are off or the screen is read aloud: then it is a page like any other. It moves the
 * page without taking hold of it: a running scroll would spend the first tap on stopping, and open no license.
 */
@Composable
private fun Roll(scroll: ScrollState, held: Boolean) {
    val context = LocalContext.current
    val speed = with(LocalDensity.current) { SPEED.toPx() }
    LaunchedEffect(held) {
        val still = coroutineContext[MotionDurationScale]?.scaleFactor == 0f
        if (held || still || context.readsAloud()) return@LaunchedEffect
        delay(PAUSE_MILLIS)
        var last = withFrameNanos { it }
        while (scroll.canScrollForward) {
            // A finger that flings keeps the lead.
            snapshotFlow { scroll.isScrollInProgress }.first { !it }
            withFrameNanos { now ->
                scroll.dispatchRawDelta(speed * ((now - last) / NANOS).coerceAtMost(LONGEST_FRAME))
                last = now
            }
        }
    }
}

/** True while a finger is down, wherever it goes. */
private fun Modifier.holding(onHold: (Boolean) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onHold(true)
        try {
            do {
                val down = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
            } while (down)
        } finally {
            onHold(false)
        }
    }
}

private fun Context.readsAloud() = getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        modifier = modifier.fillMaxWidth(),
    ) { content() }
}

@Composable
private fun Opening(modifier: Modifier = Modifier) = Card(modifier) {
    // The icon as the launcher shows it: its sheets, in their colours, on white.
    Image(
        painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier.size(88.dp).background(Color.White, CircleShape),
    )
    Text(
        stringResource(R.string.credits_author),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
    )
    Text(stringResource(R.string.settings_author_body), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.credits_body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Role(@StringRes role: Int, parts: List<Part>, onRead: (License) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 56.dp)) {
        Text(
            stringResource(role),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        )
        parts.forEach { part ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClickLabel = stringResource(R.string.credits_read)) { onRead(part.license) }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(part.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    part.owner,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The whole text, kept in the app: it can be read without a connection, as everything here. */
@Composable
private fun LicenseSheet(license: License, onDismiss: () -> Unit) {
    val resources = LocalResources.current
    val text = remember(license) {
        resources.openRawResource(license.text).bufferedReader().use { it.readText() }.reflowed()
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Text(license.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Written for a page eighty letters wide: the lines of a paragraph are joined, and the phone breaks them again. */
internal fun String.reflowed(): String = split(Regex("\\n\\s*\\n")).joinToString("\n\n") { paragraph ->
    val lines = paragraph.lines().map(String::trim).filter(String::isNotEmpty)
    // Short lines, such as a title or a copyright, were broken on purpose.
    if (lines.all { it.length < SHORT }) lines.joinToString("\n") else lines.joinToString(" ")
}

private fun Modifier.fadedEdges(surface: Color) = drawWithContent {
    drawContent()
    val edge = EDGE.toPx()
    drawRect(Brush.verticalGradient(listOf(surface, Color.Transparent), endY = edge))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, surface), startY = size.height - edge))
}

private enum class License(val title: String, @param:RawRes val text: Int) {
    APACHE("Apache License 2.0", R.raw.license_apache),
    BSD("BSD 3-Clause License", R.raw.license_bsd),
    MIT("MIT License", R.raw.license_mit),
}

/** What is inside the app. After adding a library: `./gradlew :app:dependencies`, and its name goes here. */
private enum class Part(
    @param:StringRes val role: Int,
    val title: String,
    val owner: String = ANDROIDX,
    val license: License = License.APACHE,
) {
    COMPOSE(R.string.credits_screen, "Jetpack Compose"),
    MATERIAL(R.string.credits_screen, "Material 3"),
    NAVIGATION(R.string.credits_screen, "Navigation 3"),
    ANDROIDX_REST(R.string.credits_screen, "Activity, Browser, Core, Lifecycle, Window"),
    CAMERAX(R.string.credits_camera, "CameraX"),
    EXIF(R.string.credits_camera, "ExifInterface"),
    LIBYUV(R.string.credits_camera, "LibYuv", "The LibYuv Project Authors", License.BSD),
    INK(R.string.credits_pen, "Ink"),
    COIL(R.string.credits_pictures, "Coil", "Coil Contributors"),
    ACCOMPANIST(R.string.credits_pictures, "Accompanist", GOOGLE),
    ROOM(R.string.credits_archive, "Room and SQLite"),
    PAGING(R.string.credits_archive, "Paging"),
    DATASTORE(R.string.credits_archive, "DataStore"),
    OKIO(R.string.credits_archive, "Okio", "Square, Inc."),
    PROTOBUF(R.string.credits_archive, "Protocol Buffers", GOOGLE, License.BSD),
    SYMBOLS(R.string.credits_signs, "Material Symbols", GOOGLE),
    KOTLIN(R.string.credits_language, "Kotlin", JETBRAINS),
    KOTLINX(R.string.credits_language, "Coroutines, Serialization, AtomicFU", JETBRAINS),
    MULTIPLATFORM(R.string.credits_language, "Compose Multiplatform", "JetBrains"),
    STARTUP(R.string.credits_behind, "ProfileInstaller, Startup, Tracing"),
    GUAVA(R.string.credits_behind, "Guava, Dagger, AutoValue, Error Prone, JSR 305", GOOGLE),
    INJECT(R.string.credits_behind, "Jakarta Inject", "Eclipse Foundation"),
    JSPECIFY(R.string.credits_behind, "JSpecify", "The JSpecify Authors"),
    CHECKER(R.string.credits_behind, "Checker Framework", "Checker Framework developers", License.MIT),
}

private const val ANDROIDX = "The Android Open Source Project"
private const val GOOGLE = "Google"
private const val JETBRAINS = "JetBrains and Kotlin contributors"

/** Of the window, before the first names: they are already coming up from below. */
private const val OPENING = 0.8f
private const val PAUSE_MILLIS = 1500L
private const val NANOS = 1_000_000_000f

/** In seconds: after a stumble it goes on from there, it does not jump. */
private const val LONGEST_FRAME = 0.05f
private const val SHORT = 60
private val EDGE: Dp = 72.dp

/** In a second. */
private val SPEED: Dp = 46.dp
