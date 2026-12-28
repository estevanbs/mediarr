package com.mediarr.app.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.SurfaceHighlight
import com.mediarr.app.ui.theme.TextSecondary

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerTranslate",
    )
    return Brush.linearGradient(
        colors = listOf(
            SurfaceElevated,
            SurfaceHighlight.copy(alpha = 0.95f),
            SurfaceElevated,
        ),
        start = Offset(x = progress * 420f, y = progress * 160f),
        end = Offset(x = (progress + 1f) * 420f, y = (progress + 1f) * 160f),
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.background(rememberShimmerBrush()))
}

/**
 * Async image with a smooth shimmer loading animation, crossfade, and subtle scale-in
 * settle once the image finishes loading.
 */
@Composable
fun MediarrAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    var imageState by remember(model) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    val isLoaded = imageState is AsyncImagePainter.State.Success
    val isError = imageState is AsyncImagePainter.State.Error

    val settleScale by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 1.03f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "imageSettleScale",
    )
    val imageAlpha by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "imageFadeAlpha",
    )

    val request = remember(context, model) {
        ImageRequest.Builder(context)
            .data(model)
            .crossfade(280)
            .build()
    }

    Box(modifier = modifier) {
        if (!isLoaded && !isError) {
            ShimmerBox(modifier = Modifier.fillMaxSize())
        }
        if (isError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = TextSecondary.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            onState = { imageState = it },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = settleScale
                    scaleY = settleScale
                    alpha = imageAlpha
                },
        )
    }
}

@Composable
fun PosterSkeletonGrid(
    rows: Int = 3,
    columns: Int = 3,
    modifier: Modifier = Modifier,
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(columns) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(brush),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(brush),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(brush),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MediaListSkeleton(
    count: Int = 5,
    modifier: Modifier = Modifier,
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(count) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(62.dp)
                        .height(92.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(brush),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush),
                    )
                }
            }
        }
    }
}

/**
 * Directional horizontal slide + fade transition for switching between indexed tabs or filter chips.
 */
fun <S> AnimatedContentTransitionScope<S>.directionalTabTransition(
    forward: Boolean,
): ContentTransform {
    val direction = if (forward) 1 else -1
    val enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
        slideInHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) { width ->
            direction * (width / 10)
        }
    val exit = fadeOut(animationSpec = tween(150, easing = FastOutSlowInEasing)) +
        slideOutHorizontally(animationSpec = tween(180, easing = FastOutSlowInEasing)) { width ->
            -direction * (width / 12)
        }
    return enter togetherWith exit
}

/**
 * Tactile spring scale that gently compresses while [interactionSource] is pressed and
 * bounces cleanly back to 1f on release.
 */
@Composable
fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.90f,
): Float {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
    return scale
}

/**
 * One-shot bouncy pop scale triggered whenever [triggerKey] changes after initial composition.
 */
@Composable
fun rememberPopScale(
    triggerKey: Any?,
    peakScale: Float = 1.18f,
): Float {
    val scaleAnim = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(triggerKey) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        scaleAnim.snapTo(peakScale)
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    return scaleAnim.value
}

/**
 * One-shot rotational kick (in degrees) triggered whenever [triggerKey] changes after initial composition.
 */
@Composable
fun rememberKickRotation(
    triggerKey: Any?,
    kickDegrees: Float,
): Float {
    val rotAnim = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(triggerKey) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        rotAnim.snapTo(kickDegrees)
        rotAnim.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    return rotAnim.value
}
