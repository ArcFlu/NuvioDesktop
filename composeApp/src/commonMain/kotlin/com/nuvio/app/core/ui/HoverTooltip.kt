package com.nuvio.app.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay

private const val TooltipHoverDelayMs = 300L
private const val TooltipFadeInMs = 140
private const val TooltipFadeOutMs = 80
private const val HoverScaleMs = 150
private const val HoverScale = 0.12f

/**
 * Wraps a player control. On hover or keyboard focus the control eases up (about 1.12x, 150 ms) to full
 * opacity over a soft circular scrim; at rest it is slightly dimmed. No boxed outline. It also shows a small label above it after a short hover delay (or while it
 * has keyboard focus). The pill is a popup, so it never shifts layout, and it is disposed with the
 * wrapped control (for example when the player control bar auto-hides). Colors and font come from
 * the active theme.
 */
@Composable
internal fun HoverTooltip(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val keyboardMode = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    var focused by remember { mutableStateOf(false) }
    var pressedWhileHovered by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }

    LaunchedEffect(hovered, focused, keyboardMode, pressedWhileHovered) {
        if (!hovered) pressedWhileHovered = false
        when {
            focused && keyboardMode -> shown = true
            hovered && !pressedWhileHovered -> {
                delay(TooltipHoverDelayMs)
                shown = true
            }
            else -> shown = false
        }
    }
    val alpha by animateFloatAsState(
        if (shown) 1f else 0f,
        tween(if (shown) TooltipFadeInMs else TooltipFadeOutMs),
        label = "tooltipAlpha",
    )
    val active = hovered || (focused && keyboardMode)
    val emphasis by animateFloatAsState(
        if (active) 1f else 0f,
        tween(HoverScaleMs, easing = FastOutSlowInEasing),
        label = "controlEmphasis",
    )

    Box(
        modifier = modifier
            .hoverable(interactionSource)
            .graphicsLayer {
                val scale = 1f + HoverScale * emphasis
                scaleX = scale
                scaleY = scale
                this.alpha = 0.82f + 0.18f * emphasis
            }
            .drawBehind {
                if (emphasis > 0f) {
                    drawCircle(Color.White.copy(alpha = 0.14f * emphasis), radius = size.minDimension / 2f)
                }
            }
            .onFocusChanged { focused = it.hasFocus }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    pressedWhileHovered = true
                }
            },
    ) {
        content()
        if (shown || alpha > 0f) {
            val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
            Popup(
                popupPositionProvider = remember(gap) { AboveAnchorPositionProvider(gap) },
                properties = PopupProperties(focusable = false, clippingEnabled = false),
            ) {
                val tokens = MaterialTheme.nuvio
                val slidePx = with(LocalDensity.current) { 4.dp.toPx() }
                Text(
                    text = label,
                    style = MaterialTheme.nuvioTypeScale.labelXs,
                    fontWeight = FontWeight.Medium,
                    color = tokens.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    softWrap = false,
                    modifier = Modifier
                        .graphicsLayer {
                            this.alpha = alpha
                            translationY = slidePx * (1f - alpha)
                        }
                        .background(tokens.colors.surfaceCard.copy(alpha = 0.94f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private class AboveAnchorPositionProvider(private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val above = anchorBounds.top - popupContentSize.height - gapPx
        val y = if (above >= 0) above else anchorBounds.bottom + gapPx
        return IntOffset(x, y)
    }
}
