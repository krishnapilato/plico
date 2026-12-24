package com.khovakrishnapilato.pixelpaper.ui.table

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.files.FileFormat
import com.khovakrishnapilato.pixelpaper.ui.components.LocalOpenedItem

/**
 * Everything that brings a page to the table, under the thumb. A tap is the camera; held, what is already on the phone
 * jumps out of it, photographs or PDFs.
 */
@Composable
internal fun CameraMenu(
    visible: Boolean,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onCamera: () -> Unit,
    onPhotos: () -> Unit,
    onPdfs: (List<Uri>) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    val touch = remember { MutableInteractionSource() }
    val opened = LocalOpenedItem.current
    val held by touch.collectIsPressedAsState()
    // It gives under the finger: a hint that holding does something.
    val pressed by animateFloatAsState(
        if (held ||
            open
        ) {
            PRESSED
        } else {
            1f
        },
        motion.defaultSpatialSpec(),
        label = "pressed",
    )
    val pdfs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), onPdfs)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Jumping(visible && open, R.drawable.ic_pdf, R.string.table_import_pdf, fromBelow = 2) {
            onOpenChange(false)
            pdfs.launch(arrayOf(FileFormat.PDF.mimeType))
        }
        Jumping(visible && open, R.drawable.ic_photos, R.string.table_import_photos, fromBelow = 1) {
            onOpenChange(false)
            onPhotos()
        }
        AnimatedVisibility(
            visible = visible,
            // Below the edge of the screen, and back.
            enter = slideInVertically(motion.defaultSpatialSpec()) { it * 2 } + fadeIn(motion.defaultEffectsSpec()),
            exit = slideOutVertically(motion.fastSpatialSpec()) { it * 2 } + fadeOut(motion.fastEffectsSpec()),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .onGloballyPositioned { opened.button = it.boundsInRoot() }
                    .size(CAMERA_SIZE)
                    // Flat and bright: the one thing on the table in full colour, with no shadow or glow.
                    .clip(RoundedCornerShape(CAMERA_CORNER))
                    .background(scheme.primary)
                    .combinedClickable(
                        interactionSource = touch,
                        indication = ripple(),
                        role = Role.Button,
                        onLongClickLabel = stringResource(R.string.table_add),
                        onLongClick = { onOpenChange(true) },
                        onClick = {
                            onOpenChange(false)
                            onCamera()
                        },
                    )
                    .testTag("camera"),
            ) {
                Icon(
                    painterResource(R.drawable.ic_camera),
                    stringResource(R.string.table_camera),
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(FloatingActionButtonDefaults.MediumIconSize).graphicsLayer {
                        scaleX = pressed
                        scaleY = pressed
                    },
                )
            }
        }
    }
}

/** An icon that says it all, coming out of the camera from as many places below as it stands above it. */
@Composable
private fun Jumping(
    visible: Boolean,
    @DrawableRes icon: Int,
    @StringRes label: Int,
    fromBelow: Int,
    onClick: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it * fromBelow } +
            scaleIn(motion.defaultSpatialSpec(), initialScale = SMALL) + fadeIn(motion.fastEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it * fromBelow } +
            scaleOut(motion.fastSpatialSpec(), targetScale = SMALL) + fadeOut(motion.fastEffectsSpec()),
    ) {
        FloatingActionButton(
            onClick = onClick,
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        ) {
            Icon(painterResource(icon), stringResource(label))
        }
    }
}

private val CAMERA_SIZE = 80.dp
internal val CAMERA_CORNER = 20.dp

private const val PRESSED = 0.86f
private const val SMALL = 0.4f
