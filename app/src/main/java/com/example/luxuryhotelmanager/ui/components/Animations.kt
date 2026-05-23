package com.example.luxuryhotelmanager.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.theme.*

/**
 * Centralized motion specs — every spring in the app routes through these so
 * the entire UI breathes at the same cadence.
 */
object LuxuryMotion {
    val Fast = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    val Medium = tween<Float>(durationMillis = 320, easing = FastOutSlowInEasing)
    val Slow = tween<Float>(durationMillis = 520, easing = FastOutSlowInEasing)

    val SpringSnap = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness    = Spring.StiffnessMediumLow
    )
    val SpringSoft = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness    = Spring.StiffnessLow
    )
    val SpringSnappyFloat = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness    = Spring.StiffnessLow
    )
    val SpringSnappyDp = spring<Dp>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness    = Spring.StiffnessLow
    )
}

/**
 * Press-scale modifier — the entire surface scales down briefly when pressed,
 * with haptic confirmation. Use on any clickable surface to give it weight.
 */
@Composable
fun Modifier.pressableScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    haptic: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val pressed = remember { mutableStateOf(false) }
    val hapticFeedback = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed.value && enabled) pressedScale else 1f,
        animationSpec = LuxuryMotion.SpringSnap,
        label = "pressableScale"
    )
    return this
        .scale(scale)
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    pressed.value = true
                    val released = tryAwaitRelease()
                    pressed.value = false
                    if (released) {
                        if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    }
                }
            )
        }
}

/**
 * Wraps content in an entrance animation: drift up and fade in. Used by lists
 * for a staggered reveal — pass the row [index] to delay the start.
 */
@Composable
fun StaggeredEntrance(
    index: Int = 0,
    delayPerItemMs: Int = 60,
    initialOffsetDp: Float = 18f,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index * delayPerItemMs).toLong())
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "staggered"
    )
    Box(
        Modifier
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * initialOffsetDp * density
            }
    ) { content() }
}

/**
 * Soft pulsing aura behind icons / status dots. Subtle — designed for the
 * scanner's "live" indicator and dashboard CTAs.
 */
@Composable
fun PulsingDot(
    color: Color = LuxuryGreen,
    size: Dp = 10.dp,
    label: String? = null
) {
    val transition = rememberInfiniteTransition(label = "pulsingDot")
    val scale by transition.animateFloat(
        initialValue = 1f, targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val alpha by transition.animateFloat(
        initialValue = 0.35f, targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alpha"
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(size * 2).scale(scale).background(color.copy(alpha = alpha), CircleShape))
            Box(Modifier.size(size).background(color, CircleShape))
        }
        if (label != null) {
            Text(label, color = color, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * Reusable shimmer skeleton — a horizontal sweep of three colors animating
 * across a rounded surface. Looks much nicer than a plain progress bar.
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    baseColor: Color = Charcoal,
    highlight: Color = LightCharcoal
) {
    val transition = rememberInfiniteTransition(label = "shimmerBox")
    val phase by transition.animateFloat(
        initialValue = -500f, targetValue = 1500f,
        animationSpec = infiniteRepeatable(animation = tween(1400, easing = LinearEasing)),
        label = "phase"
    )
    Box(
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(baseColor, highlight, baseColor),
                    startX = phase, endX = phase + 700f
                )
            )
    )
}

/**
 * Animated gold gradient background — slowly drifts left↔right behind hero
 * surfaces (login, dashboard greeting).
 */
@Composable
fun goldDriftBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "goldDrift")
    val offset by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(6500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "offset"
    )
    return Brush.linearGradient(
        colors = listOf(LuxuryGoldDark, LuxuryGold, LuxuryGoldLight, LuxuryGold, LuxuryGoldDark),
        start = androidx.compose.ui.geometry.Offset(offset * 1000f, 0f),
        end = androidx.compose.ui.geometry.Offset(offset * 1000f + 1500f, 600f)
    )
}

/**
 * Smooth color transition helper (animateColorAsState wrapper using
 * Luxury motion specs).
 */
@Composable
fun rememberAnimatedColor(target: Color, label: String = "color"): Color {
    val state by animateColorAsState(target, animationSpec = tween(280, easing = FastOutSlowInEasing), label = label)
    return state
}
