package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.LocalAppStrings
import com.example.data.LocalizedContent
import com.example.data.MeasurementItem
import com.example.data.ProgramContent
import com.example.data.WeekSchedule
import com.example.ui.MainUiState
import com.example.ui.components.PillBadge
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: MainUiState,
    onToggleDay: (weekNumber: Int, dayIndex: Int) -> Unit,
    onStartFullSession: () -> Unit,
    onAddMeasurement: (lengthCm: Float, girthCm: Float, note: String) -> Unit,
    onDeleteMeasurement: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val weeks = remember(uiState.prefs.language) { LocalizedContent.weeks(uiState.prefs.language) }
    val dayNames = remember(uiState.prefs.language) { LocalizedContent.dayShortNames(uiState.prefs.language) }
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = 5-week plan, 1 = Journal
    var showAddDialog by remember { mutableStateOf(false) }

    val completedCount = uiState.completedDayKeys.size
    val totalDays = ProgramContent.TOTAL_SCHEDULED_DAYS
    val overallProgress = (completedCount.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    s.scheduleTitle,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    s.scheduleSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSegment == 0,
                    onClick = { selectedSegment = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("schedule_tab_plan")
                ) {
                    Text(s.scheduleTabPlan)
                }
                SegmentedButton(
                    selected = selectedSegment == 1,
                    onClick = { selectedSegment = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("schedule_tab_journal")
                ) {
                    Text(s.scheduleTabJournal)
                }
            }
        }

        if (selectedSegment == 0) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(s.overallProgress, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    s.workoutsMarked(completedCount, totalDays),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            PillBadge(
                                text = "${(overallProgress * 100).toInt()}%",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { overallProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onStartFullSession,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("schedule_start_session_button")
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.startTodaySession, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            items(weeks, key = { it.weekNumber }) { week ->
                WeekCard(
                    week = week,
                    dayNames = dayNames,
                    completedKeys = uiState.completedDayKeys,
                    onToggleDay = { dayIdx -> onToggleDay(week.weekNumber, dayIdx) }
                )
            }
        } else {
            // Measurement Journal Tab
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.privateJournalTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                s.privateJournalSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_measurement_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.addBtn)
                        }
                    }
                }
            }

            if (uiState.measurements.size >= 2) {
                item {
                    MeasurementChartCard(measurements = uiState.measurements.reversed())
                }
            }

            if (uiState.measurements.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Outlined.Straighten,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                s.noEntriesTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                s.noEntriesSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(uiState.measurements, key = { it.id }) { m ->
                    MeasurementRowCard(
                        item = m,
                        onDelete = { onDeleteMeasurement(m.id) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddMeasurementDialog(
            onDismiss = { showAddDialog = false },
            onSave = { len, girth, note ->
                onAddMeasurement(len, girth, note)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun WeekCard(
    week: WeekSchedule,
    dayNames: List<String>,
    completedKeys: Set<String>,
    onToggleDay: (Int) -> Unit
) {
    val s = LocalAppStrings.current
    val weekDoneCount = week.workoutDayIndices.count { completedKeys.contains("w${week.weekNumber}_d$it") }
    val allWeekDone = weekDoneCount == week.workoutDayIndices.size

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (allWeekDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(week.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(8.dp))
                    PillBadge(
                        text = s.jelqLabel(week.jelqRange),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "$weekDoneCount/${week.workoutDayIndices.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                dayNames.forEachIndexed { dayIdx, label ->
                    val isWorkoutDay = dayIdx in week.workoutDayIndices
                    val isDone = completedKeys.contains("w${week.weekNumber}_d$dayIdx")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isDone -> MaterialTheme.colorScheme.primary
                                        isWorkoutDay -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                )
                                .then(
                                    if (isWorkoutDay) {
                                        Modifier
                                            .clickable { onToggleDay(dayIdx) }
                                            .testTag("week_${week.weekNumber}_day_$dayIdx")
                                    } else Modifier
                                )
                        ) {
                            when {
                                isDone -> Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = s.doneLabel,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                isWorkoutDay -> Text(
                                    s.workoutDayLetter,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                else -> Text(
                                    s.restDayLetter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isWorkoutDay) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isWorkoutDay) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                week.guidance,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MeasurementChartCard(measurements: List<MeasurementItem>) {
    val s = LocalAppStrings.current
    val lenColor = MaterialTheme.colorScheme.primary
    val girthColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.progressChartTitle, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(lenColor, CircleShape))
                        Spacer(Modifier.width(4.dp))
                        Text(s.lengthLabel, style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(girthColor, CircleShape))
                        Spacer(Modifier.width(4.dp))
                        Text(s.girthLabel, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val allVals = measurements.flatMap { listOf(it.lengthCm, it.girthCm) }
                val minVal = (allVals.minOrNull() ?: 0f) - 1f
                val maxVal = (allVals.maxOrNull() ?: 20f) + 1f
                val range = (maxVal - minVal).coerceAtLeast(1f)
                val padX = 12.dp.toPx()
                val usableW = (size.width - padX * 2).coerceAtLeast(1f)
                val stepX = usableW / (measurements.size - 1).coerceAtLeast(1)

                // Horizontal guide lines
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, size.height * frac),
                        end = Offset(size.width, size.height * frac),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun drawSeries(values: List<Float>, color: androidx.compose.ui.graphics.Color) {
                    val path = Path()
                    values.forEachIndexed { i, v ->
                        val x = padX + i * stepX
                        val y = size.height - ((v - minVal) / range) * size.height
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        drawCircle(color = color, radius = 4.dp.toPx(), center = Offset(x, y))
                    }
                    drawPath(path, color = color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                }

                drawSeries(measurements.map { it.lengthCm }, lenColor)
                drawSeries(measurements.map { it.girthCm }, girthColor)
            }
        }
    }
}

@Composable
private fun MeasurementRowCard(
    item: MeasurementItem,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val dateStr = remember(item.recordedAtMillis) {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(item.recordedAtMillis))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(dateStr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        "${s.lengthLabel}: ${item.lengthCm} ${s.cmShort}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "${s.girthLabel}: ${item.girthCm} ${s.cmShort}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (item.note.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = s.delete,
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun AddMeasurementDialog(
    onDismiss: () -> Unit,
    onSave: (lengthCm: Float, girthCm: Float, note: String) -> Unit
) {
    val s = LocalAppStrings.current
    var lengthText by remember { mutableStateOf("") }
    var girthText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.newMeasurementTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = lengthText,
                    onValueChange = { lengthText = it; showError = false },
                    label = { Text(s.lengthInputLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = showError && lengthText.replace(",", ".").toFloatOrNull() == null,
                    modifier = Modifier.fillMaxWidth().testTag("measurement_length_input")
                )
                OutlinedTextField(
                    value = girthText,
                    onValueChange = { girthText = it; showError = false },
                    label = { Text(s.girthInputLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = showError && girthText.replace(",", ".").toFloatOrNull() == null,
                    modifier = Modifier.fillMaxWidth().testTag("measurement_girth_input")
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(s.noteInputLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("measurement_note_input")
                )
                if (showError) {
                    Text(
                        s.invalidNumberError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val l = lengthText.replace(",", ".").toFloatOrNull()
                    val g = girthText.replace(",", ".").toFloatOrNull()
                    if (l != null && g != null && l > 0f && g > 0f) {
                        onSave(l, g, noteText)
                    } else {
                        showError = true
                    }
                },
                modifier = Modifier.testTag("measurement_save_button")
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
