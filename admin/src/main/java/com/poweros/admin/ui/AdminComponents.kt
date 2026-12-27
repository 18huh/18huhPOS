package com.poweros.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.poweros.admin.QueryStatus
import com.poweros.admin.R
import com.poweros.admin.ReleaseArea
import com.poweros.admin.TeamRole

@Composable
fun AdminAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val g = LocalAdminGlass.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(g.bgBase)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.meshOrbA, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.08f),
                    radius = size.maxDimension * 0.56f
                ),
                radius = size.maxDimension * 0.56f,
                center = Offset(size.width * 0.88f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.meshOrbB, Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.30f),
                    radius = size.maxDimension * 0.48f
                ),
                radius = size.maxDimension * 0.48f,
                center = Offset(size.width * 0.12f, size.height * 0.30f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.meshOrbC, Color.Transparent),
                    center = Offset(size.width * 0.65f, size.height * 0.88f),
                    radius = size.maxDimension * 0.48f
                ),
                radius = size.maxDimension * 0.48f,
                center = Offset(size.width * 0.65f, size.height * 0.88f)
            )
        }
        content()
    }
}

@Composable
fun AdminSectionCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val g = LocalAdminGlass.current
    val shape = RoundedCornerShape(20.dp)
    val borderBrush = if (borderColor != null) {
        Brush.verticalGradient(
            listOf(borderColor.copy(alpha = 0.72f), borderColor.copy(alpha = 0.25f))
        )
    } else {
        Brush.verticalGradient(listOf(g.borderHighlight, g.borderSubtle))
    }

    val fillBrush = if (containerColor != null) {
        Brush.linearGradient(listOf(containerColor, containerColor.copy(alpha = (containerColor.alpha * 0.88f).coerceIn(0f, 1f))))
    } else {
        Brush.linearGradient(listOf(g.cardTop, g.cardBottom))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (g.isDark) 10.dp else 5.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (g.isDark) 0.34f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (g.isDark) 0.34f else 0.08f)
            )
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, borderBrush, shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun ChannelPill(channel: String, modifier: Modifier = Modifier) {
    val g = LocalAdminGlass.current
    val (fg, bg) = when (channel.trim().lowercase()) {
        "stable" -> g.success to g.successSoft
        "canary" -> g.danger to g.dangerSoft
        else -> g.warning to g.warningSoft
    }
    StatusPill(label = channel.uppercase(), color = fg, containerColor = bg, modifier = modifier)
}

@Composable
fun AreaBadge(area: ReleaseArea, modifier: Modifier = Modifier) {
    val g = LocalAdminGlass.current
    val (fg, bg) = when (area) {
        ReleaseArea.PRIMARY -> g.primary to g.primarySoft
        ReleaseArea.REGIONAL -> g.teal to g.tealSoft
        ReleaseArea.HOTFIX -> g.warning to g.warningSoft
    }
    StatusPill(label = area.shortLabel.uppercase(), color = fg, containerColor = bg, modifier = modifier)
}

@Composable
fun TeamRoleBadge(role: TeamRole, modifier: Modifier = Modifier) {
    val g = LocalAdminGlass.current
    StatusPill(
        label = role.label.uppercase(),
        color = g.primary,
        containerColor = g.primarySoft,
        modifier = modifier
    )
}

@Composable
fun QueryStatusBadge(status: QueryStatus, modifier: Modifier = Modifier) {
    val g = LocalAdminGlass.current
    val (fg, bg) = when (status) {
        QueryStatus.OPEN -> g.danger to g.dangerSoft
        QueryStatus.INVESTIGATING -> g.warning to g.warningSoft
        QueryStatus.SCHEDULED -> g.primary to g.primarySoft
        QueryStatus.RESOLVED -> g.success to g.successSoft
    }
    StatusPill(label = status.label.uppercase(), color = fg, containerColor = bg, modifier = modifier)
}

@Composable
fun StatusPill(label: String, color: Color, containerColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = containerColor,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(9.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val g = LocalAdminGlass.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(g.cardElevated)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(g.borderHighlight, g.borderSubtle)),
                shape
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = g.textMuted,
                maxLines = 1
            )
        }
    }
}

/**
 * Distinct Developer Portal logo badge visually paired with the User Portal badge,
 * using an indigo-violet frosted ring and ops status dot.
 */
@Composable
fun DeveloperPortalBadge(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val g = LocalAdminGlass.current
    Box(modifier = modifier.size(size + 4.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF0A1229))
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(g.primary, g.teal)),
                    shape = RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.poweros_brand_mark),
                contentDescription = "PowerOS Developer Portal logo",
                modifier = Modifier.size(size * 0.86f),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(13.dp)
                .clip(CircleShape)
                .background(g.primary)
                .border(1.5.dp, g.bgBase, CircleShape)
        )
    }
}
