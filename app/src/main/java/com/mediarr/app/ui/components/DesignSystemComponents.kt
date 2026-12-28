package com.mediarr.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mediarr.app.ui.theme.GlassDark
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SurfaceDark
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.SurfaceHighlight
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.tabularNums

/**
 * Soft tonal elevated container with a crisp 1dp hairline highlight and optional accent tint.
 */
@Composable
fun CinematicCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    containerColor: Color = SurfaceElevated,
    borderColor: Color = HairlineLight,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = if (onClick != null) {
        rememberPressScale(interactionSource, pressedScale = 0.975f)
    } else {
        1f
    }
    val baseMod = modifier
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .clip(shape)
        .background(containerColor)
        .then(
            if (accentGlow != null) {
                Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(accentGlow.copy(alpha = 0.14f), Color.Transparent),
                    ),
                )
            } else {
                Modifier
            },
        )
        .border(1.dp, borderColor, shape)
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
            } else {
                Modifier
            },
        )

    Box(modifier = baseMod, content = content)
}

/**
 * Sleek pill-shaped tonal search bar with smooth focus accent ring and inline clear/trailing action.
 */
@Composable
fun CinematicSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) PrimaryViolet.copy(alpha = 0.65f) else HairlineLight,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "searchBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (focused) SurfaceHighlight.copy(alpha = 0.85f) else SurfaceElevated,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "searchBg",
    )
    val searchIconTint by animateColorAsState(
        targetValue = if (focused) PrimaryVioletSoft else TextSecondary,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "searchIconTint",
    )
    val searchIconScale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "searchIconScale",
    )
    val shape = RoundedCornerShape(26.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = searchIconTint,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = searchIconScale
                    scaleY = searchIconScale
                },
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                cursorBrush = SolidColor(PrimaryViolet),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        AnimatedVisibility(
            visible = value.isNotEmpty(),
            enter = scaleIn(initialScale = 0.7f, animationSpec = tween(150)) + fadeIn(tween(150)),
            exit = scaleOut(targetScale = 0.7f, animationSpec = tween(120)) + fadeOut(tween(120)),
        ) {
            val clearInteraction = remember { MutableInteractionSource() }
            val clearScale = rememberPressScale(clearInteraction, pressedScale = 0.84f)
            IconButton(
                onClick = { onValueChange("") },
                interactionSource = clearInteraction,
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer {
                        scaleX = clearScale
                        scaleY = clearScale
                    },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        trailingAction?.invoke()
    }
}

/**
 * Unified tonal filter pill replacing mismatched Material3 FilterChips across screens.
 */
@Composable
fun TonalFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentColor: Color = PrimaryViolet,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.22f) else SurfaceElevated,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "pillBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.6f) else HairlineLight,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "pillBorder",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) TextPrimary else TextSecondary,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "pillContent",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) accentColor else TextSecondary,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "pillIcon",
    )
    val shape = RoundedCornerShape(999.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, pressedScale = 0.92f)
    val iconPop = rememberPopScale(triggerKey = if (selected) 1 else 0, peakScale = if (selected) 1.20f else 1f)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .height(36.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = iconPop
                        scaleY = iconPop
                    },
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Clean pill-track segmented control for 2-4 sub-views (eliminates stacked rows of bordered chips).
 */
@Composable
fun SegmentedControlRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PrimaryViolet,
) {
    val trackShape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(SurfaceDark)
            .border(1.dp, HairlineLight, trackShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) SurfaceHighlight else Color.Transparent,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "segBg",
            )
            val border by animateColorAsState(
                targetValue = if (selected) accentColor.copy(alpha = 0.45f) else Color.Transparent,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "segBorder",
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) TextPrimary else TextSecondary,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "segText",
            )
            val itemShape = RoundedCornerShape(10.dp)
            val interactionSource = remember { MutableInteractionSource() }
            val pressScale = rememberPressScale(interactionSource, pressedScale = 0.94f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .height(34.dp)
                    .clip(itemShape)
                    .background(bg)
                    .border(1.dp, border, itemShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = { onSelect(idx) },
                    )
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Circular frosted/tonal icon button for top bars and media overlays.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary,
    containerColor: Color = SurfaceElevated,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, pressedScale = 0.86f)
    val animatedContainer by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "glassBtnBg",
    )
    val animatedTint by animateColorAsState(
        targetValue = tint,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "glassBtnTint",
    )
    val statePop = rememberPopScale(triggerKey = icon to tint, peakScale = 1.18f)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .size(size)
            .clip(CircleShape)
            .background(animatedContainer)
            .border(1.dp, HairlineLight, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (scaleIn(initialScale = 0.72f, animationSpec = tween(170, easing = FastOutSlowInEasing)) +
                    fadeIn(tween(150))) togetherWith
                    (scaleOut(targetScale = 0.72f, animationSpec = tween(120)) + fadeOut(tween(120)))
            },
            label = "glassBtnIcon",
        ) { targetIcon ->
            Icon(
                imageVector = targetIcon,
                contentDescription = contentDescription,
                tint = animatedTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = statePop
                        scaleY = statePop
                    },
            )
        }
    }
}

/**
 * Sleek rounded progress bar without Material3's trailing stop-indicator dot.
 */
@Composable
fun CinematicProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = PrimaryViolet,
    endColor: Color = color,
    trackColor: Color = SurfaceHighlight.copy(alpha = 0.7f),
    height: Dp = 5.dp,
) {
    val clamped by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "cinematicProgress",
    )
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(
                        Brush.horizontalGradient(colors = listOf(color, endColor)),
                    ),
            )
        }
    }
}

/**
 * Frosted badge chip for media overlays (ratings, resolution, codec, status).
 */
@Composable
fun GlassMetaChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = TextPrimary,
    containerColor: Color = GlassDark,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, HairlineLight, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.tabularNums(),
            color = tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Clean centered empty state with soft ambient icon halo.
 */
@Composable
fun CinematicEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    accent: Color = PrimaryViolet,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SurfaceElevated.copy(alpha = 0.7f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HairlineLight, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            if (action != null) {
                Spacer(Modifier.height(4.dp))
                action()
            }
        }
    }
}

/**
 * Multi-stop obsidian bottom gradient scrim for hero backdrops.
 */
fun heroObsidianScrim(): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to ObsidianBg.copy(alpha = 0.35f),
        0.38f to Color.Transparent,
        0.72f to ObsidianBg.copy(alpha = 0.72f),
        1.0f to ObsidianBg,
    ),
)
