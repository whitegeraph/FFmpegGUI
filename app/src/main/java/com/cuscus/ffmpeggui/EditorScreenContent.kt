@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.cuscus.ffmpeggui

import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.Layout
import com.cuscus.ffmpeggui.ui.theme.LocalAppSettings
import com.cuscus.ffmpeggui.settings.ThemeMode
import com.cuscus.ffmpeggui.effects.leadMs
import com.cuscus.ffmpeggui.core.model.VideoHdr
import com.cuscus.ffmpeggui.core.model.Watermark
import com.cuscus.ffmpeggui.ui.theme.appColorScheme
import com.cuscus.ffmpeggui.ui.theme.onBlack
import android.net.Uri
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.runtime.produceState
import com.cuscus.ffmpeggui.core.model.ColorSettings
import com.cuscus.ffmpeggui.core.preview.combineColorMatrices
import com.cuscus.ffmpeggui.core.preview.eqMatrix
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.outlined.BookmarkAdd
import com.cuscus.ffmpeggui.stickers.stickerColours
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.cuscus.ffmpeggui.preview.silentEnds
import com.cuscus.ffmpeggui.core.model.Split
import com.cuscus.ffmpeggui.core.model.SplitMode
import com.cuscus.ffmpeggui.core.model.MetadataTags
import com.cuscus.ffmpeggui.core.model.AudioEncoding
import com.cuscus.ffmpeggui.core.model.AudioEffects
import com.cuscus.ffmpeggui.core.model.CanvasFit
import com.cuscus.ffmpeggui.core.model.CanvasRatio
import com.cuscus.ffmpeggui.core.model.FrameExtractionMode
import com.cuscus.ffmpeggui.core.model.GifSettings
import com.cuscus.ffmpeggui.core.model.Framerate
import com.cuscus.ffmpeggui.core.model.OutputFormat
import com.cuscus.ffmpeggui.core.model.Resolution
import com.cuscus.ffmpeggui.core.model.Rotation
import com.cuscus.ffmpeggui.core.model.TextOverlay
import com.cuscus.ffmpeggui.core.timeline.LaneSpan
import com.cuscus.ffmpeggui.core.timeline.TimeSpan
import com.cuscus.ffmpeggui.core.preview.SubtitleCue
import com.cuscus.ffmpeggui.core.model.CropRect
import com.cuscus.ffmpeggui.core.model.Effects
import com.cuscus.ffmpeggui.core.model.KeyProperty
import com.cuscus.ffmpeggui.core.model.Transition
import com.cuscus.ffmpeggui.core.model.transitionLengths
import com.cuscus.ffmpeggui.core.model.stackOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.cuscus.ffmpeggui.core.preview.frameRatio
import com.cuscus.ffmpeggui.core.preview.turnedRatio
import com.cuscus.ffmpeggui.core.timeline.Clip
import com.cuscus.ffmpeggui.core.timeline.Timeline
import com.cuscus.ffmpeggui.preview.outputClock
import androidx.compose.runtime.saveable.rememberSaveable
import com.cuscus.ffmpeggui.ui.expressive.ConnectedChoiceGroup
import com.cuscus.ffmpeggui.ui.expressive.MorphingPlayButton
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.cuscus.ffmpeggui.core.model.Keyframes
import com.cuscus.ffmpeggui.core.model.Keyframe
import com.cuscus.ffmpeggui.core.model.KeyEasing
import com.cuscus.ffmpeggui.core.model.EaseCurve
import com.cuscus.ffmpeggui.playback.Artwork
import com.cuscus.ffmpeggui.playback.NowPlaying
import com.cuscus.ffmpeggui.preview.PreviewSnapshot
import com.cuscus.ffmpeggui.ui.expressive.MorphingContainer
import kotlinx.coroutines.delay
import com.cuscus.ffmpeggui.settings.LandscapeLayout
import com.cuscus.ffmpeggui.core.preview.FrameStep
import com.cuscus.ffmpeggui.core.preview.StepClip
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull

/*
 * The editor's own layout, taken out of ConfigScreen so that the composable that holds the
 * editor's state is not also the one that builds every branch of its layout: that body had
 * grown to 371 registers and 24,966 code units, and the debug build's verifier refused the
 * class. Nothing here is new behaviour - the branches, their conditions and the pieces they
 * show are the ones that were there, moved whole.
 */

/** The editor around the picture: the bar, the preview, the controls and the tools. */
@androidx.compose.runtime.Composable
internal fun EditorScreenContent(
    previewFullscreen: Boolean,
    onExitFullscreen: () -> Unit,
    placingWatermark: Boolean,
    onLeavePlacement: () -> Unit,
    selectedTool: EditorTool?,
    panelHeaderPx: Int,
    panelContentPx: Int,
    topBar: @androidx.compose.runtime.Composable (Boolean?, Boolean) -> Unit,
    controls: @androidx.compose.runtime.Composable () -> Unit,
    movablePreview: @androidx.compose.runtime.Composable (androidx.compose.ui.Modifier) -> Unit,
    toolsPane: @androidx.compose.runtime.Composable (androidx.compose.ui.Modifier) -> Unit,
    panelArea: @androidx.compose.runtime.Composable (EditorTool, Boolean) -> Unit,
    timelineArea: @androidx.compose.runtime.Composable () -> Unit,
    playback: PreviewPlayback,
    onSeekFullscreen: (Long) -> Unit,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
) {
BoxWithConstraints(
    modifier = Modifier
        .fillMaxSize()
        .background(if (previewFullscreen) Color.Black else MaterialTheme.colorScheme.background),
) {
    // A window too low for the preview above the tools (a phone on its side)
    // puts them side by side. Measured without the keyboard, so that opening it
    // never switches layouts (which would take the focus away from the field).
    // Or always, on a screen wider than it is tall, when the settings put the player on a side.
    val landscape = maxWidth > maxHeight
    val landscapeLayout = LocalAppSettings.current.landscapeLayout
    val autoSides = landscape && maxHeight < EDITOR_TOOLS_HEIGHT + EDITOR_CHROME_HEIGHT + MIN_PREVIEW_HEIGHT
    val sideBySideNow = landscapeLayout.forcesSides(landscape) || autoSides
    // The way back to the usual layout, where it would change something (a tablet).
    val usualLayout = landscapeLayout.offersUsualLayout(landscape, autoSides)
    // A large screen (a tablet on its side, a monitor): the timeline across the whole
    // width at the bottom, the preview above it, and an open tool's panel beside the
    // preview, so that the timeline and the preview stay in sight while it is open.
    val studioNow = !sideBySideNow && maxWidth >= STUDIO_MIN_WIDTH && maxHeight >= STUDIO_MIN_HEIGHT
    // In full screen the layout stays the one it was entered from, whatever way the
    // phone is turned: the preview is never built again (it would start over).
    val layoutNow = sideBySideNow to studioNow
    val frozenLayout = remember(previewFullscreen) { layoutNow }
    val (sideBySide, studio) = if (previewFullscreen) frozenLayout else layoutNow
    val full = previewFullscreen
    // Side by side, the player is on the left unless the settings put it on the right.
    val playerRight = sideBySide && landscapeLayout == LandscapeLayout.PLAYER_RIGHT
    // The switch shows on a landscape screen, saying where the player is now.
    val playerSide = if (landscape) playerRight else null
    if (studio) {
        val motion = MaterialTheme.motionScheme
        val panelWidth = (maxWidth * SIDE_PANEL_SHARE).coerceIn(SIDE_PANEL_MIN_WIDTH, SIDE_PANEL_MAX_WIDTH)
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            if (!full && !placingWatermark) topBar(playerSide, usualLayout)
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    movablePreview(Modifier.weight(1f).fillMaxWidth())
                    if (!full && !placingWatermark) controls()
                }
                if (!full) AnimatedContent(
                    targetState = selectedTool,
                    transitionSpec = {
                        (slideInHorizontally(motion.defaultSpatialSpec()) { it / 3 } + fadeIn(motion.defaultEffectsSpec())) togetherWith
                                fadeOut(motion.fastEffectsSpec()) using SizeTransform(clip = false)
                    },
                    contentAlignment = Alignment.TopEnd,
                    label = "sidePanel",
                    modifier = Modifier.fillMaxHeight(),
                ) { tool ->
                    if (tool != null) {
                        Box(modifier = Modifier.width(panelWidth).fillMaxHeight().padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)) {
                            panelArea(tool, true)
                        }
                    }
                }
            }
            if (!full) Box(modifier = Modifier.fillMaxWidth().height(EDITOR_TOOLS_HEIGHT)) { timelineArea() }
        }
    } else if (sideBySide) {
        // The player keeps its place in the composition, so it is never built again
        // (it would start over) when it changes side: only where it is laid changes.
        SideBySide(
            playerRight = playerRight,
            toolsShown = !full,
            modifier = Modifier.fillMaxSize().imePadding(),
            player = {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (!full && !placingWatermark) topBar(playerSide, usualLayout)
                    movablePreview(Modifier.weight(1f).fillMaxWidth())
                }
            },
            tools = {
                if (!full) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!placingWatermark) controls()
                        toolsPane(Modifier.fillMaxWidth().weight(1f))
                    }
                }
            },
        )
    } else {
        // An open panel grows to show all of its content, up to what leaves the
        // preview a usable size; the timeline and tool row keep their height.
        val density = LocalDensity.current
        val tallestTools = (maxHeight - EDITOR_CHROME_HEIGHT - MIN_PREVIEW_HEIGHT).coerceAtLeast(EDITOR_TOOLS_HEIGHT)
        val wantedTools = if (selectedTool == null || placingWatermark) {
            // Placing the box, the panel drops to its smallest: the video takes the rest.
            EDITOR_TOOLS_HEIGHT
        } else {
            (with(density) { (panelHeaderPx + panelContentPx).toDp() }.coerceAtLeast(PANEL_HEADER_HEIGHT) + 8.dp).coerceIn(EDITOR_TOOLS_HEIGHT, tallestTools)
        }
        val toolsHeight by animateDpAsState(
            targetValue = wantedTools,
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
            label = "toolsHeight",
        )
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            if (!full && !placingWatermark) topBar(playerSide, usualLayout)
            movablePreview(Modifier.weight(1f).fillMaxWidth())
            if (!full && !placingWatermark) controls()
            if (!full) {
                if (placingWatermark) {
                    // Placing owns the screen: the panel and the tool row are away and
                    // the tick is the only control, so the picture is as big as the
                    // phone allows while a finger is putting the box on it.
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        androidx.compose.material3.FilledIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                // The tick gives the screen back and keeps the box: the
                                // tool stays open, with its options, on the box just drawn.
                                onLeavePlacement()
                            },
                            shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.panel_done))
                        }
                    }
                } else {
                    toolsPane(Modifier.fillMaxWidth().height(toolsHeight))
                }
            }
        }
    }
    if (full) {
        FullscreenControls(
            playback = playback,
            onSeek = onSeekFullscreen,
            onExit = onExitFullscreen,
        )
    }
}
}
