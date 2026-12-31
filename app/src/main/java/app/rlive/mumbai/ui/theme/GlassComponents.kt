package app.rlive.mumbai.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.TrackingSourceType
import app.rlive.mumbai.core.util.GeoUtils

/**
 * GPU-friendly adaptive card supporting Liquid Glass themes and crisp solid Discord Light cards.
 * Zero continuous full-screen Gaussian blur.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = RLiveTheme.colors
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "glassCardScale"
    )

    val fill = if (elevated) c.glassSurfaceElevated else c.glassSurface
    val sheen = Brush.verticalGradient(
        colors = listOf(
            c.glassHighlight.copy(alpha = if (c.isDiscordLight) 0f else if (c.isLight) 0.28f else 0.08f),
            Color.Transparent
        )
    )
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
    } else Modifier

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(fill)
            .background(sheen)
            .border(BorderStroke(1.dp, c.glassBorder), shape)
            .then(clickModifier)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun GlassActionButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val c = RLiveTheme.colors
    val haptics = LocalHapticFeedback.current
    val bg = when {
        !enabled -> c.inputFill
        destructive -> c.statusError
        primary -> c.accent
        else -> c.glassSurfaceElevated
    }
    val fg = when {
        !enabled -> c.textMuted
        destructive -> Color.White
        primary -> c.onAccent
        else -> c.textPrimary
    }
    val borderColor = if (primary || destructive) Color.Transparent else c.glassBorder

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = if (borderColor == Color.Transparent) null else BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = RLiveTheme.colors.textPrimary,
    size: Dp = 48.dp,
    onClick: () -> Unit
) {
    val c = RLiveTheme.colors
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(c.glassSurfaceElevated)
            .border(1.dp, c.glassBorder, CircleShape)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun StatusBadge(
    status: LiveStatus,
    modifier: Modifier = Modifier
) {
    val trackingType = when (status) {
        LiveStatus.VERIFIED_LIVE -> TrackingSourceType.VERIFIED_GPS
        LiveStatus.COMMUNITY_GPS -> TrackingSourceType.COMMUNITY_GPS
        LiveStatus.ESTIMATED, LiveStatus.TIMETABLE_BASED -> TrackingSourceType.ESTIMATED_LOCATION
        LiveStatus.DATA_UNAVAILABLE -> TrackingSourceType.TRACKING_UNAVAILABLE
    }
    TrackingBadge(sourceType = trackingType, modifier = modifier)
}

@Composable
fun TrackingBadge(
    sourceType: TrackingSourceType,
    confidencePercent: Int? = null,
    modifier: Modifier = Modifier
) {
    val c = RLiveTheme.colors
    val dotColor = when (sourceType) {
        TrackingSourceType.VERIFIED_GPS -> c.statusLive
        TrackingSourceType.COMMUNITY_GPS -> c.statusCommunity
        TrackingSourceType.ESTIMATED_LOCATION -> c.statusEstimated
        TrackingSourceType.TRACKING_UNAVAILABLE -> c.statusUnavailable
    }
    val textColor = when {
        c.isLight && sourceType == TrackingSourceType.VERIFIED_GPS -> Color(0xFF146C3A)
        c.isLight && sourceType == TrackingSourceType.COMMUNITY_GPS -> Color(0xFF3C45B2)
        c.isLight && sourceType == TrackingSourceType.ESTIMATED_LOCATION -> Color(0xFF7A5200)
        c.isLight -> c.textSecondary
        else -> dotColor
    }
    val label = if (confidencePercent != null) {
        "${sourceType.displayLabel} · $confidencePercent%"
    } else sourceType.displayLabel

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(dotColor.copy(alpha = if (c.isLight) 0.14f else 0.18f))
            .border(1.dp, dotColor.copy(alpha = if (c.isLight) 0.36f else 0.42f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun LineBadgeChip(
    code: String,
    colorHex: String,
    textColorHex: String = "#FFFFFF",
    modifier: Modifier = Modifier
) {
    val bg = Color(GeoUtils.parseColorHex(colorHex))
    val fg = Color(GeoUtils.parseColorHex(textColorHex))
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = RLiveTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = c.accentText,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun FilterPillChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = RLiveTheme.colors
    val haptics = LocalHapticFeedback.current
    val bg = if (selected) c.accent else c.glassSurface
    val fg = if (selected) c.onAccent else c.textPrimary
    val border = if (selected) Color.Transparent else c.glassBorder
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun ThinGlassDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(RLiveTheme.colors.divider)
    )
}
