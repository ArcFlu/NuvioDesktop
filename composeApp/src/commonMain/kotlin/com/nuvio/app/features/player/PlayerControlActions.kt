package com.nuvio.app.features.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.AppIconResource
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.appIconPainter
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.core.ui.HoverTooltip
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlayerToolbar(
    isLocked: Boolean,
    onLockToggle: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPartyClick: (() -> Unit)? = null,
    partyActive: Boolean = false,
    onSwitchEngineClick: (() -> Unit)? = null,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        PlayerControlDefinitions.toolbar(onPartyClick != null, onSwitchEngineClick != null).forEach { id ->
            when (id) {
                PlayerControlId.SWITCH_ENGINE -> PlayerAction(
                    description = stringResource(Res.string.cd_switch_player_engine),
                    icon = Icons.Rounded.SwapHoriz,
                    onClick = onSwitchEngineClick ?: {},
                )
                PlayerControlId.PARTY -> PlayerAction(
                    description = stringResource(Res.string.party_title),
                    icon = Icons.Rounded.Groups,
                    onClick = onPartyClick ?: {},
                    tint = if (partyActive) MaterialTheme.colorScheme.primary else Color.White,
                )
                PlayerControlId.LOCK -> PlayerAction(
                    description = stringResource(
                        if (isLocked) Res.string.compose_player_unlock_controls else Res.string.compose_player_lock_controls,
                    ),
                    icon = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    onClick = onLockToggle,
                )
                PlayerControlId.CLOSE -> NuvioBackButton(
            onClick = onBack,
            containerColor = Color.Transparent,
            contentColor = Color.White,
            buttonSize = 48.dp,
            iconSize = 24.dp,
            contentDescription = stringResource(Res.string.compose_player_close),
        )
                else -> Unit
            }
        }
    }
}

@Composable
internal fun PlayerControlActions(
    playbackSnapshot: PlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    showRemainingTime: Boolean,
    onRuntimeClick: () -> Unit,
    metrics: PlayerLayoutMetrics,
    resizeMode: PlayerResizeMode,
    onSubtitleClick: () -> Unit,
    onSubtitleLongClick: () -> Unit,
    onAudioClick: () -> Unit,
    onSourcesClick: (() -> Unit)?,
    onEpisodesClick: (() -> Unit)?,
    onChaptersClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onSpeedClick: () -> Unit,
    onResizeModeClick: () -> Unit,
    onVideoSettingsClick: (() -> Unit)?,
    onOpenInExternalPlayer: (() -> Unit)?,
    onStreamInfoClick: () -> Unit,
    onSubmitIntroClick: (() -> Unit)?,
    onInteraction: () -> Unit,
) {
    val actions = playerControlActions(
        playbackSnapshot = playbackSnapshot,
        resizeMode = resizeMode,
        onSubtitleClick = onSubtitleClick,
        onSubtitleLongClick = onSubtitleLongClick,
        onAudioClick = onAudioClick,
        onSourcesClick = onSourcesClick,
        onEpisodesClick = onEpisodesClick,
        onChaptersClick = onChaptersClick,
        onNextEpisodeClick = onNextEpisodeClick,
        onSpeedClick = onSpeedClick,
        onResizeModeClick = onResizeModeClick,
        onVideoSettingsClick = onVideoSettingsClick,
        onOpenInExternalPlayer = onOpenInExternalPlayer,
        onStreamInfoClick = onStreamInfoClick,
        onSubmitIntroClick = onSubmitIntroClick,
    )
    val hasOverflow = actions.size > 5
    var expanded by remember(hasOverflow) { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val startOffset = if (onNextEpisodeClick != null) (-13).dp else (-12).dp
    LaunchedEffect(expanded, scrollState.maxValue) {
        if (expanded) scrollState.animateScrollTo(scrollState.maxValue) else scrollState.scrollTo(0)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PlayerTimelineContentInset),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).offset(x = startOffset).horizontalScroll(scrollState),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.take(if (expanded) actions.size else 5).forEach { action ->
                    PlayerAction(
                        description = action.description,
                        onClick = {
                            onInteraction()
                            action.onClick()
                        },
                        icon = action.icon,
                        painter = action.painter,
                        iconSize = action.iconSize,
                        onLongClick = action.onLongClick?.let { longClick ->
                            {
                                onInteraction()
                                longClick()
                            }
                        },
                        tooltip = action.tooltip,
                    )
                }
                if (hasOverflow) {
                    PlayerAction(
                        description = stringResource(
                            if (expanded) Res.string.compose_player_fewer_actions else Res.string.compose_player_more_actions,
                        ),
                        onClick = {
                            expanded = !expanded
                            onInteraction()
                        },
                        icon = if (expanded) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    )
                }
            }
            Box(
                modifier = Modifier.height(48.dp).widthIn(min = 48.dp).clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(
                        if (showRemainingTime) Res.string.compose_player_show_elapsed_time else Res.string.compose_player_show_remaining_time,
                    ),
                    onClick = {
                        onRuntimeClick()
                        onInteraction()
                    },
                ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = formatPlaybackRuntime(displayedPositionMs, playbackSnapshot.durationMs, showRemainingTime),
                    style = MaterialTheme.nuvioTypeScale.bodyMd.copy(fontSize = (metrics.timeSize.value + 2).sp, fontFeatureSettings = "tnum", shadow = PlayerControlStyle.TextShadow),
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PlayerAction(
    description: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    painter: Painter? = null,
    iconSize: Dp = 24.dp,
    tint: Color = Color.White,
    onLongClick: (() -> Unit)? = null,
    tooltip: String? = null,
) {
    HoverTooltip(label = tooltip ?: description) {
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .then(
                    if (onLongClick != null) {
                        Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                            onLongClick = onLongClick,
                        )
                    } else {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                        )
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            PlayerActionIcon(description, icon, painter, iconSize, tint)
        }
    }
}

@Composable
private fun PlayerActionIcon(
    description: String,
    icon: ImageVector?,
    painter: Painter?,
    iconSize: Dp,
    tint: Color,
) {
    if (painter != null) {
        Icon(painter, description, tint = tint, modifier = Modifier.size(iconSize))
    } else if (icon != null) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
internal fun playerControlActions(
    playbackSnapshot: PlayerPlaybackSnapshot,
    resizeMode: PlayerResizeMode,
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    onSourcesClick: (() -> Unit)?,
    onEpisodesClick: (() -> Unit)?,
    onChaptersClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onSpeedClick: () -> Unit,
    onResizeModeClick: () -> Unit,
    onVideoSettingsClick: (() -> Unit)?,
    onOpenInExternalPlayer: (() -> Unit)?,
    onStreamInfoClick: () -> Unit,
    onSubmitIntroClick: (() -> Unit)?,
    onSubtitleLongClick: (() -> Unit)? = null,
): List<PlayerControlAction> =
    PlayerControlDefinitions.actions(
        hasNextEpisode = onNextEpisodeClick != null,
        hasChapters = onChaptersClick != null,
        hasSources = onSourcesClick != null,
        hasEpisodes = onEpisodesClick != null,
        hasExternalPlayer = onOpenInExternalPlayer != null,
        hasVideoSettings = onVideoSettingsClick != null,
        hasSubmitIntro = onSubmitIntroClick != null,
    ).map { id ->
        when (id) {
            PlayerControlId.NEXT_EPISODE -> PlayerControlAction(
                stringResource(Res.string.player_next_episode), onNextEpisodeClick ?: {},
                icon = Icons.Rounded.SkipNext, iconSize = 40.dp,
                tooltip = stringResource(Res.string.player_tooltip_next_episode),
            )
            PlayerControlId.SUBTITLES -> PlayerControlAction(
                stringResource(Res.string.compose_player_subtitles), onSubtitleClick,
                painter = appIconPainter(AppIconResource.PlayerSubtitles),
                onLongClick = onSubtitleLongClick,
                tooltip = stringResource(Res.string.player_tooltip_subtitles),
            )
            PlayerControlId.AUDIO -> PlayerControlAction(
                stringResource(Res.string.compose_player_audio), onAudioClick,
                painter = appIconPainter(AppIconResource.PlayerAudioFilled),
                tooltip = stringResource(Res.string.player_tooltip_audio),
            )
            PlayerControlId.CHAPTERS -> PlayerControlAction(
                stringResource(Res.string.compose_player_chapters), onChaptersClick ?: {},
                icon = Icons.AutoMirrored.Rounded.Toc,
            )
            PlayerControlId.SOURCES -> PlayerControlAction(
                stringResource(Res.string.compose_player_sources), onSourcesClick ?: {},
                painter = appIconPainter(AppIconResource.PlayerSource),
            )
            PlayerControlId.EPISODES -> PlayerControlAction(
                stringResource(Res.string.compose_player_episodes), onEpisodesClick ?: {},
                painter = appIconPainter(AppIconResource.PlayerEpisodes),
            )
            PlayerControlId.SPEED -> PlayerControlAction(
                "${stringResource(Res.string.compose_player_speed)} ${formatPlaybackSpeedLabel(playbackSnapshot.playbackSpeed)}",
                onSpeedClick, icon = Icons.Rounded.Speed,
                tooltip = stringResource(Res.string.player_tooltip_speed),
            )
            PlayerControlId.RESIZE_MODE -> PlayerControlAction(
                stringResource(resizeMode.labelRes), onResizeModeClick,
                painter = appIconPainter(AppIconResource.PlayerAspectRatio),
            )
            PlayerControlId.EXTERNAL_PLAYER -> PlayerControlAction(
                stringResource(Res.string.streams_open_external_player), onOpenInExternalPlayer ?: {},
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
            )
            PlayerControlId.STREAM_INFO -> PlayerControlAction(
                stringResource(Res.string.cd_stream_info), onStreamInfoClick,
                icon = Icons.Rounded.Info,
            )
            PlayerControlId.VIDEO_SETTINGS -> PlayerControlAction(
                stringResource(Res.string.player_action_video_settings), onVideoSettingsClick ?: {},
                icon = Icons.Rounded.Build,
            )
            PlayerControlId.SUBMIT_INTRO -> PlayerControlAction(
                stringResource(Res.string.submit_intro_action), onSubmitIntroClick ?: {},
                icon = Icons.Rounded.Flag,
            )
            else -> error("Not an action-bar control: $id")
        }
    }

internal data class PlayerControlAction(
    val description: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val painter: Painter? = null,
    val iconSize: Dp = 24.dp,
    val onLongClick: (() -> Unit)? = null,
    val tooltip: String? = null,
)
