package com.example.updater.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.SyncState

@Composable
fun AmbientMeshBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val g = LocalUserGlass.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(g.bgBase)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.meshOrbA, Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.08f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.12f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.meshOrbB, Color.Transparent),
                    center = Offset(size.width * 0.90f, size.height * 0.24f),
                    radius = size.maxDimension * 0.50f
                ),
                radius = size.maxDimension * 0.50f,
                center = Offset(size.width * 0.90f, size.height * 0.24f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.meshOrbC, Color.Transparent),
                    center = Offset(size.width * 0.35f, size.height * 0.88f),
                    radius = size.maxDimension * 0.48f
                ),
                radius = size.maxDimension * 0.48f,
                center = Offset(size.width * 0.35f, size.height * 0.88f)
            )
        }
        content()
    }
}

@Composable
fun FrostedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    accentBorder: Color? = null,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val g = LocalUserGlass.current
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentBorder != null) {
        Brush.verticalGradient(
            listOf(
                accentBorder.copy(alpha = if (g.isDark) 0.72f else 0.55f),
                accentBorder.copy(alpha = if (g.isDark) 0.26f else 0.22f)
            )
        )
    } else {
        Brush.verticalGradient(listOf(g.borderHighlight, g.borderSubtle))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (g.isDark) 10.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (g.isDark) 0.35f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (g.isDark) 0.35f else 0.08f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(g.cardTop, g.cardBottom)
                )
            )
            .border(1.dp, borderBrush, shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun GlassPill(
    text: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun SyncStatePill(
    syncState: SyncState,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    val (fg, bg, dot) = when (syncState) {
        SyncState.SYNCED -> Triple(g.success, g.successSoft, g.success)
        SyncState.CHECKING -> Triple(g.accent, g.accentSoft, g.accent)
        SyncState.FALLBACK -> Triple(g.warning, g.warningSoft, g.warning)
        SyncState.OFFLINE -> Triple(g.textMuted, g.cardElevated, g.textMuted)
        SyncState.ERROR -> Triple(g.danger, g.dangerSoft, g.danger)
    }
    Surface(
        modifier = modifier,
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Text(
                text = syncState.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PowerOsMainLogo(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Color(0xFF0A1229))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(g.accent.copy(alpha = 0.85f), g.info.copy(alpha = 0.65f))
                ),
                shape = RoundedCornerShape(size * 0.28f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.poweros_brand_mark),
            contentDescription = "PowerOS-Updater brand mark",
            modifier = Modifier.size(size * 0.90f),
            contentScale = ContentScale.Crop
        )
    }
}

/**
 * Distinct User Portal badge visually tied to the PowerOS-Updater main mark
 * via a cyan/teal frosted ring and shield accent.
 */
@Composable
fun UserPortalBadge(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    Box(modifier = modifier.size(size + 4.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF0A1229))
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(g.accent, g.success)),
                    shape = RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.poweros_brand_mark),
                contentDescription = "PowerOS User Portal logo",
                modifier = Modifier.size(size * 0.86f),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(13.dp)
                .clip(CircleShape)
                .background(g.accent)
                .border(1.5.dp, g.bgBase, CircleShape)
        )
    }
}
