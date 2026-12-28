package com.mediarr.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.R
import com.mediarr.app.core.model.ServiceStatus
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.core.model.TailscaleStatus
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import com.mediarr.app.ui.theme.tabularNums

fun ServiceType.icon(): ImageVector = when (this) {
    ServiceType.JELLYFIN -> Icons.Rounded.PlayCircle
    ServiceType.JELLYSEERR -> Icons.Rounded.Explore
    ServiceType.SONARR -> Icons.Rounded.Tv
    ServiceType.RADARR -> Icons.Rounded.Movie
    ServiceType.BAZARR -> Icons.Rounded.Subtitles
    ServiceType.PROWLARR -> Icons.Rounded.Search
    ServiceType.LINGARR -> Icons.Rounded.Translate
    ServiceType.DOWNLOADER -> Icons.Rounded.Download
}

fun ServiceType.accentColor(): Color = Color(accentHex)

fun ServiceStatus.color(): Color = when (this) {
    ServiceStatus.ONLINE -> SuccessGreen
    ServiceStatus.AUTH_ERROR -> WarningAmber
    ServiceStatus.UNREACHABLE -> ErrorRose
    ServiceStatus.CHECKING -> Color(0xFF38BDF8)
    ServiceStatus.UNCONFIGURED, ServiceStatus.UNKNOWN -> TextSecondary
}

@Composable
fun ServiceStatus.localizedLabel(): String = when (this) {
    ServiceStatus.ONLINE -> stringResource(R.string.status_online)
    ServiceStatus.AUTH_ERROR -> stringResource(R.string.status_auth_needed)
    ServiceStatus.UNREACHABLE -> stringResource(R.string.status_offline)
    ServiceStatus.CHECKING -> stringResource(R.string.status_checking)
    ServiceStatus.UNCONFIGURED -> stringResource(R.string.status_not_set)
    ServiceStatus.UNKNOWN -> stringResource(R.string.status_idle)
}

@Composable
fun StatusBadge(
    status: ServiceStatus,
    modifier: Modifier = Modifier,
) {
    val dotColor = status.color()
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(dotColor.copy(alpha = 0.14f))
            .border(1.dp, dotColor.copy(alpha = 0.28f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (status == ServiceStatus.CHECKING) {
            CircularProgressIndicator(
                modifier = Modifier.size(8.dp),
                strokeWidth = 1.5.dp,
                color = dotColor,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = status.localizedLabel(),
            style = MaterialTheme.typography.labelSmall,
            color = dotColor,
            maxLines = 1,
        )
    }
}

/**
 * Compact inline Tailscale status pill for headers (reclaims above-the-fold vertical space).
 */
@Composable
fun CompactTailscaleChip(
    status: TailscaleStatus,
    tailscaleHost: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val tint = if (status.isVpnActive) SuccessGreen else WarningAmber
    val shape = RoundedCornerShape(999.dp)
    val label = when {
        status.isTailscaleIpDetected && status.tailscaleIp != null -> status.tailscaleIp
        status.isVpnActive -> "VPN"
        tailscaleHost.isNotBlank() -> tailscaleHost
        else -> "Tailscale"
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.30f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(tint),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.tabularNums(),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TailscaleBanner(
    status: TailscaleStatus,
    tailscaleHost: String,
    onOpenTailscale: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onOpenOfflineDownloads: (() -> Unit)? = null,
) {
    val tint = if (status.isVpnActive) SuccessGreen else WarningAmber
    val shape = RoundedCornerShape(18.dp)
    val showConnect = !status.isVpnActive && status.isTailscaleAppInstalled && onOpenTailscale != null
    val showDownloads = !status.isVpnActive && onOpenOfflineDownloads != null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SurfaceElevated)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(tint.copy(alpha = 0.12f), Color.Transparent),
                ),
            )
            .border(1.dp, tint.copy(alpha = 0.30f), shape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (status.isVpnActive) Icons.Rounded.VpnLock else Icons.Rounded.VpnKey,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val statusTitle = when {
                        status.isTailscaleIpDetected && status.tailscaleIp != null ->
                            stringResource(R.string.tailscale_connected, status.tailscaleIp)
                        status.isVpnActive -> stringResource(R.string.tailscale_vpn_active)
                        else -> stringResource(R.string.tailscale_not_detected)
                    }
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (tailscaleHost.isNotBlank()) {
                            stringResource(R.string.tailscale_server_label, tailscaleHost)
                        } else {
                            stringResource(R.string.tailscale_no_host)
                        },
                        style = MaterialTheme.typography.bodySmall.tabularNums(),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showConnect && !showDownloads) {
                    Button(
                        onClick = onOpenTailscale,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tint.copy(alpha = 0.20f),
                            contentColor = tint,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.tailscale_connect_button),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            if (showDownloads) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showConnect) {
                        Button(
                            onClick = onOpenTailscale,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tint.copy(alpha = 0.20f),
                                contentColor = tint,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.tailscale_connect_button),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Button(
                        onClick = onOpenOfflineDownloads,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessGreen.copy(alpha = 0.18f),
                            contentColor = SuccessGreen,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OfflinePin,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.tailscale_offline_videos_button),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ServiceNotConfiguredCard(
    service: ServiceType,
    reason: String,
    onOpenSettings: () -> Unit,
    onOpenWebUi: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    CinematicCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        accentGlow = service.accentColor(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(service.accentColor().copy(alpha = 0.16f))
                    .border(1.dp, service.accentColor().copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = service.icon(),
                    contentDescription = null,
                    tint = service.accentColor(),
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = stringResource(R.string.configure_service_title, service.displayName),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_open_settings))
                }
                if (onOpenWebUi != null) {
                    OutlinedButton(
                        onClick = onOpenWebUi,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_web_ui))
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = ErrorRose.copy(alpha = 0.12f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ErrorRose.copy(alpha = 0.32f), shape)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = ErrorRose,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_retry),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ErrorRose,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ErrorRose.copy(alpha = 0.14f))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = PrimaryVioletSoft,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(SurfaceElevated)
            .background(
                Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = 0.08f), Color.Transparent),
                ),
            )
            .border(1.dp, HairlineLight, shape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.tabularNums(),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WebUiActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassIconButton(
        icon = Icons.Rounded.Language,
        contentDescription = stringResource(R.string.action_web_ui),
        onClick = onClick,
        modifier = modifier,
    )
}
