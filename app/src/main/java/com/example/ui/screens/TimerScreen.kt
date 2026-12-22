package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.BreathingPhase
import com.example.data.LocalAppStrings
import com.example.data.LocalizedContent
import com.example.data.TimerState
import com.example.ui.components.PillBadge
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun TimerScreen(
    timerState: TimerState,
    language: AppLanguage,
    onSelectStep: (Int) -> Unit,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onToggleAutoChain: () -> Unit,
    onLogCompleted: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val s = LocalAppStrings.current
    val exercises = remember(language) { LocalizedContent.exercises(language) }

    // Keep screen awake during active workout/breathing timer
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val activeExercise = exercises[timerState.activeStepIndex.coerceIn(0, exercises.lastIndex)]

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (timerState.isBreathingMode) s.breathingTitle else s.timerTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (timerState.isBreathingMode) s.timerBreathSub else s.timerKeepAwake,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("timer_close_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = s.close)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            if (!timerState.isBreathingMode) {
                // Step selector pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    exercises.forEachIndexed { idx, ex ->
                        FilterChip(
                            selected = idx == timerState.activeStepIndex,
                            onClick = { onSelectStep(idx) },
                            label = {
                                Text(
                                    ex.shortTitle,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("timer_step_chip_$idx")
                        )
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            // Big Circular Progress Dial
            val (breathLabel, breathHint) = LocalizedContent.breathingLabel(timerState.breathingPhase, language)
            if (timerState.isBreathingMode) {
                BreathingDial(timerState = timerState, phaseLabel = breathLabel)
            } else {
                WorkoutDial(timerState = timerState, stepTitle = activeExercise.title, levelText = activeExercise.levelRange)
            }

            Spacer(Modifier.height(22.dp))

            // Contextual tip / phase guidance pill
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (timerState.isBreathingMode) {
                        s.timerCycleLabel(breathLabel, breathHint, timerState.breathingCycleCount)
                    } else if (timerState.sessionCompleted) {
                        s.timerDoneTip
                    } else {
                        activeExercise.steps.firstOrNull().orEmpty()
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(Modifier.height(28.dp))

            // Primary Playback Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(56.dp)
                        .clickable(onClick = onReset)
                        .testTag("timer_reset_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Refresh, contentDescription = s.reset)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(82.dp)
                        .clickable(onClick = onToggleRunning)
                        .testTag("timer_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (timerState.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (timerState.isRunning) s.pause else s.start,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                if (!timerState.isBreathingMode && timerState.activeStepIndex < exercises.lastIndex) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(56.dp)
                            .clickable { onSelectStep(timerState.activeStepIndex + 1) }
                            .testTag("timer_next_step_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = s.timerNextStep)
                        }
                    }
                } else {
                    Spacer(Modifier.size(56.dp))
                }
            }

            if (!timerState.isBreathingMode) {
                Spacer(Modifier.height(24.dp))
                // Auto-chain switch
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.timerAutoChain, style = MaterialTheme.typography.titleSmall)
                            Text(
                                s.timerAutoChainSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = timerState.autoChain, onCheckedChange = { onToggleAutoChain() })
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onLogCompleted,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (timerState.sessionCompleted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (timerState.sessionCompleted) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("timer_log_session_button")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.timerLogDone, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun WorkoutDial(
    timerState: TimerState,
    stepTitle: String,
    levelText: String
) {
    val rawProgress = if (timerState.totalSeconds > 0) {
        (timerState.totalSeconds - timerState.secondsLeft).toFloat() / timerState.totalSeconds.toFloat()
    } else 0f
    val progress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "timerProgress"
    )
    val trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val arcColor = if (timerState.sessionCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier.size(268.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = arcColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PillBadge(text = levelText)
            Spacer(Modifier.height(10.dp))
            Text(
                text = formatTime(timerState.secondsLeft),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stepTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BreathingDial(timerState: TimerState, phaseLabel: String) {
    val targetScale = when (timerState.breathingPhase) {
        BreathingPhase.INHALE -> 1.0f
        BreathingPhase.HOLD -> 0.94f
        BreathingPhase.EXHALE -> 0.60f
    }
    val animScale by animateFloatAsState(
        targetValue = if (timerState.isRunning) targetScale else 0.72f,
        animationSpec = tween(durationMillis = if (timerState.isRunning) 1200 else 400),
        label = "breathScale"
    )
    val outer = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    val inner = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = Modifier.size(268.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseR = size.minDimension / 2f
            drawCircle(color = outer, radius = baseR * animScale)
            drawCircle(color = inner.copy(alpha = 0.18f), radius = baseR * animScale * 0.76f)
            drawCircle(color = inner, radius = baseR * 0.52f, style = Stroke(width = 6.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${timerState.breathingSecondsLeft}",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun formatTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "%02d:%02d".format(m, s)
}
