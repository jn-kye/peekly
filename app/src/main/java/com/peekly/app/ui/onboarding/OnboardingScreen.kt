package com.peekly.app.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.domain.model.Category
import com.peekly.app.ui.designsystem.PeeklyCalmMark
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val firstTaskTitle by viewModel.firstTaskTitle.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.syncFromPreferences()
    }

    LaunchedEffect(categories) {
        if (selectedCategoryId == null && categories.isNotEmpty()) {
            viewModel.selectCategory(categories.first().id)
        }
    }

    AnimatedContent(
        targetState = showSplash,
        transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(280)) },
        label = "onboarding_stage"
    ) { isSplash ->
        if (isSplash) {
            ClearSkySplash(onContinue = { showSplash = false })
        } else {
            ClearSkyTour(
                categories = categories,
                userName = userName,
                onUserNameChange = viewModel::updateUserName,
                firstTaskTitle = firstTaskTitle,
                onFirstTaskChange = viewModel::updateFirstTaskTitle,
                selectedCategoryId = selectedCategoryId,
                onSelectCategory = viewModel::selectCategory,
                onSkip = { viewModel.completeOnboarding(addFirstTask = false) },
                onFinish = { viewModel.completeOnboarding(addFirstTask = true) }
            )
        }
    }
}

@Composable
private fun ClearSkySplash(
    onContinue: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val drift = rememberInfiniteTransition(label = "cloud_drift")
    val shiftA by drift.animateFloat(
        initialValue = -14f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing), RepeatMode.Reverse),
        label = "shift_a"
    )
    val shiftB by drift.animateFloat(
        initialValue = 12f,
        targetValue = -16f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "shift_b"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF1368E0),
                        0.44f to Color(0xFF3E96FF),
                        0.76f to Color(0xFF8EC6FF),
                        1f to Color(0xFFDCEEFF)
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onContinue()
            }
    ) {
        // Drifting clouds and bottom cloud bank (zero sparkles)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawOval(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(-w * 0.12f + shiftA, h * 0.22f),
                size = Size(w * 0.48f, h * 0.085f)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(w * 0.62f + shiftB, h * 0.34f),
                size = Size(w * 0.50f, h * 0.075f)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(-w * 0.08f + shiftA * 0.7f, h * 0.58f),
                size = Size(w * 0.40f, h * 0.07f)
            )

            val backBank = Path().apply {
                moveTo(0f, h * 0.85f)
                quadraticTo(w * 0.18f, h * 0.79f, w * 0.34f, h * 0.83f)
                quadraticTo(w * 0.52f, h * 0.77f, w * 0.72f, h * 0.82f)
                quadraticTo(w * 0.88f, h * 0.78f, w, h * 0.84f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(backBank, Color.White.copy(alpha = 0.56f))

            val frontBank = Path().apply {
                moveTo(0f, h * 0.89f)
                quadraticTo(w * 0.22f, h * 0.84f, w * 0.42f, h * 0.88f)
                quadraticTo(w * 0.64f, h * 0.83f, w * 0.82f, h * 0.87f)
                quadraticTo(w * 0.94f, h * 0.85f, w, h * 0.88f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(frontBank, Color.White.copy(alpha = 0.93f))
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = Color(0xFF0A3782).copy(alpha = 0.28f),
                    spotColor = Color(0xFF0A3782).copy(alpha = 0.28f)
                )
            ) {
                PeeklyCalmMark(sizeDp = 84)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Peekly",
                fontSize = 44.sp,
                lineHeight = 48.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.4).sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your week, in clear sight.",
                fontSize = 18.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                color = Color.White.copy(alpha = 0.95f)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 30.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = Color(0xFF0F356B),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Tap anywhere to continue",
                style = PeeklyType.footnote.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF0F356B)
            )
        }
    }
}

@Composable
private fun ClearSkyTour(
    categories: List<Category>,
    userName: String,
    onUserNameChange: (String) -> Unit,
    firstTaskTitle: String,
    onFirstTaskChange: (String) -> Unit,
    selectedCategoryId: Long?,
    onSelectCategory: (Long) -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    val skyBrush = when (pagerState.currentPage) {
        0 -> Brush.verticalGradient(
            listOf(Color(0xFF1B6FE3), Color(0xFF4499FF), Color(0xFF90C8FF), Color(0xFFC5E2FF))
        )
        1 -> Brush.verticalGradient(
            listOf(Color(0xFF1769D8), Color(0xFF2F8EE0), Color(0xFF6FBCE8), Color(0xFFBCE2F2))
        )
        else -> Brush.verticalGradient(
            listOf(Color(0xFF1E6EE2), Color(0xFF4EA1FF), Color(0xFF9DD0FF), Color(0xFFE7F3FF))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(skyBrush)
    ) {
        // Subtle calm cloud silhouettes (zero sparkles)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawOval(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(w * 0.56f, h * 0.13f),
                size = Size(w * 0.52f, h * 0.08f)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(-w * 0.14f, h * 0.44f),
                size = Size(w * 0.46f, h * 0.075f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            if (pagerState.currentPage < 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Peekly",
                        style = PeeklyType.headline,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable(onClick = onSkip)
                            .padding(horizontal = 13.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Skip",
                            style = PeeklyType.footnote,
                            color = Color.White
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (page) {
                    0 -> StepOneFloatingPreview()
                    1 -> StepTwoInteractiveCapture()
                    else -> StepThreePersonalizeSheet(
                        userName = userName,
                        onUserNameChange = onUserNameChange,
                        firstTaskTitle = firstTaskTitle,
                        onFirstTaskChange = onFirstTaskChange,
                        categories = categories,
                        selectedCategoryId = selectedCategoryId,
                        onSelectCategory = onSelectCategory,
                        onDone = onFinish
                    )
                }
            }

            if (pagerState.currentPage < 2) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        repeat(3) { idx ->
                            val active = pagerState.currentPage == idx
                            val dotW by animateDpAsState(
                                targetValue = if (active) 22.dp else 7.dp,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "sky_dot"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (active) Color.White else Color.White.copy(alpha = 0.45f),
                                label = "sky_dot_color"
                            )
                            Box(
                                modifier = Modifier
                                    .height(6.5.dp)
                                    .width(dotW)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = RoundedCornerShape(999.dp),
                                ambientColor = Color(0xFF0A3782).copy(alpha = 0.25f),
                                spotColor = Color(0xFF0A3782).copy(alpha = 0.25f)
                            ),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0B4EA8)
                        )
                    ) {
                        Text(
                            text = if (pagerState.currentPage == 0) "Continue" else "Next",
                            style = PeeklyType.headline
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepOneFloatingPreview() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(80)
        visible = true
    }

    val days = listOf("M" to "21", "T" to "22", "W" to "23", "T" to "24", "F" to "25", "S" to "26", "S" to "27")
    val previewBlocks = listOf(
        Triple("09:00", "CS 201 Lecture", 0xFF5856D6L),
        Triple("14:00", "Org Sync", 0xFF30B0C7L),
        Triple("17:30", "Evening Run", 0xFF34C759L)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                initialOffsetY = { it / 4 }
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(294.dp)
            ) {
                // Tilted 7-day strip card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .offset(y = 6.dp)
                        .rotate(-2.2f),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.97f),
                    shadowElevation = 14.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        days.forEachIndexed { idx, (label, num) ->
                            val selected = idx == 5
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = PeeklyType.caption,
                                    color = if (selected) Color(0xFF0062CC) else Color(0xFF525257)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) Color(0xFF0062CC) else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = num,
                                        style = PeeklyType.caption.tabular(),
                                        color = if (selected) Color.White else Color(0xFF111111)
                                    )
                                }
                            }
                        }
                    }
                }

                // Tilted main calm blocks card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = 82.dp)
                        .rotate(1.1f),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.97f),
                    shadowElevation = 18.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        previewBlocks.forEach { (time, title, argb) ->
                            val palette = categoryBlockPalette(argb, isDark = false)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(palette.container)
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = time,
                                        style = PeeklyType.caption.tabular(),
                                        color = palette.time
                                    )
                                    Text(
                                        text = title,
                                        style = PeeklyType.footnote.copy(fontWeight = FontWeight.Bold),
                                        color = palette.title
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .border(1.8.dp, palette.checkBorder, CircleShape)
                                )
                            }
                        }
                    }
                }

                // "All synced" status pill
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-2).dp, y = (-4).dp)
                        .rotate(-3f),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White,
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF34C759))
                        )
                        Text(
                            text = "All synced",
                            style = PeeklyType.caption.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0B4EA8)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        EditorialHeadline(lead = "See your week,", italic = "effortlessly.")
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "One calm canvas for classes, orgs, habits, and open hours.",
            style = PeeklyType.subheadline,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StepTwoInteractiveCapture() {
    val haptics = LocalHapticFeedback.current
    val samples = remember {
        listOf(
            "Buy groceries" to 0xFFFF9500L,
            "Draft slides" to 0xFF30B0C7L,
            "Review notes" to 0xFF5856D6L
        )
    }
    val scheduled = remember { mutableStateListOf("Buy groceries") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color.White.copy(alpha = 0.97f),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today",
                        style = PeeklyType.title3,
                        color = Color(0xFF111111)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFE3F4FA))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${scheduled.size} slotted",
                            style = PeeklyType.caption.tabular(),
                            color = Color(0xFF0E5A78)
                        )
                    }
                }

                if (scheduled.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF4F6FA))
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap a thought below",
                            style = PeeklyType.footnote,
                            color = Color(0xFF525257)
                        )
                    }
                } else {
                    scheduled.forEach { title ->
                        val argb = samples.firstOrNull { it.first == title }?.second ?: 0xFF5856D6L
                        val palette = categoryBlockPalette(argb, isDark = false)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(palette.container)
                                .padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = palette.time,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = title,
                                style = PeeklyType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.title
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            samples.forEach { (title, argb) ->
                val added = title in scheduled
                val chipAlpha by animateFloatAsState(
                    targetValue = if (added) 0.72f else 1f,
                    label = "chip_alpha"
                )
                Row(
                    modifier = Modifier
                        .alpha(chipAlpha)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (added) Color.White.copy(alpha = 0.78f) else Color.White)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (added) scheduled.remove(title) else scheduled.add(title)
                        }
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                    )
                    Text(
                        text = title,
                        style = PeeklyType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF1C1C1E)
                    )
                    Icon(
                        imageVector = if (added) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color(0xFF0062CC),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(34.dp))
        EditorialHeadline(lead = "Drop thoughts,", italic = "breathe easy.")
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Park ideas by voice or tap. Drag them onto your week whenever you’re ready.",
            style = PeeklyType.subheadline,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StepThreePersonalizeSheet(
    userName: String,
    onUserNameChange: (String) -> Unit,
    firstTaskTitle: String,
    onFirstTaskChange: (String) -> Unit,
    categories: List<Category>,
    selectedCategoryId: Long?,
    onSelectCategory: (Long) -> Unit,
    onDone: () -> Unit
) {
    val colors = PeeklyTheme.colors

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            PeeklyCalmMark(sizeDp = 68)
            Spacer(modifier = Modifier.height(16.dp))
            EditorialHeadline(lead = "Your quiet", italic = "head start.")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Personalize your greeting and drop one task if you like.",
                style = PeeklyType.subheadline,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = colors.surface,
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "First name (optional)",
                    style = PeeklyType.caption.copy(fontWeight = FontWeight.Bold),
                    color = colors.labelSecondary
                )
                OutlinedTextField(
                    value = userName,
                    onValueChange = onUserNameChange,
                    placeholder = {
                        Text(
                            text = "e.g., John",
                            style = PeeklyType.subheadline,
                            color = colors.labelSecondary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surfaceSecondary,
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.separator,
                        focusedTextColor = colors.labelPrimary,
                        unfocusedTextColor = colors.labelPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "First task (optional)",
                    style = PeeklyType.caption.copy(fontWeight = FontWeight.Bold),
                    color = colors.labelSecondary
                )
                OutlinedTextField(
                    value = firstTaskTitle,
                    onValueChange = onFirstTaskChange,
                    placeholder = {
                        Text(
                            text = "e.g., Finish Lab 4 writeup",
                            style = PeeklyType.subheadline,
                            color = colors.labelSecondary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onDone() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surfaceSecondary,
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.separator,
                        focusedTextColor = colors.labelPrimary,
                        unfocusedTextColor = colors.labelPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (categories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { category ->
                            val selected = category.id == selectedCategoryId
                            val palette = categoryBlockPalette(category.colorArgb, colors.isDark)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) palette.container else colors.surfaceSecondary)
                                    .clickable { onSelectCategory(category.id) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palette.dot)
                                )
                                Text(
                                    text = category.name.substringBefore(" /"),
                                    style = PeeklyType.caption.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) palette.title else colors.labelPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0062CC),
                        contentColor = Color.White
                    )
                ) {
                    Text(text = "Let’s go", style = PeeklyType.headline)
                }
            }
        }
    }
}

@Composable
private fun EditorialHeadline(
    lead: String,
    italic: String
) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                )
            ) {
                append(lead)
                append('\n')
            }
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.2).sp
                )
            ) {
                append(italic)
            }
        },
        fontSize = 31.sp,
        lineHeight = 35.sp,
        color = Color.White,
        textAlign = TextAlign.Center
    )
}
