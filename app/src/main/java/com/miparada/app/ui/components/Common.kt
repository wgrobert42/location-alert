package com.miparada.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miparada.app.R
import com.miparada.app.ui.theme.Ink
import com.miparada.app.ui.theme.Orange
import com.miparada.app.ui.theme.White

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Orange,
    content: Color = White,
    height: Dp = 58.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .height(height)
            .pressClickable(shape = CircleShape, pressedScale = 0.96f, enabled = enabled, onClick = onClick)
            .background(if (enabled) container else container.copy(alpha = 0.4f))
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = content)
    }
}

@Composable
fun CircleIconButton(
    painter: Painter,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 46.dp,
    elevated: Boolean = true,
) {
    Box(
        modifier
            .size(size)
            .then(if (elevated) Modifier.shadow(6.dp, CircleShape) else Modifier)
            .pressClickable(shape = CircleShape, pressedScale = 0.88f, onClick = onClick)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painter, contentDescription, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

/** Black circle with an arrow, as on the orange call-to-action cards. */
@Composable
fun ArrowCircle(container: Color = Ink, tint: Color = White) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        @Suppress("DEPRECATION")
        Icon(Icons.Filled.ArrowForward, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Big orange card with a title, subtitle and arrow — the app's main call to action. */
@Composable
fun ActionCard(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .pressClickable(shape = RoundedCornerShape(26.dp), pressedScale = 0.97f, onClick = onClick)
            .background(Orange)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        ArrowCircle()
    }
}

@Composable
fun SoftCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(
        modifier
            .then(
                if (onClick != null) Modifier.pressClickable(shape = RoundedCornerShape(24.dp), pressedScale = 0.97f, onClick = onClick)
                else Modifier.clip(RoundedCornerShape(24.dp)),
            )
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(18.dp),
    ) { content() }
}

@Composable
fun InkCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.inverseSurface)
            .padding(18.dp),
    ) { content() }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.surfaceVariant,
        tween(260), label = "pillBg",
    )
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface,
        tween(260), label = "pillFg",
    )
    Box(
        Modifier
            .pressClickable(shape = CircleShape, pressedScale = 0.92f, onClick = onClick)
            .drawBehind { drawRect(bg) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) { Text(text, style = MaterialTheme.typography.labelMedium, color = fg) }
}

/** A notice with an action, used for missing permissions or battery limits. */
@Composable
fun NoticeCard(title: String, text: String, action: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Orange.copy(alpha = 0.10f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            action,
            style = MaterialTheme.typography.labelLarge,
            color = Orange,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        )
    }
}

@DrawableRes
fun favoriteIcon(icon: String): Int = when (icon) {
    "home" -> R.drawable.ic_pin
    "work" -> R.drawable.ic_work
    else -> R.drawable.ic_star_border
}

@Composable
fun IconBadge(@DrawableRes icon: Int, container: Color = Orange.copy(alpha = 0.12f), tint: Color = Orange, size: Dp = 42.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}
