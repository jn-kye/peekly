package com.peekly.app.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class PeeklyTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("Today", Icons.Rounded.CalendarToday, Icons.Outlined.CalendarToday),
    WEEK("Week", Icons.Rounded.DateRange, Icons.Outlined.DateRange),
    BACKLOG("Backlog", Icons.Rounded.Checklist, Icons.Outlined.Checklist),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun PeeklyInsetCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PeeklyTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (colors.isDark) {
                    Modifier.border(0.5.dp, colors.separator, shape)
                } else {
                    Modifier.shadow(
                        elevation = 2.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.04f),
                        spotColor = Color.Black.copy(alpha = 0.04f)
                    )
                }
            ),
        shape = shape,
        color = colors.surface
    ) {
        Column(content = content)
    }
}

@Composable
fun PeeklyHairlineDivider(
    modifier: Modifier = Modifier
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = PeeklyTheme.colors.separator
    )
}

@Composable
fun PeeklyCheckbox(
    checked: Boolean,
    onToggle: () -> Unit,
    borderColor: Color,
    checkedColor: Color = PeeklyTheme.colors.semanticGreen,
    modifier: Modifier = Modifier,
    contentDescriptionLabel: String = "Toggle completion"
) {
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "checkbox_scale"
    )
    val fillColor by animateColorAsState(
        targetValue = if (checked) checkedColor else Color.Transparent,
        label = "checkbox_fill"
    )
    val ringColor by animateColorAsState(
        targetValue = if (checked) checkedColor else borderColor,
        label = "checkbox_ring"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = contentDescriptionLabel }
            .clickable(
                role = Role.Checkbox,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(23.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(fillColor)
                .border(1.8.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Calm tinted time block placed directly on the canvas — no outer card wrapper,
 * no left vertical stripe bar, hue-matched high-contrast typography.
 */
@Composable
fun PeeklyTimeBlock(
    title: String,
    timeLabel: String,
    palette: CategoryBlockPalette,
    isCompleted: Boolean,
    showCheckbox: Boolean,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentAlpha by animateFloatAsState(
        targetValue = if (isCompleted) 0.56f else 1f,
        label = "block_alpha"
    )
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.container)
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            .alpha(contentAlpha),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = timeLabel,
                style = PeeklyType.footnote.tabular(),
                color = palette.time,
                maxLines = 1
            )
            Text(
                text = title,
                style = PeeklyType.headline.copy(
                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = palette.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showCheckbox) {
            PeeklyCheckbox(
                checked = isCompleted,
                onToggle = onToggleComplete,
                borderColor = palette.checkBorder,
                checkedColor = palette.dot,
                contentDescriptionLabel = "Mark $title ${if (isCompleted) "incomplete" else "complete"}"
            )
        } else {
            Spacer(modifier = Modifier.width(12.dp))
        }
    }
}

@Composable
fun PeeklyFloatingActionPill(
    onQuickAdd: () -> Unit,
    onVoiceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PeeklyTheme.colors
    val pillShape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .shadow(
                elevation = if (colors.isDark) 8.dp else 10.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.4f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.4f else 0.10f)
            )
            .clip(pillShape)
            .background(
                if (colors.isDark) Color(0xEB2C2C2E) else Color(0xEBFFFFFF)
            )
            .border(
                width = 0.5.dp,
                color = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
                shape = pillShape
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.accentBlueContainer)
                .clickable(onClick = onQuickAdd)
                .semantics { contentDescription = "Add task or event" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = colors.accentBlue,
                modifier = Modifier.size(21.dp)
            )
        }
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .width(0.5.dp)
                .height(20.dp)
                .background(colors.separator)
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onVoiceClick)
                .semantics { contentDescription = "Voice scheduling" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = colors.accentBlue,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun PeeklyBottomBar(
    currentTab: PeeklyTab,
    onSelectTab: (PeeklyTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PeeklyTheme.colors
    val haptics = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.barGlass)
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PeeklyTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val tint by animateColorAsState(
                    targetValue = if (selected) colors.accentBlue else colors.labelTertiary,
                    animationSpec = tween(durationMillis = 180),
                    label = "tab_tint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 1f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = 540f
                    ),
                    label = "tab_icon_scale"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tab)
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier
                            .size(22.dp)
                            .scale(iconScale)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        style = PeeklyType.caption.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Calm GPU-friendly shimmer brush used by loading skeletons on cold launch.
 */
@Composable
fun rememberPeeklyShimmerBrush(): Brush {
    val isDark = PeeklyTheme.colors.isDark
    val colors = if (isDark) {
        listOf(Color(0xFF1E2026), Color(0xFF2A2D36), Color(0xFF1E2026))
    } else {
        listOf(Color(0xFFE6E8F0), Color(0xFFF4F5FA), Color(0xFFE6E8F0))
    }
    val transition = rememberInfiniteTransition(label = "peekly_shimmer")
    val translate by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    return Brush.linearGradient(
        colors = colors,
        start = Offset(translate, 0f),
        end = Offset(translate + 360f, 180f)
    )
}

/**
 * Concept A — "Sky Window P" brand mark (zero sparkles).
 */
@Composable
fun PeeklyCalmMark(
    modifier: Modifier = Modifier,
    sizeDp: Int = 56
) {
    Canvas(modifier = modifier.size(sizeDp.dp)) {
        val s = size.width / 200f
        val skyBrush = Brush.linearGradient(
            colorStops = arrayOf(
                0f to Color(0xFF1464DC),
                0.55f to Color(0xFF2D8EFF),
                1f to Color(0xFF6AC2FF)
            ),
            start = Offset.Zero,
            end = Offset(170f * s, 200f * s)
        )
        val sunBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFE484), Color(0xFFFFAA2B)),
            startY = 82f * s,
            endY = 118f * s
        )

        val tilePath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect = Rect(0f, 0f, size.width, size.height),
                    cornerRadius = CornerRadius(46f * s, 46f * s)
                )
            )
        }

        clipPath(tilePath) {
            drawRect(brush = skyBrush)
            // Soft top sheen
            drawOval(
                color = Color.White.copy(alpha = 0.12f),
                topLeft = Offset(-14f * s, -18f * s),
                size = Size(176f * s, 84f * s)
            )
        }

        // Bold white sculptural P
        val pPath = Path().apply {
            moveTo(58f * s, 46f * s)
            lineTo(112f * s, 46f * s)
            cubicTo(139f * s, 46f * s, 158f * s, 64f * s, 158f * s, 90f * s)
            cubicTo(158f * s, 116f * s, 139f * s, 134f * s, 112f * s, 134f * s)
            lineTo(88f * s, 134f * s)
            lineTo(88f * s, 152f * s)
            cubicTo(88f * s, 160f * s, 82f * s, 166f * s, 74f * s, 166f * s)
            lineTo(72f * s, 166f * s)
            cubicTo(64f * s, 166f * s, 58f * s, 160f * s, 58f * s, 152f * s)
            close()
        }
        drawPath(path = pPath, color = Color.White)

        // Sky window counter with peeking sun and soft cloud puffs
        val counterPath = Path().apply {
            addOval(Rect(center = Offset(111f * s, 90f * s), radius = 26f * s))
        }
        clipPath(counterPath) {
            drawRect(brush = skyBrush)
            drawCircle(
                brush = sunBrush,
                radius = 18f * s,
                center = Offset(111f * s, 100f * s)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(78f * s, 107f * s),
                size = Size(36f * s, 18f * s)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(106f * s, 110f * s),
                size = Size(32f * s, 16f * s)
            )
        }
    }
}

/**
 * Atmospheric Morning Sky (Light) / Twilight (Dark) header wash with zero sparkles.
 */
@Composable
fun ClearSkyHeaderWash(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp)
    ) {
        val w = size.width
        val h = size.height
        val brush = if (isDark) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF0D2954),
                    0.56f to Color(0xFF09172E),
                    1f to Color.Transparent
                )
            )
        } else {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0xFFC7E4FF),
                    0.52f to Color(0xFFE7F3FF),
                    1f to Color.Transparent
                )
            )
        }
        drawRect(brush = brush)

        if (isDark) {
            // Quiet lunar halo
            drawCircle(
                color = Color(0xFF64B5FF).copy(alpha = 0.12f),
                radius = w * 0.14f,
                center = Offset(w * 0.85f, h * 0.28f)
            )
        } else {
            // Soft morning cloud silhouettes
            drawOval(
                color = Color.White.copy(alpha = 0.44f),
                topLeft = Offset(w * 0.62f, h * 0.18f),
                size = Size(w * 0.48f, h * 0.26f)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.34f),
                topLeft = Offset(-w * 0.08f, h * 0.34f),
                size = Size(w * 0.42f, h * 0.22f)
            )
        }
    }
}

@Composable
fun PeeklyEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = PeeklyTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PeeklyCalmMark(sizeDp = 58)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = PeeklyType.title3,
            color = colors.labelPrimary
        )
        Text(
            text = subtitle,
            style = PeeklyType.subheadline,
            color = colors.labelSecondary
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.accentBlueContainer)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = PeeklyType.footnote,
                    color = colors.accentBlueOnContainer
                )
            }
        }
    }
}
