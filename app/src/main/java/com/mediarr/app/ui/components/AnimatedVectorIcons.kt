package com.mediarr.app.ui.components

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction

private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = (t.coerceIn(0f, 1f) - 1f)
    return 1f + c3 * x * x * x + c1 * x * x
}

private fun pulseBell(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return sin(c * PI.toFloat())
}

@Composable
private fun rememberOneShotProgress(
    trigger: Int,
    durationMs: Int,
): Float {
    val anim = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (trigger <= 0) return@LaunchedEffect
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
        )
        anim.snapTo(0f)
    }
    return anim.value
}

/**
 * Home (Dashboard) icon: the 4 small inner rounded boxes spin smoothly in a staggered wave
 * around their own centers without growing larger.
 */
@Composable
fun AnimatedHomeIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
) {
    val progress = rememberOneShotProgress(trigger, durationMs = 560)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val radius = CornerRadius(2.1f * u, 2.1f * u)
        // 4 Dashboard tiles: (left, top, width, height, phaseStart)
        val tiles = arrayOf(
            floatArrayOf(3f, 3f, 8f, 10f, 0.00f),
            floatArrayOf(13f, 3f, 8f, 6f, 0.10f),
            floatArrayOf(13f, 11f, 8f, 10f, 0.20f),
            floatArrayOf(3f, 15f, 8f, 6f, 0.30f),
        )
        for (tile in tiles) {
            val localT = if (progress > 0f) ((progress - tile[4]) / 0.70f).coerceIn(0f, 1f) else 0f
            val angle = FastOutSlowInEasing.transform(localT) * 180f
            val cx = (tile[0] + tile[2] / 2f) * u
            val cy = (tile[1] + tile[3] / 2f) * u
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(tile[0] * u, tile[1] * u),
                    size = Size(tile[2] * u, tile[3] * u),
                    cornerRadius = radius,
                )
            }
        }
    }
}

/**
 * Watch (Play Circle) icon: outer ring stays steady while the play triangle shoots right
 * and sweeps cleanly back in from the left.
 */
@Composable
fun AnimatedWatchIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
) {
    val progress = rememberOneShotProgress(trigger, durationMs = 520)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val center = Offset(12f * u, 12f * u)
        val ringPulse = 1f + 0.06f * pulseBell(progress)
        val radius = 9.2f * u * ringPulse

        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = 1.9f * u),
        )

        val clipCircle = Path().apply {
            addOval(Rect(center = center, radius = radius - 1.1f * u))
        }
        val (offsetX, triAlpha) = when {
            progress <= 0f -> 0f to 1f
            progress < 0.45f -> {
                val p = FastOutSlowInEasing.transform(progress / 0.45f)
                (p * 11.5f * u) to (1f - p).coerceIn(0f, 1f)
            }
            else -> {
                val p = easeOutBack((progress - 0.45f) / 0.55f)
                ((p - 1f) * 11.5f * u) to ((progress - 0.45f) / 0.25f).coerceIn(0f, 1f)
            }
        }

        clipPath(clipCircle) {
            withTransform({ translate(left = offsetX, top = 0f) }) {
                val tri = Path().apply {
                    moveTo(9.8f * u, 8.2f * u)
                    lineTo(16.4f * u, 12f * u)
                    lineTo(9.8f * u, 15.8f * u)
                    close()
                }
                drawPath(path = tri, color = tint.copy(alpha = triAlpha))
            }
        }
    }
}

/**
 * Discover (Compass) icon: outer dial stays fixed while the compass needle spins 360°+
 * and settles magnetically with a spring wobble.
 */
@Composable
fun AnimatedCompassIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
) {
    val needleAngle = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (trigger <= 0) return@LaunchedEffect
        val target = needleAngle.value + 360f
        needleAngle.animateTo(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = 0.42f,
                stiffness = 210f,
            ),
        )
        needleAngle.snapTo(needleAngle.value % 360f)
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val center = Offset(12f * u, 12f * u)

        // Outer compass bezel
        drawCircle(
            color = tint,
            radius = 9.2f * u,
            center = center,
            style = Stroke(width = 1.85f * u),
        )

        // Subtle cardinal dots (N, E, S, W)
        val dotDist = 6.9f * u
        val dotR = 0.7f * u
        val dotColor = tint.copy(alpha = 0.45f)
        drawCircle(dotColor, dotR, Offset(center.x, center.y - dotDist))
        drawCircle(dotColor, dotR, Offset(center.x + dotDist, center.y))
        drawCircle(dotColor, dotR, Offset(center.x, center.y + dotDist))
        drawCircle(dotColor, dotR, Offset(center.x - dotDist, center.y))

        // Spinning compass needle (angled at NE 45° at rest)
        rotate(degrees = 45f + needleAngle.value, pivot = center) {
            val northNeedle = Path().apply {
                moveTo(center.x, center.y - 6.0f * u)
                lineTo(center.x + 2.2f * u, center.y)
                lineTo(center.x - 2.2f * u, center.y)
                close()
            }
            val southNeedle = Path().apply {
                moveTo(center.x, center.y + 6.0f * u)
                lineTo(center.x + 2.2f * u, center.y)
                lineTo(center.x - 2.2f * u, center.y)
                close()
            }
            drawPath(northNeedle, color = tint)
            drawPath(southNeedle, color = tint.copy(alpha = 0.42f))
            drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = 0.9f * u, center = center)
        }
    }
}

/**
 * *arr (Layers) icon: the 3 stacked diamond layers fan apart vertically and spring back together.
 */
@Composable
fun AnimatedLayersIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
) {
    val progress = rememberOneShotProgress(trigger, durationMs = 520)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val fan = pulseBell(progress)
        val topOffset = -2.8f * u * fan
        val bottomOffset = 2.6f * u * fan
        val stroke = Stroke(width = 1.85f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Top filled diamond
        val topDiamond = Path().apply {
            moveTo(12f * u, 3.2f * u + topOffset)
            lineTo(20.5f * u, 8.2f * u + topOffset)
            lineTo(12f * u, 13.2f * u + topOffset)
            lineTo(3.5f * u, 8.2f * u + topOffset)
            close()
        }
        drawPath(topDiamond, color = tint)

        // Middle chevron layer
        val midLayer = Path().apply {
            moveTo(3.8f * u, 12.6f * u)
            lineTo(12f * u, 17.2f * u)
            lineTo(20.2f * u, 12.6f * u)
        }
        drawPath(midLayer, color = tint.copy(alpha = 0.85f), style = stroke)

        // Bottom chevron layer
        val bottomLayer = Path().apply {
            moveTo(3.8f * u, 16.5f * u + bottomOffset)
            lineTo(12f * u, 21.0f * u + bottomOffset)
            lineTo(20.2f * u, 16.5f * u + bottomOffset)
        }
        drawPath(bottomLayer, color = tint.copy(alpha = 0.65f), style = stroke)
    }
}

/**
 * Downloads icon: the bottom tray stays grounded while the arrow shoots down through the tray,
 * disappears, and drops cleanly back in from above.
 */
@Composable
fun AnimatedDownloadIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
) {
    val progress = rememberOneShotProgress(trigger, durationMs = 580)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Subtle cushion dip on the tray right as the arrow lands/exits
        val trayDip = if (progress in 0.25f..0.60f) {
            pulseBell((progress - 0.25f) / 0.35f) * 1.3f * u
        } else {
            0f
        }

        val trayPath = Path().apply {
            moveTo(4.5f * u, 15.2f * u + trayDip)
            lineTo(4.5f * u, 18.8f * u + trayDip)
            lineTo(19.5f * u, 18.8f * u + trayDip)
            lineTo(19.5f * u, 15.2f * u + trayDip)
        }
        drawPath(trayPath, color = tint, style = stroke)

        val (arrowOffsetY, arrowAlpha) = when {
            progress <= 0f -> 0f to 1f
            progress < 0.46f -> {
                val p = FastOutSlowInEasing.transform(progress / 0.46f)
                (p * 10.5f * u) to (1f - p).coerceIn(0f, 1f)
            }
            progress < 0.52f -> (-10.5f * u) to 0f
            else -> {
                val p = easeOutBack((progress - 0.52f) / 0.48f)
                ((p - 1f) * 10.5f * u) to ((progress - 0.52f) / 0.22f).coerceIn(0f, 1f)
            }
        }

        // Clip arrow region above tray floor so it disappears cleanly into the tray
        clipRect(left = 0f, top = 0f, right = this.size.width, bottom = 18.0f * u + trayDip) {
            withTransform({ translate(left = 0f, top = arrowOffsetY) }) {
                val arrowColor = tint.copy(alpha = arrowAlpha)
                drawLine(
                    color = arrowColor,
                    start = Offset(12f * u, 3.8f * u),
                    end = Offset(12f * u, 14.2f * u),
                    strokeWidth = 2.05f * u,
                    cap = StrokeCap.Round,
                )
                val head = Path().apply {
                    moveTo(7.4f * u, 10.0f * u)
                    lineTo(12f * u, 14.8f * u)
                    lineTo(16.6f * u, 10.0f * u)
                }
                drawPath(head, color = arrowColor, style = stroke)
            }
        }
    }
}

/**
 * Remote control icon: minimalist remote body stays steady while two IR signal waves
 * ripple sequentially outward from the top.
 */
@Composable
fun AnimatedRemoteWavesIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val progress = rememberOneShotProgress(trigger, durationMs = 600)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val waveStroke = Stroke(width = 1.65f * u, cap = StrokeCap.Round)

        // Two IR signal waves at top
        val innerT = if (progress > 0f) (progress / 0.65f).coerceIn(0f, 1f) else 0f
        val outerT = if (progress > 0f) ((progress - 0.18f) / 0.72f).coerceIn(0f, 1f) else 0f
        val innerLift = -1.6f * u * pulseBell(innerT)
        val outerLift = -2.2f * u * pulseBell(outerT)
        val innerAlpha = if (progress > 0f) 0.55f + 0.45f * pulseBell(innerT) else 0.85f
        val outerAlpha = if (progress > 0f) 0.35f + 0.65f * pulseBell(outerT) else 0.55f

        drawArc(
            color = tint.copy(alpha = innerAlpha),
            startAngle = -138f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(8.2f * u, 5.2f * u + innerLift),
            size = Size(7.6f * u, 6.2f * u),
            style = waveStroke,
        )
        drawArc(
            color = tint.copy(alpha = outerAlpha),
            startAngle = -138f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(5.8f * u, 2.5f * u + outerLift),
            size = Size(12.4f * u, 8.8f * u),
            style = waveStroke,
        )

        // Remote body
        drawRoundRect(
            color = tint,
            topLeft = Offset(8.3f * u, 9.6f * u),
            size = Size(7.4f * u, 11.6f * u),
            cornerRadius = CornerRadius(2.2f * u, 2.2f * u),
        )
        // Power / D-pad cutouts
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f),
            radius = 1.25f * u,
            center = Offset(12f * u, 13.4f * u),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.45f),
            radius = 0.75f * u,
            center = Offset(10.6f * u, 17.5f * u),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.45f),
            radius = 0.75f * u,
            center = Offset(13.4f * u, 17.5f * u),
        )
    }
}

/**
 * Globe / Web icon: latitude stays steady while meridian curves sweep across the sphere
 * like a spinning 3D globe.
 */
@Composable
fun AnimatedGlobeIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val progress = rememberOneShotProgress(trigger, durationMs = 580)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val center = Offset(12f * u, 12f * u)
        val r = 8.8f * u
        val stroke = Stroke(width = 1.7f * u, cap = StrokeCap.Round)

        drawCircle(color = tint, radius = r, center = center, style = stroke)

        val clipCircle = Path().apply { addOval(Rect(center = center, radius = r)) }
        clipPath(clipCircle) {
            // Equator & latitude parallels
            drawLine(tint, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = 1.4f * u)
            drawLine(
                tint.copy(alpha = 0.7f),
                Offset(center.x - r, center.y - 4.4f * u),
                Offset(center.x + r, center.y - 4.4f * u),
                strokeWidth = 1.25f * u,
            )
            drawLine(
                tint.copy(alpha = 0.7f),
                Offset(center.x - r, center.y + 4.4f * u),
                Offset(center.x + r, center.y + 4.4f * u),
                strokeWidth = 1.25f * u,
            )

            // Rotating longitude meridians
            val phase = FastOutSlowInEasing.transform(progress) * PI.toFloat()
            val rx1 = (cos(phase) * 4.4f * u).let { kotlin.math.abs(it).coerceAtLeast(0.6f * u) }
            val rx2 = (sin(phase) * 7.2f * u).let { kotlin.math.abs(it).coerceAtLeast(0.6f * u) }
            drawOval(
                color = tint,
                topLeft = Offset(center.x - rx1, center.y - r),
                size = Size(rx1 * 2f, r * 2f),
                style = Stroke(width = 1.45f * u),
            )
            if (progress > 0f) {
                drawOval(
                    color = tint.copy(alpha = 0.55f * pulseBell(progress)),
                    topLeft = Offset(center.x - rx2, center.y - r),
                    size = Size(rx2 * 2f, r * 2f),
                    style = Stroke(width = 1.2f * u),
                )
            }
        }
    }
}

/**
 * Favorite Heart icon: beats with a double pulse and pops 6 radial sparkle dots outward when favorited.
 */
@Composable
fun AnimatedHeartBurstIcon(
    filled: Boolean,
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val burstProgress = rememberOneShotProgress(
        trigger = if (filled) trigger else 0,
        durationMs = 540,
    )
    val heartScale by animateFloatAsState(
        targetValue = if (filled) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "heartScale",
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val center = Offset(12f * u, 12f * u)

        // Radial sparkle dots when favorited
        if (burstProgress > 0f) {
            val spread = FastOutSlowInEasing.transform(burstProgress)
            val dotAlpha = (1f - burstProgress).coerceIn(0f, 1f)
            val dotRadius = (1.35f * u * (1f - burstProgress * 0.6f)).coerceAtLeast(0.4f * u)
            for (i in 0 until 6) {
                val angle = (i * 60f - 30f) * (PI / 180.0)
                val dist = (5.5f + spread * 5.8f) * u
                val dx = (cos(angle) * dist).toFloat()
                val dy = (sin(angle) * dist).toFloat()
                drawCircle(
                    color = tint.copy(alpha = dotAlpha),
                    radius = dotRadius,
                    center = Offset(center.x + dx, center.y + dy),
                )
            }
        }

        val beat = if (burstProgress > 0f) 1f + 0.26f * pulseBell((burstProgress * 1.4f).coerceAtMost(1f)) else 1f
        val finalScale = heartScale * beat
        withTransform({ scale(finalScale, finalScale, pivot = center) }) {
            val heart = Path().apply {
                moveTo(12f * u, 19.6f * u)
                cubicTo(12f * u, 19.6f * u, 4.2f * u, 14.6f * u, 4.2f * u, 9.2f * u)
                cubicTo(4.2f * u, 6.2f * u, 6.5f * u, 4.2f * u, 9.0f * u, 4.2f * u)
                cubicTo(10.5f * u, 4.2f * u, 11.5f * u, 5.1f * u, 12f * u, 6.1f * u)
                cubicTo(12.5f * u, 5.1f * u, 13.5f * u, 4.2f * u, 15.0f * u, 4.2f * u)
                cubicTo(17.5f * u, 4.2f * u, 19.8f * u, 6.2f * u, 19.8f * u, 9.2f * u)
                cubicTo(19.8f * u, 14.6f * u, 12f * u, 19.6f * u, 12f * u, 19.6f * u)
                close()
            }
            if (filled) {
                drawPath(heart, color = tint)
            } else {
                drawPath(heart, color = tint, style = Stroke(width = 1.9f * u, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * Watched Checkmark icon: smoothly draws the checkmark stroke from left to right when checked.
 */
@Composable
fun AnimatedCheckDrawIcon(
    checked: Boolean,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val drawFraction = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(checked) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (checked) {
            drawFraction.snapTo(0f)
            drawFraction.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
        } else {
            drawFraction.snapTo(1f)
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val center = Offset(12f * u, 12f * u)
        val r = 9.0f * u
        if (checked) {
            drawCircle(color = tint.copy(alpha = 0.18f), radius = r, center = center)
        }
        drawCircle(color = tint, radius = r, center = center, style = Stroke(width = 1.85f * u))

        // Checkmark points: A(7.6, 12.2) -> B(10.6, 15.2) -> C(16.6, 8.8)
        val ax = 7.6f * u
        val ay = 12.2f * u
        val bx = 10.6f * u
        val by = 15.2f * u
        val cx = 16.6f * u
        val cy = 8.8f * u
        val f = drawFraction.value.coerceIn(0f, 1f)
        val checkPath = Path().apply {
            moveTo(ax, ay)
            if (f <= 0.38f) {
                val p = f / 0.38f
                lineTo(lerpFloat(ax, bx, p), lerpFloat(ay, by, p))
            } else {
                val p = (f - 0.38f) / 0.62f
                lineTo(bx, by)
                lineTo(lerpFloat(bx, cx, p), lerpFloat(by, cy, p))
            }
        }
        drawPath(
            path = checkPath,
            color = tint,
            style = Stroke(width = 2.05f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * Trash / Delete icon: bin stays grounded while the lid swings open on its hinge and snaps shut.
 */
@Composable
fun AnimatedTrashLidIcon(
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val progress = rememberOneShotProgress(trigger, durationMs = 460)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val lidAngle = 30f * pulseBell(progress)

        // Hinged lid + handle pivoting around right edge
        rotate(degrees = lidAngle, pivot = Offset(18.5f * u, 6.8f * u)) {
            drawLine(
                color = tint,
                start = Offset(5.2f * u, 6.8f * u),
                end = Offset(18.8f * u, 6.8f * u),
                strokeWidth = 1.9f * u,
                cap = StrokeCap.Round,
            )
            val handle = Path().apply {
                moveTo(9.2f * u, 6.6f * u)
                lineTo(9.8f * u, 4.4f * u)
                lineTo(14.2f * u, 4.4f * u)
                lineTo(14.8f * u, 6.6f * u)
            }
            drawPath(handle, color = tint, style = stroke)
        }

        // Bin body
        val bin = Path().apply {
            moveTo(6.8f * u, 9.0f * u)
            lineTo(7.7f * u, 19.2f * u)
            lineTo(16.3f * u, 19.2f * u)
            lineTo(17.2f * u, 9.0f * u)
            close()
        }
        drawPath(bin, color = tint, style = stroke)
        drawLine(tint, Offset(10.4f * u, 11.4f * u), Offset(10.6f * u, 16.8f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
        drawLine(tint, Offset(13.6f * u, 11.4f * u), Offset(13.4f * u, 16.8f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
    }
}

/**
 * Padlock icon: shackle smoothly lifts and clicks open/shut while the lock body stays steady.
 */
@Composable
fun AnimatedLockShackleIcon(
    unlocked: Boolean,
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val tapPulse = rememberOneShotProgress(trigger, durationMs = 420)
    val openFrac by animateFloatAsState(
        targetValue = if (unlocked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "lockShackleOpen",
    )
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val lift = (openFrac * 2.1f + pulseBell(tapPulse) * 1.4f) * u
        val tilt = openFrac * 20f

        // Shackle
        withTransform({
            translate(left = 0f, top = -lift)
            rotate(degrees = tilt, pivot = Offset(15.2f * u, 10.6f * u))
        }) {
            val shackle = Path().apply {
                moveTo(8.8f * u, 10.8f * u)
                lineTo(8.8f * u, 7.6f * u)
                arcTo(
                    rect = Rect(8.8f * u, 4.4f * u, 15.2f * u, 10.8f * u),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false,
                )
                lineTo(15.2f * u, 10.8f * u)
            }
            drawPath(
                path = shackle,
                color = tint,
                style = Stroke(width = 1.95f * u, cap = StrokeCap.Round),
            )
        }

        // Lock body
        drawRoundRect(
            color = tint,
            topLeft = Offset(5.6f * u, 10.6f * u),
            size = Size(12.8f * u, 9.4f * u),
            cornerRadius = CornerRadius(2.4f * u, 2.4f * u),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f),
            radius = 1.4f * u,
            center = Offset(12f * u, 15.2f * u),
        )
    }
}

/**
 * True vector-morph Play ↔ Pause icon for the video player center button.
 * Smoothly morphs the two pause bars into a single play triangle and back.
 */
@Composable
fun AnimatedPlayPauseMorphIcon(
    isPlaying: Boolean,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
) {
    val morph by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "playPauseMorph",
    )
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        // Left quad: at morph=0 -> left half of play triangle; at morph=1 -> left pause bar
        val leftQuad = Path().apply {
            moveTo(lerpFloat(7.2f, 6.0f, morph) * u, lerpFloat(4.8f, 5.0f, morph) * u)
            lineTo(lerpFloat(13.5f, 10.2f, morph) * u, lerpFloat(8.4f, 5.0f, morph) * u)
            lineTo(lerpFloat(13.5f, 10.2f, morph) * u, lerpFloat(15.6f, 19.0f, morph) * u)
            lineTo(lerpFloat(7.2f, 6.0f, morph) * u, lerpFloat(19.2f, 19.0f, morph) * u)
            close()
        }
        // Right quad: overlaps left quad by 0.3u at morph=0 so play triangle has zero seam
        val rightQuad = Path().apply {
            moveTo(lerpFloat(13.2f, 13.8f, morph) * u, lerpFloat(8.2f, 5.0f, morph) * u)
            lineTo(lerpFloat(19.6f, 18.0f, morph) * u, lerpFloat(12.0f, 5.0f, morph) * u)
            lineTo(lerpFloat(19.6f, 18.0f, morph) * u, lerpFloat(12.0f, 19.0f, morph) * u)
            lineTo(lerpFloat(13.2f, 13.8f, morph) * u, lerpFloat(15.8f, 19.0f, morph) * u)
            close()
        }
        drawPath(leftQuad, color = tint)
        drawPath(rightQuad, color = tint)
    }
}

/**
 * Screen orientation icon: draws a minimalist phone with curved rotate arrows that smoothly
 * animates between vertical (0° = Portrait) and horizontal (90° = Landscape) to always match
 * the actual live device orientation.
 */
@Composable
fun AnimatedOrientationIcon(
    isLandscape: Boolean,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val phoneAngle by animateFloatAsState(
        targetValue = if (isLandscape) 90f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "orientationPhoneAngle",
    )
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val u = this.size.minDimension / 24f
        val center = Offset(12f * u, 12f * u)
        val stroke = Stroke(width = 1.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Subtle curved rotation arrows framing the phone
        val arrowAlpha = 0.72f
        val arrowColor = tint.copy(alpha = arrowAlpha)
        val arcInset = 2.6f * u
        val arcSize = Size(this.size.width - arcInset * 2f, this.size.height - arcInset * 2f)
        val arcTopLeft = Offset(arcInset, arcInset)
        // Top-right curved arrow
        drawArc(
            color = arrowColor,
            startAngle = -68f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 1.45f * u, cap = StrokeCap.Round),
        )
        // Bottom-left curved arrow
        drawArc(
            color = arrowColor,
            startAngle = 112f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 1.45f * u, cap = StrokeCap.Round),
        )

        // Phone body rotates smoothly between 0° (portrait) and 90° (landscape)
        rotate(degrees = phoneAngle, pivot = center) {
            val phoneW = 9.0f * u
            val phoneH = 14.4f * u
            drawRoundRect(
                color = tint,
                topLeft = Offset(center.x - phoneW / 2f, center.y - phoneH / 2f),
                size = Size(phoneW, phoneH),
                cornerRadius = CornerRadius(2.0f * u, 2.0f * u),
                style = stroke,
            )
            // Subtle home bar at the bottom of the phone
            drawLine(
                color = tint.copy(alpha = 0.85f),
                start = Offset(center.x - 1.8f * u, center.y + phoneH / 2f - 2.3f * u),
                end = Offset(center.x + 1.8f * u, center.y + phoneH / 2f - 2.3f * u),
                strokeWidth = 1.35f * u,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Dispatcher used by [GlassIconButton] to upgrade standard Material icons with creative
 * per-icon animations (spinning gear, radiating remote waves, spinning globe, heart burst,
 * self-drawing checkmark, hinged trash lid, padlock shackle, rotating phone, etc.).
 */
@Composable
fun CreativeClickableIcon(
    icon: ImageVector,
    trigger: Int,
    tint: Color,
    contentDescription: String?,
    iconSize: Dp,
) {
    when (icon) {
        Icons.Rounded.SettingsRemote -> {
            AnimatedRemoteWavesIcon(
                trigger = trigger,
                tint = tint,
                contentDescription = contentDescription,
                size = iconSize,
            )
        }
        Icons.Rounded.Language -> {
            AnimatedGlobeIcon(
                trigger = trigger,
                tint = tint,
                contentDescription = contentDescription,
                size = iconSize,
            )
        }
        Icons.Rounded.Favorite, Icons.Rounded.FavoriteBorder -> {
            AnimatedHeartBurstIcon(
                filled = icon == Icons.Rounded.Favorite,
                trigger = trigger,
                tint = tint,
                contentDescription = contentDescription,
                size = iconSize,
            )
        }
        Icons.Rounded.CheckCircle, Icons.Rounded.CheckCircleOutline -> {
            AnimatedCheckDrawIcon(
                checked = icon == Icons.Rounded.CheckCircle,
                tint = tint,
                contentDescription = contentDescription,
                size = iconSize,
            )
        }
        Icons.Rounded.Delete -> {
            AnimatedTrashLidIcon(
                trigger = trigger,
                tint = tint,
                contentDescription = contentDescription,
                size = iconSize,
            )
        }
        Icons.Rounded.Lock, Icons.Rounded.LockOpen -> {
            AnimatedLockShackleIcon(
                unlocked = icon == Icons.Rounded.LockOpen,
                trigger = trigger,
                tint = tint,
                contentDescription = contentDescription,
                size = iconSize,
            )
        }
        Icons.Rounded.Settings -> {
            val gearAngle = remember { Animatable(0f) }
            var initialized by remember { mutableStateOf(false) }
            LaunchedEffect(trigger) {
                if (!initialized) {
                    initialized = true
                    return@LaunchedEffect
                }
                if (trigger <= 0) return@LaunchedEffect
                gearAngle.animateTo(
                    targetValue = gearAngle.value + 90f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer { rotationZ = gearAngle.value },
            )
        }
        Icons.Rounded.ScreenRotation -> {
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            AnimatedOrientationIcon(
                isLandscape = isLandscape,
                tint = tint,
                contentDescription = contentDescription,
                size = iconSize,
            )
        }
        Icons.AutoMirrored.Rounded.ArrowBack -> {
            val progress = rememberOneShotProgress(trigger, durationMs = 300)
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        translationX = -4.dp.toPx() * pulseBell(progress)
                    },
            )
        }
        Icons.Rounded.Close -> {
            val twist = remember { Animatable(0f) }
            var initialized by remember { mutableStateOf(false) }
            LaunchedEffect(trigger) {
                if (!initialized) {
                    initialized = true
                    return@LaunchedEffect
                }
                if (trigger <= 0) return@LaunchedEffect
                twist.animateTo(
                    targetValue = twist.value + 90f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer { rotationZ = twist.value },
            )
        }
        else -> {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
