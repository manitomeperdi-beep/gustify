/**
 * Gustify, based on Metrolist (C) 2026
 * Licensed under GPL-3.0
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.cd_playback_position
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.more_lyrics_options
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.repeat_mode_all
import com.metrolist.shared.generated.resources.repeat_mode_off
import com.metrolist.shared.generated.resources.repeat_mode_one
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.switch_to_audio
import com.metrolist.shared.generated.resources.switch_to_video
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.playback.SoundTrail
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.hasPreviousTrack
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LocalReadAheadLyrics
import com.metrolist.shared.ui.components.nextArtworkUrl
import com.metrolist.shared.ui.components.previousArtworkUrl
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.viewmodels.PlayerViewModel
import com.metrolist.shared.viewmodels.PlayerViewModel.PlayerUiState
import com.metrolist.shared.viewmodels.PlayerViewModel.SongUiModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.max

private val Night = Color(0xFF0C0C0C)
private val Soft = Color.White.copy(alpha = 0.72f)
private val LyricsCardHeight = 64.dp
private val TopBarHeight = 56.dp

/** Space the title, seek bar and controls need under the cover. */
private val ControlsHeight = 256.dp

/** Speed, in player heights per second, that opens or closes the lyrics regardless of the distance dragged. */
private const val LYRICS_FLING = 0.6f

/** Darkens an artwork color to a fixed brightness, so white text always reads on it. */
internal fun artworkTone(
    color: Color,
    brightness: Float,
): Color {
    val luma = 0.3f * color.red + 0.59f * color.green + 0.11f * color.blue
    if (luma <= 0.01f) return Color(brightness, brightness, brightness)
    val scale = brightness / luma
    return Color(
        red = (color.red * scale).coerceIn(0f, 1f),
        green = (color.green * scale).coerceIn(0f, 1f),
        blue = (color.blue * scale).coerceIn(0f, 1f),
    )
}

/** Portrait phone player: real artwork edge to edge, white controls and a lyrics card pulled up from the bottom. */
@Composable
internal fun GustifyPlayer(
    viewModel: PlayerViewModel,
    uiState: PlayerUiState,
    song: SongUiModel?,
    isPlaying: Boolean,
    isLoading: Boolean,
    isLiked: Boolean,
    duration: Long,
    canControl: Boolean,
    isCasting: Boolean,
    isBuffering: Boolean,
    artworkSwipeEnabled: Boolean,
    artworkSwipeSensitivity: Float,
    replacementArtworkReady: Boolean,
    artworkCrossfade: PlayerArtworkCrossfade,
    showVideoButton: Boolean,
    isVideoActive: Boolean,
    isVideoResolving: Boolean,
    showVideoSurface: Boolean,
    coverVideo: (@Composable (Modifier) -> Unit)?,
    videoSurface: (@Composable (Modifier) -> Unit)?,
    lyricsOffsetEditor: (@Composable () -> Unit)?,
    onToggleVideo: () -> Unit,
    onToggleLike: () -> Unit,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowMenu: () -> Unit,
    onShowLyricsMenu: () -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberMetrolistHaptics()
    val switchToVideoText = stringResource(Res.string.switch_to_video)
    val queueText = stringResource(Res.string.queue)
    val lyricsText = stringResource(Res.string.lyrics)
    val scope = rememberCoroutineScope()
    val base by animateColorAsState(artworkTone(uiState.dominantColor, 0.18f), tween(600), label = "coverTone")
    val card by animateColorAsState(artworkTone(uiState.dominantColor, 0.2f), tween(600), label = "lyricsTone")

    // 0 is the card resting at the bottom, 1 is the lyrics covering the player.
    val lyricsOpen = remember { Animatable(if (uiState.isLyricsVisible) 1f else 0f) }
    var draggingLyrics by remember { mutableStateOf(false) }

    suspend fun settleLyrics(
        open: Boolean,
        velocity: Float,
    ) {
        lyricsOpen.animateTo(
            if (open) 1f else 0f,
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f),
            initialVelocity = velocity,
        )
    }
    LaunchedEffect(uiState.isLyricsVisible) {
        val target = if (uiState.isLyricsVisible) 1f else 0f
        if (!draggingLyrics && lyricsOpen.targetValue != target) settleLyrics(uiState.isLyricsVisible, lyricsOpen.velocity)
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // Lives on the still parent: a node that moves with the finger would measure no movement.
            .pointerInput(viewModel) {
                val tracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    tracker.resetTracking()
                    tracker.addPointerInputChange(down)
                    var overSlop = 0f
                    val start =
                        awaitVerticalTouchSlopOrCancellation(down.id) { change, amount ->
                            // With the lyrics closed, a downward drag belongs to the sheet that collapses the player.
                            if (amount < 0f || lyricsOpen.value > 0f) {
                                overSlop = amount
                                change.consume()
                            }
                        } ?: return@awaitEachGesture
                    val travel = size.height.toFloat().coerceAtLeast(1f)
                    draggingLyrics = true
                    var value = (lyricsOpen.value - overSlop / travel).coerceIn(0f, 1f)
                    var released = false
                    try {
                        scope.launch { lyricsOpen.snapTo(value) }
                        released =
                            verticalDrag(start.id) { change ->
                                tracker.addPointerInputChange(change)
                                value = (value - change.positionChange().y / travel).coerceIn(0f, 1f)
                                change.consume()
                                val target = value
                                scope.launch { lyricsOpen.snapTo(target) }
                            }
                    } finally {
                        val velocity = if (released) -tracker.calculateVelocity().y / travel else 0f
                        val open =
                            when {
                                velocity > LYRICS_FLING -> true
                                velocity < -LYRICS_FLING -> false
                                else -> value > 0.5f
                            }
                        scope.launch { settleLyrics(open, velocity) }
                        viewModel.setLyricsVisible(open)
                        draggingLyrics = false
                    }
                }
            },
    ) {
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val peek = LyricsCardHeight + bottomInset
        val coverHeight = minOf(maxWidth, (maxHeight - peek - topInset - TopBarHeight - ControlsHeight).coerceAtLeast(120.dp))
        val fadeStart = ((topInset + TopBarHeight + coverHeight) / maxHeight).coerceIn(0.2f, 0.85f)

        Box(
            Modifier
                .fillMaxSize()
                .background(Night)
                .drawBehind { drawRect(Brush.verticalGradient(0f to base, fadeStart to base, 1f to Night)) },
        )

        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - lyricsOpen.value * 0.06f
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - lyricsOpen.value * 0.7f
                    transformOrigin = TransformOrigin(0.5f, 0.2f)
                }.statusBarsPadding()
                .padding(bottom = peek),
        ) {
            Row(
                Modifier.fillMaxWidth().height(TopBarHeight).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlainButton(MetrolistIcons.Rounded.KeyboardArrowDown, stringResource(Res.string.collapse), onClick = onClose)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.now_playing), color = Soft, fontSize = 12.sp, lineHeight = 15.sp)
                    Text(
                        uiState.queueTitle.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PlainButton(MetrolistIcons.Rounded.MoreVert, stringResource(Res.string.more_options), onClick = onShowMenu)
            }

            ArtworkSwipeBox(
                enabled = artworkSwipeEnabled,
                sensitivity = artworkSwipeSensitivity,
                canNavigatePrevious = uiState.hasPreviousTrack(),
                canNavigateNext = uiState.canSkipNext,
                previousArtworkUrl = uiState.previousArtworkUrl(),
                nextArtworkUrl = uiState.nextArtworkUrl(),
                trackKey =
                    uiState.queueItems.getOrNull(uiState.currentQueueIndex)?.id?.let { id ->
                        "$id#${uiState.queueEntryKeys.getOrNull(uiState.currentQueueIndex)}"
                    },
                trackArtworkUrl = uiState.queueItems.getOrNull(uiState.currentQueueIndex)?.thumbnail,
                replacementArtworkReady = replacementArtworkReady,
                currentPositionFlow = viewModel.currentPosition,
                playbackTrackKey = viewModel::currentTrackKey,
                onPrevious = viewModel::previousTrack,
                onNext = viewModel::nextTrack,
                paneSpacing = 0.dp,
                modifier = Modifier.fillMaxWidth().height(coverHeight).clipToBounds(),
                adjacentArtwork = { url ->
                    Box(Modifier.fillMaxSize()) {
                        AsyncImage(
                            url = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        CoverFade(base)
                    }
                },
                overlay = {},
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (showVideoButton && !isVideoActive && !isVideoResolving) {
                                Modifier.clickable(
                                    interactionSource = null,
                                    indication = null,
                                    onClickLabel = switchToVideoText,
                                    onClick = onToggleVideo,
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (!showVideoSurface) {
                        CrossfadeArtwork(
                            animate = LocalPlayerContentActive.current,
                            currentUrl = song?.displayThumbnail,
                            nextUrl = artworkCrossfade.nextArtworkUrl,
                            progress = artworkCrossfade.progressProvider,
                            contentDescription = song?.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        coverVideo?.invoke(Modifier.fillMaxSize())
                    }
                    videoSurface?.invoke(Modifier.fillMaxSize())
                    if (!showVideoSurface) CoverFade(base)
                }
            }

            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            song?.title.orEmpty(),
                            color = Color.White,
                            fontSize = 22.sp,
                            lineHeight = 27.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = song?.albumId != null) { song?.albumId?.let(onNavigateToAlbum) },
                        )
                        PlayerArtistLine(
                            artists = song?.artists,
                            isExplicit = song?.isExplicit == true,
                            onNavigateToArtist = onNavigateToArtist,
                            iterations = 0,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = Soft,
                            modifier = Modifier,
                        )
                    }
                    if (showVideoButton) {
                        if (isVideoResolving) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            }
                        } else {
                            PlainButton(
                                if (isVideoActive) MetrolistIcons.Outlined.Headphones else MetrolistIcons.Outlined.SmartDisplay,
                                if (isVideoActive) stringResource(Res.string.switch_to_audio) else switchToVideoText,
                                onClick = onToggleVideo,
                            )
                        }
                    }
                    PlainButton(
                        if (isLiked) MetrolistIcons.Rounded.Favorite else MetrolistIcons.Rounded.FavoriteBorder,
                        stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
                    ) {
                        haptics.toggle(!isLiked)
                        onToggleLike()
                    }
                }

                TrailSeekBar(viewModel, song?.id, duration, canSeek = canControl && !uiState.isLive)

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlainButton(
                        MetrolistIcons.Rounded.Shuffle,
                        stringResource(Res.string.shuffle),
                        enabled = canControl,
                        marked = uiState.isShuffleOn,
                    ) {
                        haptics.perform(HapticEvent.PRESS)
                        viewModel.toggleShuffle()
                    }
                    PlainButton(
                        MetrolistIcons.Rounded.SkipPrevious,
                        stringResource(Res.string.previous),
                        enabled = canControl,
                        iconSize = 40.dp,
                        size = 56.dp,
                    ) {
                        haptics.perform(HapticEvent.PRESS)
                        viewModel.previous()
                    }
                    PlayButton(isPlaying, isLoading, 66.dp, enabled = canControl) { viewModel.togglePlayPause() }
                    PlainButton(
                        MetrolistIcons.Rounded.SkipNext,
                        stringResource(Res.string.next),
                        enabled = canControl,
                        iconSize = 40.dp,
                        size = 56.dp,
                    ) {
                        haptics.perform(HapticEvent.PRESS)
                        viewModel.next()
                    }
                    // Player repeat modes: 0 off, 1 one song, 2 the whole queue.
                    PlainButton(
                        if (uiState.repeatMode == 1) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
                        stringResource(
                            when (uiState.repeatMode) {
                                1 -> Res.string.repeat_mode_one
                                2 -> Res.string.repeat_mode_all
                                else -> Res.string.repeat_mode_off
                            },
                        ),
                        enabled = canControl,
                        marked = uiState.repeatMode != 0,
                    ) {
                        haptics.perform(HapticEvent.PRESS)
                        viewModel.toggleRepeat()
                    }
                }

                val next = uiState.queueItems.getOrNull(uiState.currentQueueIndex + 1)?.title
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable(role = Role.Button, onClickLabel = queueText, onClick = onOpenQueue),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (next != null) "${stringResource(Res.string.up_next)}: $next" else queueText,
                        color = Soft,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Icon(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, null, Modifier.size(22.dp), tint = Color.White)
                }
            }
        }

        val lyricsShown by remember { derivedStateOf { lyricsOpen.value > 0.001f } }
        val cardUsable by remember { derivedStateOf { lyricsOpen.value < 0.5f } }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = (1f - lyricsOpen.value) * (size.height - peek.toPx()) }
                .drawBehind {
                    val rest = 1f - lyricsOpen.value
                    val inset = 10.dp.toPx() * rest
                    val radius = 10.dp.toPx() * rest
                    drawRoundRect(
                        color = card,
                        topLeft = Offset(inset, 0f),
                        size = Size(size.width - inset * 2f, size.height + radius),
                        cornerRadius = CornerRadius(radius),
                    )
                },
        ) {
            if (lyricsShown) {
                Column(
                    Modifier.fillMaxSize().graphicsLayer { alpha = (lyricsOpen.value * 1.5f - 0.5f).coerceIn(0f, 1f) },
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            url = song?.displayThumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(3.dp)),
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                            Text(
                                song?.title.orEmpty(),
                                color = Color.White,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song?.artists?.joinToString { it.name }.orEmpty(),
                                color = Soft,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        PlainButton(
                            if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                            stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                            enabled = canControl,
                        ) { viewModel.togglePlayPause() }
                        PlainButton(
                            MetrolistIcons.Rounded.MoreVert,
                            stringResource(Res.string.more_lyrics_options),
                            onClick = onShowLyricsMenu,
                        )
                        PlainButton(MetrolistIcons.Rounded.KeyboardArrowDown, stringResource(Res.string.collapse)) {
                            viewModel.setLyricsVisible(false)
                        }
                    }
                    CompositionLocalProvider(LocalReadAheadLyrics provides true) {
                        LyricsViewWithPosition(
                            viewModel = viewModel,
                            lyrics = uiState.lyrics,
                            songwriters = uiState.lyricsSongwriters,
                            agents = uiState.lyricsAgents,
                            provider = uiState.lyricsProvider,
                            timingOffsetMs = uiState.lyricsOffsetMs,
                            onSeek = viewModel::seekToPosition,
                            isLoading = uiState.isLyricsLoading,
                            textColor = Color.White,
                            isCasting = isCasting,
                            isBuffering = isBuffering,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                    }
                    lyricsOffsetEditor?.let { editor ->
                        Box(Modifier.padding(horizontal = 18.dp).padding(bottom = bottomInset + 8.dp)) { editor() }
                    }
                }
            }

            if (cardUsable) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(peek)
                        .graphicsLayer { alpha = (1f - lyricsOpen.value * 4f).coerceIn(0f, 1f) }
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = lyricsText,
                        ) { viewModel.setLyricsVisible(true) }
                        .padding(horizontal = 24.dp)
                        .padding(top = 11.dp),
                ) {
                    Text(lyricsText, color = Soft, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
                    CurrentLyric(viewModel, uiState)
                }
            }
        }
    }
}

@Composable
private fun CoverFade(color: Color) {
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(0.7f to color.copy(alpha = 0f), 0.98f to color, 1f to color))
        },
    )
}

@Composable
private fun CurrentLyric(
    viewModel: PlayerViewModel,
    uiState: PlayerUiState,
) {
    val position = viewModel.currentPosition.collectWhilePlayerActive(LocalPlayerPositionActive.current)
    val line by remember(position, uiState.lyrics, uiState.lyricsOffsetMs) {
        derivedStateOf {
            val now = position.value + uiState.lyricsOffsetMs
            val sung = uiState.lyrics.lastOrNull { it.time <= now && it.text.isNotBlank() }
            (sung ?: uiState.lyrics.firstOrNull { it.text.isNotBlank() })?.text
        }
    }
    Text(
        line ?: stringResource(if (uiState.isLyricsLoading) Res.string.loading else Res.string.lyrics_not_found),
        color = Color.White,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The song's sound trail doubles as its seek bar; stretches not heard yet stay flat. */
@Composable
private fun TrailSeekBar(
    viewModel: PlayerViewModel,
    songId: String?,
    duration: Long,
    canSeek: Boolean,
) {
    val active = LocalPlayerPositionActive.current
    val haptics = rememberMetrolistHaptics()
    val position by viewModel.currentPosition.collectWhilePlayerActive(active)
    val trail by SoundTrail.trail.collectWhilePlayerActive(active)
    val heights =
        remember(trail, songId) {
            SoundTrail.barHeights(if (trail.songId == songId) trail.levels else FloatArray(SoundTrail.BUCKETS))
        }
    var held by remember(songId) { mutableFloatStateOf(-1f) }
    var dragging by remember(songId) { mutableStateOf(false) }
    val played = if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shown = if (held >= 0f) held else played
    val seek: (Float) -> Unit = { fraction ->
        haptics.perform(HapticEvent.CONFIRM)
        if (!viewModel.seekTo(fraction, duration, songId)) held = -1f
    }
    // Keeps the bar where the finger left it until playback reports the new position.
    LaunchedEffect(held, dragging) {
        if (held >= 0f && !dragging) {
            delay(500)
            held = -1f
        }
    }

    val positionText = stringResource(Res.string.cd_playback_position)
    val elapsed = formatDuration((shown.toDouble() * duration).toLong())
    val left = formatDuration(((1.0 - shown) * duration).toLong())
    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .semantics {
                    contentDescription = positionText
                    stateDescription = elapsed
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                    if (canSeek) {
                        setProgress { target ->
                            seek(target.coerceIn(0f, 1f))
                            true
                        }
                    }
                }.pointerInput(songId, duration, canSeek) {
                    if (!canSeek || duration <= 0L) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        dragging = true
                        held = (down.position.x / size.width).coerceIn(0f, 1f)
                        val completed =
                            horizontalDrag(down.id) { change ->
                                held = (change.position.x / size.width).coerceIn(0f, 1f)
                                change.consume()
                            }
                        val target = held
                        dragging = false
                        if (completed) seek(target) else held = -1f
                    }
                },
        ) {
            val step = size.width / heights.size
            val barWidth = step * 0.55f
            val tallest = 34.dp.toPx()
            val flat = 3.dp.toPx()
            for (i in heights.indices) {
                val height = max(flat, heights[i] * tallest)
                drawRect(
                    color = if ((i + 0.5f) / heights.size <= shown) Color.White else Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(i * step, (size.height - height) / 2f),
                    size = Size(barWidth, height),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(elapsed, color = Soft, fontSize = 11.sp, lineHeight = 14.sp)
            Text("-$left", color = Soft, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun PlayButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    size: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val description = stringResource(if (isPlaying) Res.string.pause else Res.string.play)
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(size * 0.42f), color = Color.Black, strokeWidth = 3.dp)
        } else {
            Icon(
                if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                null,
                Modifier.size(size * 0.56f),
                tint = Color.Black,
            )
        }
    }
}

@Composable
private fun PlainButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    marked: Boolean = false,
    iconSize: Dp = 26.dp,
    size: Dp = 48.dp,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(iconSize), tint = if (enabled) Color.White else Color.White.copy(alpha = 0.35f))
        if (marked) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}
