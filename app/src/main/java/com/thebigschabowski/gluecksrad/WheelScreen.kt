package com.thebigschabowski.gluecksrad

import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private val QuarticEaseOut = Easing { t -> 1f - (1f - t).pow(4) }

private const val TRIPLE_TAP_WINDOW_MS = 450L
private const val SINGLE_TAP_SPIN_DELAY_MS = 340L
private const val MAX_TAP_DURATION_MS = 380L
private const val MAX_TAP_DIST_PX = 24f

@Composable
fun WheelScreen(
    onDarkThemeChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current

    val rotation = remember { Animatable(0f) }
    val pointerDeflection = remember { Animatable(0f) }

    var labels by remember { mutableStateOf(WheelPreferences.loadLabels(context)) }
    var activeTheme by remember { mutableStateOf(WheelPreferences.loadTheme(context)) }
    var themeTransitionDir by remember { mutableIntStateOf(1) }

    var soundEnabled by remember { mutableStateOf(WheelPreferences.loadSoundEnabled(context)) }
    var showResultCaption by remember { mutableStateOf(WheelPreferences.loadShowCaption(context)) }
    var isSpinning by remember { mutableStateOf(false) }
    var hasSpunOnce by remember { mutableStateOf(false) }
    var selectedSegment by remember { mutableStateOf<WheelSegment?>(null) }
    var spinJob by remember { mutableStateOf<Job?>(null) }

    var isEditMode by remember { mutableStateOf(false) }
    var editingSegmentIndex by remember { mutableStateOf<Int?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val screenBgColor by animateColorAsState(
        targetValue = activeTheme.screenBgColor,
        animationSpec = tween(260),
        label = "screenBgColor",
    )

    LaunchedEffect(activeTheme.isDarkTheme) {
        onDarkThemeChanged(activeTheme.isDarkTheme)
    }

    BackHandler(enabled = isEditMode) {
        isEditMode = false
        editingSegmentIndex = null
    }

    val soundPlayer = remember { TickSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    fun switchTheme(newTheme: WheelTheme, direction: Int) {
        if (newTheme == activeTheme) return
        themeTransitionDir = if (direction >= 0) 1 else -1
        activeTheme = newTheme
        WheelPreferences.saveTheme(context, newTheme)
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun triggerSpokeFeedback(direction: Int, intensity: Float = 1f) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (soundEnabled) {
            soundPlayer.playTick(volume = (0.45f + 0.45f * intensity).coerceIn(0.35f, 0.9f))
        }
        val kick = (if (direction >= 0) -6.5f else 6.5f) * intensity.coerceIn(0.5f, 1.0f)
        scope.launch {
            pointerDeflection.snapTo(kick)
            pointerDeflection.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh,
                ),
            )
        }
    }

    fun startRandomSpin(direction: Int, speedFactor: Float) {
        spinJob?.cancel()
        selectedSegment = null
        hasSpunOnce = true
        isSpinning = true

        val plan = WheelPhysics.computeRandomSpinTarget(
            currentAngle = rotation.value,
            direction = direction,
            speedFactor = speedFactor,
        )

        spinJob = scope.launch {
            var lastSector = WheelPhysics.spokeSectorIndex(rotation.value)
            var lastAngle = rotation.value
            rotation.animateTo(
                targetValue = plan.targetAngle,
                animationSpec = tween(
                    durationMillis = plan.durationMillis,
                    easing = QuarticEaseOut,
                ),
            ) {
                val nowSector = WheelPhysics.spokeSectorIndex(value)
                if (nowSector != lastSector) {
                    val degPerFrame = abs(value - lastAngle)
                    val intensity = (degPerFrame / 10f).coerceIn(0.55f, 1.0f)
                    triggerSpokeFeedback(plan.direction, intensity)
                    lastSector = nowSector
                }
                lastAngle = value
            }

            isSpinning = false
            selectedSegment = if (showResultCaption) {
                WheelPhysics.segmentAtRotation(rotation.value)
            } else {
                null
            }
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            if (soundEnabled) {
                soundPlayer.playStop()
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBgColor),
    ) {
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()

        // Compute current active theme's geometry for the full-screen gesture layer
        val currentCardGeom = remember(activeTheme, maxW, maxH) {
            computeCardGeometry(activeTheme, maxW, maxH)
        }

        // Always keep up-to-date references for the long-lived pointerInput coroutine
        val editModeState by rememberUpdatedState(isEditMode)
        val activeThemeState by rememberUpdatedState(activeTheme)
        val spinningState by rememberUpdatedState(isSpinning)
        val selectedSegmentState by rememberUpdatedState(selectedSegment)
        val showCaptionState by rememberUpdatedState(showResultCaption)
        val cardGeomState by rememberUpdatedState(currentCardGeom)

        // Full-screen gesture layer:
        // - Play mode: swipe/drag spins the wheel, single tap on wheel spins after short delay,
        //   triple tap anywhere activates edit mode without starting a spin.
        // - Edit mode: horizontal swipe switches between the 3 visual themes, tapping a wedge
        //   opens the label edit dialog.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    var lastTapMs = 0L
                    var tapCount = 0
                    var pendingSingleTapJob: Job? = null

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = SystemClock.uptimeMillis()
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        val geom = cardGeomState
                        val inEdit = editModeState

                        // Grabbing the wheel in play mode cancels an ongoing spin
                        val wasSpinning = !inEdit && spinningState
                        if (wasSpinning) {
                            spinJob?.cancel()
                            isSpinning = false
                        }

                        var prevPos = down.position
                        var totalDragDist = 0f
                        var totalDx = 0f
                        var totalDy = 0f
                        var totalAngularDrag = 0f
                        var lastSector = WheelPhysics.spokeSectorIndex(rotation.value)

                        var pointerUp = false
                        while (!pointerUp) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (change.pressed) {
                                val currPos = change.position
                                velocityTracker.addPosition(change.uptimeMillis, currPos)

                                val dx = currPos.x - prevPos.x
                                val dy = currPos.y - prevPos.y
                                val stepDist = hypot(dx, dy)
                                totalDragDist += stepDist
                                totalDx = currPos.x - down.position.x
                                totalDy = currPos.y - down.position.y

                                if (stepDist > 0.5f) {
                                    if (!inEdit) {
                                        pendingSingleTapJob?.cancel()
                                        if (totalDragDist > 18f) {
                                            tapCount = 0
                                            if (selectedSegmentState != null) {
                                                selectedSegment = null
                                            }
                                        }
                                        val angDelta = WheelPhysics.computeAngularDelta(
                                            centerX = geom.centerPx.x,
                                            centerY = geom.centerPx.y,
                                            prevX = prevPos.x,
                                            prevY = prevPos.y,
                                            currX = currPos.x,
                                            currY = currPos.y,
                                        )
                                        totalAngularDrag += angDelta

                                        val newAngle = rotation.value + angDelta
                                        scope.launch { rotation.snapTo(newAngle) }

                                        val nowSector = WheelPhysics.spokeSectorIndex(newAngle)
                                        if (nowSector != lastSector) {
                                            triggerSpokeFeedback(if (angDelta >= 0f) 1 else -1, 0.55f)
                                            lastSector = nowSector
                                        }
                                    }
                                    prevPos = currPos
                                    change.consume()
                                }
                            } else {
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                totalDx = change.position.x - down.position.x
                                totalDy = change.position.y - down.position.y
                                pointerUp = true
                            }
                        }

                        val vel = velocityTracker.calculateVelocity()
                        val linearSpeed = hypot(vel.x, vel.y)
                        val tapDuration = SystemClock.uptimeMillis() - downTime
                        val isShortTap = totalDragDist < MAX_TAP_DIST_PX && tapDuration < MAX_TAP_DURATION_MS

                        if (editModeState) {
                            val isHorizontalSwipe = (abs(totalDx) > 70f && abs(totalDx) > abs(totalDy) * 1.2f) ||
                                (abs(vel.x) > 320f && abs(vel.x) > abs(vel.y) * 1.2f)

                            if (isHorizontalSwipe) {
                                val goNext = if (abs(totalDx) > 20f) totalDx < 0f else vel.x < 0f
                                if (goNext) {
                                    switchTheme(activeThemeState.next(), direction = 1)
                                } else {
                                    switchTheme(activeThemeState.previous(), direction = -1)
                                }
                            } else if (isShortTap) {
                                val hitIdx = WheelPhysics.segmentIndexAtPoint(
                                    tapX = down.position.x,
                                    tapY = down.position.y,
                                    centerX = geom.centerPx.x,
                                    centerY = geom.centerPx.y,
                                    discRadius = geom.discSizePx / 2f,
                                    discScaleY = activeThemeState.discScaleY,
                                    rotationDegrees = rotation.value,
                                )
                                if (hitIdx != null) {
                                    editingSegmentIndex = hitIdx
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                            }
                        } else {
                            val relX = prevPos.x - geom.centerPx.x
                            val relY = prevPos.y - geom.centerPx.y
                            val cross = relX * vel.y - relY * vel.x
                            val isSwipe = linearSpeed > 260f || abs(totalAngularDrag) > 25f

                            if (isSwipe) {
                                pendingSingleTapJob?.cancel()
                                tapCount = 0
                                val dir = when {
                                    abs(cross) > 4000f -> if (cross >= 0f) 1 else -1
                                    abs(totalAngularDrag) > 4f -> if (totalAngularDrag >= 0f) 1 else -1
                                    abs(vel.x) >= abs(vel.y) -> if (vel.x >= 0f) 1 else -1
                                    else -> if (vel.y >= 0f) 1 else -1
                                }
                                val speedFactor = ((linearSpeed - 260f) / 2600f).coerceIn(0f, 1f)
                                startRandomSpin(dir, speedFactor)
                            } else if (isShortTap) {
                                val now = SystemClock.uptimeMillis()
                                tapCount = if (now - lastTapMs <= TRIPLE_TAP_WINDOW_MS) {
                                    tapCount + 1
                                } else {
                                    1
                                }
                                lastTapMs = now

                                val isTapOnWheel = hypot(
                                    down.position.x - geom.centerPx.x,
                                    down.position.y - geom.centerPx.y,
                                ) < geom.discSizePx * 0.52f

                                when {
                                    tapCount >= 3 -> {
                                        pendingSingleTapJob?.cancel()
                                        spinJob?.cancel()
                                        isSpinning = false
                                        selectedSegment = null
                                        tapCount = 0
                                        isEditMode = true
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    }

                                    tapCount == 2 -> {
                                        // Hold off spinning so a 3rd tap can cleanly enter edit mode
                                        pendingSingleTapJob?.cancel()
                                    }

                                    tapCount == 1 && isTapOnWheel && !wasSpinning &&
                                        (selectedSegmentState == null || !showCaptionState) -> {
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = scope.launch {
                                            delay(SINGLE_TAP_SPIN_DELAY_MS)
                                            if (!editModeState && !spinningState &&
                                                (selectedSegmentState == null || !showCaptionState)
                                            ) {
                                                startRandomSpin(direction = 1, speedFactor = 0.45f)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
        ) {
            // 3-layer wheel card with smooth horizontal slide when switching themes in edit mode
            AnimatedContent(
                targetState = activeTheme,
                transitionSpec = {
                    val dir = themeTransitionDir
                    (slideInHorizontally(tween(280)) { width -> dir * width } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(280)) { width -> -dir * width } + fadeOut(tween(180)))
                },
                label = "wheelThemeTransition",
                modifier = Modifier.fillMaxSize(),
            ) { theme ->
                val geom = computeCardGeometry(theme, maxW, maxH)

                Box(modifier = Modifier.fillMaxSize()) {
                    // Layer 1: Static card frame & background
                    Image(
                        painter = painterResource(theme.bgRes),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .offset { IntOffset(geom.offsetX.roundToInt(), geom.offsetY.roundToInt()) }
                            .size(
                                width = with(density) { geom.cardW.toDp() },
                                height = with(density) { geom.cardH.toDp() },
                            ),
                    )

                    // Layer 2: Rotating blank wheel disc + dynamic labels overlay
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (geom.centerPx.x - geom.discSizePx / 2f).roundToInt(),
                                    (geom.centerPx.y - geom.discSizePx / 2f).roundToInt(),
                                )
                            }
                            .size(with(density) { geom.discSizePx.toDp() })
                            .graphicsLayer {
                                scaleY = theme.discScaleY
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = rotation.value
                                },
                        ) {
                            Image(
                                painter = painterResource(theme.discRes),
                                contentDescription = "Glücksrad",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )
                            WheelLabelsOverlay(
                                labels = labels,
                                theme = theme,
                                isEditMode = isEditMode,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // Layer 3: Pivoting pointer at 12 o'clock
                    Image(
                        painter = painterResource(theme.pointerRes),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .offset { IntOffset(geom.ptrLeftPx.roundToInt(), geom.ptrTopPx.roundToInt()) }
                            .size(
                                width = with(density) { geom.ptrWidthPx.toDp() },
                                height = with(density) { geom.ptrHeightPx.toDp() },
                            )
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(
                                    theme.pointerPivotXNorm,
                                    theme.pointerPivotYNorm,
                                )
                                rotationZ = pointerDeflection.value
                            },
                    )
                }
            }
        }

        // Initial subtle swipe hint before the first spin
        AnimatedVisibility(
            visible = !isEditMode && !hasSpunOnce && !isSpinning &&
                (selectedSegment == null || !showResultCaption),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = activeTheme.surfaceColor.copy(alpha = 0.92f),
                border = BorderStroke(1.5.dp, activeTheme.borderColor),
            ) {
                Text(
                    text = "Zum Drehen wischen · 3× tippen für Edit",
                    color = activeTheme.textColor,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }

        // Result banner styled to match the active theme (disabled by default; toggle in edit mode)
        AnimatedVisibility(
            visible = !isEditMode && showResultCaption && selectedSegment != null && !isSpinning,
            enter = fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.86f),
            exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            val seg = selectedSegment
            if (seg != null) {
                ResultCard(
                    rawLabel = labels.getOrElse(seg.index) { seg.displayText },
                    isEvenWedge = seg.index % 2 == 0,
                    theme = activeTheme,
                    onSpinAgain = { startRandomSpin(direction = 1, speedFactor = 0.55f) },
                    onDismiss = { selectedSegment = null },
                )
            }
        }

        // Edit mode top toolbar (theme switcher + Reset + Fertig)
        AnimatedVisibility(
            visible = isEditMode,
            enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.95f),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            EditModeTopBar(
                activeTheme = activeTheme,
                onPrevTheme = { switchTheme(activeTheme.previous(), direction = -1) },
                onNextTheme = { switchTheme(activeTheme.next(), direction = 1) },
                onResetClick = { showResetConfirm = true },
                onDoneClick = {
                    isEditMode = false
                    editingSegmentIndex = null
                },
            )
        }

        // Edit mode bottom controls: Sound + Caption toggle blocks + hint pill
        AnimatedVisibility(
            visible = isEditMode,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EditToggleBlock(
                        label = "Ton",
                        enabled = soundEnabled,
                        theme = activeTheme,
                        onClick = {
                            val next = !soundEnabled
                            soundEnabled = next
                            WheelPreferences.saveSoundEnabled(context, next)
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        },
                        icon = {
                            SpeakerIcon(
                                enabled = soundEnabled,
                                inkColor = activeTheme.textColor,
                                muteColor = activeTheme.primaryButtonColor,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    )
                    EditToggleBlock(
                        label = "Caption",
                        enabled = showResultCaption,
                        theme = activeTheme,
                        onClick = {
                            val next = !showResultCaption
                            showResultCaption = next
                            if (!next) selectedSegment = null
                            WheelPreferences.saveShowCaption(context, next)
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        },
                        icon = {
                            CaptionIcon(
                                enabled = showResultCaption,
                                inkColor = activeTheme.textColor,
                                muteColor = activeTheme.primaryButtonColor,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = activeTheme.surfaceColor.copy(alpha = 0.94f),
                    border = BorderStroke(1.5.dp, activeTheme.borderColor),
                    shadowElevation = 4.dp,
                ) {
                    Text(
                        text = "Feld antippen zum Bearbeiten · Wischen für anderen Stil",
                        color = activeTheme.textColor,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    // Dialog to edit a single wedge label
    val editIdx = editingSegmentIndex
    if (editIdx != null) {
        EditSegmentLabelDialog(
            segmentIndex = editIdx,
            initialText = labels.getOrElse(editIdx) { "" },
            defaultText = WheelSegment.defaultLabels()[editIdx],
            theme = activeTheme,
            onDismiss = { editingSegmentIndex = null },
            onSave = { updated ->
                val mutable = labels.toMutableList()
                mutable[editIdx] = updated.trim()
                labels = mutable
                WheelPreferences.saveLabels(context, mutable)
                editingSegmentIndex = null
            },
        )
    }

    // Confirmation dialog for resetting all 8 labels
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = activeTheme.surfaceColor,
            titleContentColor = activeTheme.textColor,
            textContentColor = activeTheme.textColor,
            title = {
                Text(
                    text = "Alle Texte zurücksetzen?",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Alle 8 Felder werden auf die ursprünglichen Standardtexte zurückgesetzt.",
                    fontFamily = FontFamily.Serif,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val defaults = WheelSegment.defaultLabels()
                        labels = defaults
                        WheelPreferences.saveLabels(context, defaults)
                        showResetConfirm = false
                    },
                ) {
                    Text(
                        text = "Zurücksetzen",
                        color = activeTheme.primaryButtonColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(text = "Abbrechen", color = activeTheme.textColor)
                }
            },
        )
    }
}

private data class CardGeometry(
    val cardW: Float,
    val cardH: Float,
    val offsetX: Float,
    val offsetY: Float,
    val centerPx: Offset,
    val discSizePx: Float,
    val ptrLeftPx: Float,
    val ptrTopPx: Float,
    val ptrWidthPx: Float,
    val ptrHeightPx: Float,
)

private fun computeCardGeometry(theme: WheelTheme, maxW: Float, maxH: Float): CardGeometry {
    val aspect = theme.cardAspectRatio
    val cardW: Float
    val cardH: Float
    if (maxW / maxH > aspect) {
        cardH = maxH
        cardW = maxH * aspect
    } else {
        cardW = maxW
        cardH = maxW / aspect
    }
    val offsetX = (maxW - cardW) / 2f
    val offsetY = (maxH - cardH) / 2f
    return CardGeometry(
        cardW = cardW,
        cardH = cardH,
        offsetX = offsetX,
        offsetY = offsetY,
        centerPx = Offset(
            x = offsetX + cardW * theme.centerXNorm,
            y = offsetY + cardH * theme.centerYNorm,
        ),
        discSizePx = cardW * theme.discDiameterNorm,
        ptrLeftPx = offsetX + cardW * theme.pointerLeftNorm,
        ptrTopPx = offsetY + cardH * theme.pointerTopNorm,
        ptrWidthPx = cardW * theme.pointerWidthNorm,
        ptrHeightPx = cardH * theme.pointerHeightNorm,
    )
}

/**
 * Renders the 8 editable wedge labels directly on the rotating wheel disc,
 * auto-fitting font size and wrapping long single-line labels cleanly.
 */
@Composable
private fun WheelLabelsOverlay(
    labels: List<String>,
    theme: WheelTheme,
    isEditMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
        }
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val discRadius = size.width / 2f
        val rInner = discRadius * theme.textInnerRadiusFraction
        val rOuter = discRadius * theme.textOuterRadiusFraction
        val rMid = (rInner + rOuter) / 2f
        val availRadial = (rOuter - rInner) * 0.90f

        if (isEditMode) {
            // Subtle dashed edit guides showing tappable wedge boundaries
            val guideColor = theme.accentColor.copy(alpha = 0.65f)
            drawCircle(
                color = guideColor,
                radius = discRadius * 0.98f,
                center = Offset(cx, cy),
                style = Stroke(width = discRadius * 0.012f, pathEffect = dashEffect),
            )
            drawCircle(
                color = guideColor,
                radius = discRadius * 0.21f,
                center = Offset(cx, cy),
                style = Stroke(width = discRadius * 0.008f, pathEffect = dashEffect),
            )
            for (k in 0 until WheelSegment.COUNT) {
                val spokeRad = (22.5 + k * 45.0 - 90.0) * PI / 180.0
                val sx = cx + (discRadius * 0.21f) * cos(spokeRad).toFloat()
                val sy = cy + (discRadius * 0.21f) * sin(spokeRad).toFloat()
                val ex = cx + (discRadius * 0.97f) * cos(spokeRad).toFloat()
                val ey = cy + (discRadius * 0.97f) * sin(spokeRad).toFloat()
                drawLine(
                    color = guideColor.copy(alpha = 0.45f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = discRadius * 0.006f,
                    pathEffect = dashEffect,
                )
            }
        }

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            for (i in 0 until WheelSegment.COUNT) {
                val raw = labels.getOrElse(i) { "" }
                val lines = formatLabelLinesForWheel(raw)
                if (lines.isEmpty()) continue

                paint.color = (if (i % 2 == 0) theme.evenWedgeTextColor else theme.oddWedgeTextColor).toArgb()

                var fontSize = discRadius * 0.115f
                val minFontSize = discRadius * 0.044f
                var maxLineWidth: Float
                var lineHeight: Float
                var totalHeight: Float

                while (true) {
                    paint.textSize = fontSize
                    maxLineWidth = lines.maxOf { paint.measureText(it) }
                    val fm = paint.fontMetrics
                    lineHeight = (fm.descent - fm.ascent) * 0.92f
                    totalHeight = lineHeight * lines.size
                    val rLeft = max(rInner, rMid - maxLineWidth / 2f)
                    val wedgeWidth = 2f * rLeft * sin(Math.toRadians(18.5)).toFloat()
                    if ((maxLineWidth <= availRadial && totalHeight <= wedgeWidth) || fontSize <= minFontSize) {
                        break
                    }
                    fontSize -= 2f
                }

                val fm = paint.fontMetrics
                val firstBaseline = -totalHeight / 2f - fm.ascent * 0.92f

                native.save()
                native.translate(cx, cy)
                native.rotate(i * 45f - 90f)
                native.translate(rMid, 0f)
                // Flip left-side labels so they are never upside-down at 0°
                if (i in 5..7) {
                    native.rotate(180f)
                }
                for (li in lines.indices) {
                    native.drawText(lines[li], 0f, firstBaseline + li * lineHeight, paint)
                }
                native.restore()
            }
        }
    }
}

private fun formatLabelLinesForWheel(raw: String): List<String> {
    val explicitLines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (explicitLines.isEmpty()) return emptyList()

    val lines = if (explicitLines.size == 1 && explicitLines[0].length > 13 && explicitLines[0].contains(" ")) {
        wrapWordsBalanced(explicitLines[0], maxLines = 3)
    } else {
        explicitLines.take(3)
    }
    return lines.map { line ->
        if (line.length > 26) line.take(25).trimEnd() + "…" else line
    }
}

private fun wrapWordsBalanced(text: String, maxLines: Int): List<String> {
    val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size <= 1) return listOf(text)

    val targetLines = if (text.length > 26 && maxLines >= 3 && words.size >= 3) 3 else 2
    val targetLen = text.length / targetLines.toFloat()
    val result = mutableListOf<String>()
    var current = StringBuilder()

    for (word in words) {
        if (current.isEmpty()) {
            current.append(word)
        } else if (result.size < targetLines - 1 && current.length + 1 + word.length > targetLen + 3) {
            result.add(current.toString())
            current = StringBuilder(word)
        } else {
            current.append(' ').append(word)
        }
    }
    if (current.isNotEmpty()) result.add(current.toString())
    return result.take(maxLines)
}

@Composable
private fun EditModeTopBar(
    activeTheme: WheelTheme,
    onPrevTheme: () -> Unit,
    onNextTheme: () -> Unit,
    onResetClick: () -> Unit,
    onDoneClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = activeTheme.surfaceColor.copy(alpha = 0.96f),
        border = BorderStroke(1.8.dp, activeTheme.borderColor),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Theme switcher: ‹ Name + dots ›
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, activeTheme.borderColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { onPrevTheme() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "‹",
                            color = activeTheme.textColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = activeTheme.displayName,
                        color = activeTheme.textColor,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        WheelTheme.entries.forEach { t ->
                            Box(
                                modifier = Modifier
                                    .size(if (t == activeTheme) 7.dp else 5.dp)
                                    .background(
                                        color = if (t == activeTheme) {
                                            activeTheme.accentColor
                                        } else {
                                            activeTheme.textColor.copy(alpha = 0.30f)
                                        },
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, activeTheme.borderColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { onNextTheme() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "›",
                            color = activeTheme.textColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Reset all button
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, activeTheme.borderColor.copy(alpha = 0.7f)),
                modifier = Modifier.clickable { onResetClick() },
            ) {
                Text(
                    text = "Reset",
                    color = activeTheme.textColor,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Done button
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = activeTheme.primaryButtonColor,
                border = BorderStroke(1.2.dp, activeTheme.borderColor),
                modifier = Modifier.clickable { onDoneClick() },
            ) {
                Text(
                    text = "Fertig",
                    color = activeTheme.primaryButtonTextColor,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun EditSegmentLabelDialog(
    segmentIndex: Int,
    initialText: String,
    defaultText: String,
    theme: WheelTheme,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(segmentIndex, initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surfaceColor,
        titleContentColor = theme.textColor,
        textContentColor = theme.textColor,
        title = {
            Text(
                text = "Feld ${segmentIndex + 1} bearbeiten",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 2,
                    maxLines = 4,
                    placeholder = { Text("Text eingeben...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = theme.textColor,
                        unfocusedTextColor = theme.textColor,
                        focusedBorderColor = theme.accentColor,
                        unfocusedBorderColor = theme.borderColor.copy(alpha = 0.6f),
                        cursorColor = theme.accentColor,
                        focusedPlaceholderColor = theme.textColor.copy(alpha = 0.45f),
                        unfocusedPlaceholderColor = theme.textColor.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Zeilenumbruch für mehrere Zeilen",
                    fontSize = 12.sp,
                    color = theme.textColor.copy(alpha = 0.7f),
                )
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { draft = defaultText }) {
                    Text(
                        text = "Standard",
                        color = theme.textColor.copy(alpha = 0.85f),
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(text = "Abbrechen", color = theme.textColor)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = draft.trim().isNotEmpty(),
                onClick = { onSave(draft) },
            ) {
                Text(
                    text = "Speichern",
                    color = if (draft.trim().isNotEmpty()) {
                        theme.primaryButtonColor
                    } else {
                        theme.textColor.copy(alpha = 0.35f)
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}

@Composable
private fun ResultCard(
    rawLabel: String,
    isEvenWedge: Boolean,
    theme: WheelTheme,
    onSpinAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    val (title, subtitle) = splitLabelForResult(rawLabel)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onDismiss() },
        shape = RoundedCornerShape(14.dp),
        color = theme.surfaceColor.copy(alpha = 0.97f),
        border = BorderStroke(2.5.dp, theme.borderColor),
        shadowElevation = 8.dp,
    ) {
        Box(
            modifier = Modifier
                .padding(5.dp)
                .background(Color.Transparent, RoundedCornerShape(10.dp)),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                border = BorderStroke(1.5.dp, theme.accentColor),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "AUSGEWÄHLT",
                        color = if (theme.isDarkTheme) theme.accentColor else theme.primaryButtonColor,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = title,
                        color = theme.textColor,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 26.sp,
                    )
                    if (subtitle != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = theme.textColor.copy(alpha = 0.85f),
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val btnBg = if (isEvenWedge || theme.isDarkTheme) {
                            theme.primaryButtonColor
                        } else {
                            theme.secondaryButtonColor
                        }
                        val btnFg = if (isEvenWedge || theme.isDarkTheme) {
                            theme.primaryButtonTextColor
                        } else {
                            theme.surfaceColor
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = btnBg,
                            border = BorderStroke(1.5.dp, theme.borderColor),
                            modifier = Modifier.clickable { onSpinAgain() },
                        ) {
                            Text(
                                text = "Nochmal drehen",
                                color = btnFg,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.5.dp, theme.borderColor),
                            modifier = Modifier.clickable { onDismiss() },
                        ) {
                            Text(
                                text = "OK",
                                color = theme.textColor,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditToggleBlock(
    label: String,
    enabled: Boolean,
    theme: WheelTheme,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val bgAlpha = if (enabled) 0.96f else 0.80f
    val borderColor = if (enabled) theme.accentColor else theme.borderColor.copy(alpha = 0.55f)
    val borderWidth = if (enabled) 2.dp else 1.2.dp
    val contentAlpha = if (enabled) 1f else 0.65f
    val badgeBg = if (enabled) theme.primaryButtonColor else theme.borderColor.copy(alpha = 0.16f)
    val badgeFg = if (enabled) theme.primaryButtonTextColor else theme.textColor.copy(alpha = 0.78f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = theme.surfaceColor.copy(alpha = bgAlpha),
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (enabled) 5.dp else 2.dp,
        modifier = Modifier.clickable { onClick() },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.graphicsLayer { alpha = contentAlpha }) {
                icon()
            }
            Text(
                text = label,
                color = theme.textColor.copy(alpha = contentAlpha),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg,
            ) {
                Text(
                    text = if (enabled) "An" else "Aus",
                    color = badgeFg,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun CaptionIcon(
    enabled: Boolean,
    inkColor: Color,
    muteColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = inkColor,
            topLeft = Offset(w * 0.10f, h * 0.20f),
            size = Size(w * 0.80f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = stroke,
        )
        // Two small caption text lines inside the card
        drawLine(
            color = inkColor,
            start = Offset(w * 0.25f, h * 0.43f),
            end = Offset(w * 0.75f, h * 0.43f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = inkColor,
            start = Offset(w * 0.25f, h * 0.61f),
            end = Offset(w * 0.58f, h * 0.61f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round,
        )
        if (!enabled) {
            drawLine(
                color = muteColor,
                start = Offset(w * 0.16f, h * 0.84f),
                end = Offset(w * 0.84f, h * 0.16f),
                strokeWidth = w * 0.10f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SpeakerIcon(
    enabled: Boolean,
    inkColor: Color,
    muteColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val speakerPath = Path().apply {
            moveTo(w * 0.14f, h * 0.36f)
            lineTo(w * 0.34f, h * 0.36f)
            lineTo(w * 0.56f, h * 0.18f)
            lineTo(w * 0.56f, h * 0.82f)
            lineTo(w * 0.34f, h * 0.64f)
            lineTo(w * 0.14f, h * 0.64f)
            close()
        }
        drawPath(speakerPath, color = inkColor)

        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (enabled) {
            val wave1 = Path().apply {
                moveTo(w * 0.68f, h * 0.34f)
                quadraticTo(w * 0.80f, h * 0.50f, w * 0.68f, h * 0.66f)
            }
            val wave2 = Path().apply {
                moveTo(w * 0.80f, h * 0.22f)
                quadraticTo(w * 0.96f, h * 0.50f, w * 0.80f, h * 0.78f)
            }
            drawPath(wave1, color = inkColor, style = stroke)
            drawPath(wave2, color = inkColor, style = stroke)
        } else {
            drawLine(
                color = muteColor,
                start = Offset(w * 0.68f, h * 0.32f),
                end = Offset(w * 0.92f, h * 0.68f),
                strokeWidth = w * 0.10f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = muteColor,
                start = Offset(w * 0.92f, h * 0.32f),
                end = Offset(w * 0.68f, h * 0.68f),
                strokeWidth = w * 0.10f,
                cap = StrokeCap.Round,
            )
        }
    }
}
