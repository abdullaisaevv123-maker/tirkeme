package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FsTraining
import com.example.data.FsTrainingContent
import com.example.data.FsTrainingOrder
import com.example.data.LocalAppStrings
import com.example.ui.MainUiState
import com.example.ui.components.PillBadge

@Composable
fun TrainingsScreen(
    uiState: MainUiState,
    isGuest: Boolean,
    openTrainingContent: FsTrainingContent?,
    isLoadingTrainingContent: Boolean,
    onCreateTraining: (String, String, String, Double, Int, String, String, String, String) -> Unit,
    onDeleteTraining: (String) -> Unit,
    onRequestTrainingAccess: (FsTraining, String) -> Unit,
    onLoadTrainingContent: (String) -> Unit,
    onClearTrainingContent: () -> Unit,
    onApproveOrder: (FsTrainingOrder) -> Unit,
    onRejectOrder: (FsTrainingOrder) -> Unit,
    onStartStepTimer: (Int) -> Unit,
    onStartFullSession: () -> Unit,
    onOpenBreathing: () -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    var sectionIndex by remember { mutableIntStateOf(0) } // 0 = Courses, 1 = Free workouts, 2 = Admin orders
    var showAddDialog by remember { mutableStateOf(false) }
    var trainingPendingRequest by remember { mutableStateOf<FsTraining?>(null) }
    var trainingPendingDelete by remember { mutableStateOf<FsTraining?>(null) }
    var openedTraining by remember { mutableStateOf<FsTraining?>(null) }

    val pendingOrderCount = uiState.adminTrainingOrders.count { it.status == "PENDING" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (sectionIndex == 1) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = contentPadding.calculateTopPadding() + 12.dp
                        ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { sectionIndex = 0 },
                        label = { Text(s.trainingsTabCourses) },
                        modifier = Modifier.testTag("trainings_tab_courses")
                    )
                    FilterChip(
                        selected = true,
                        onClick = { sectionIndex = 1 },
                        label = { Text(s.trainingsTabFreeWorkouts) },
                        modifier = Modifier.testTag("trainings_tab_workouts")
                    )
                    if (uiState.isAdmin) {
                        FilterChip(
                            selected = false,
                            onClick = { sectionIndex = 2 },
                            label = {
                                Text(
                                    if (pendingOrderCount > 0) "${s.trainingsTabOrders} ($pendingOrderCount)"
                                    else s.trainingsTabOrders
                                )
                            },
                            modifier = Modifier.testTag("trainings_tab_orders")
                        )
                    }
                }
                ExercisesScreen(
                    language = uiState.prefs.language,
                    onStartStepTimer = onStartStepTimer,
                    onStartFullSession = onStartFullSession,
                    onOpenBreathing = onOpenBreathing,
                    contentPadding = PaddingValues(
                        top = 4.dp,
                        bottom = contentPadding.calculateBottomPadding()
                    )
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentPadding.calculateTopPadding() + 12.dp,
                    bottom = contentPadding.calculateBottomPadding() + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.trainingsTitle,
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = s.trainingsSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (uiState.isAdmin && sectionIndex == 0) {
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { showAddDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("training_add_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.trainingAddBtn)
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = sectionIndex == 0,
                            onClick = { sectionIndex = 0 },
                            label = { Text(s.trainingsTabCourses) },
                            modifier = Modifier.testTag("trainings_tab_courses")
                        )
                        FilterChip(
                            selected = false,
                            onClick = { sectionIndex = 1 },
                            label = { Text(s.trainingsTabFreeWorkouts) },
                            modifier = Modifier.testTag("trainings_tab_workouts")
                        )
                        if (uiState.isAdmin) {
                            FilterChip(
                                selected = sectionIndex == 2,
                                onClick = { sectionIndex = 2 },
                                label = {
                                    Text(
                                        if (pendingOrderCount > 0) "${s.trainingsTabOrders} ($pendingOrderCount)"
                                        else s.trainingsTabOrders
                                    )
                                },
                                modifier = Modifier.testTag("trainings_tab_orders")
                            )
                        }
                    }
                }

                if (sectionIndex == 0) {
                    if (isGuest) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Outlined.School,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = s.trainingGuestSignInHint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (uiState.trainings.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = s.trainingsEmpty,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(uiState.trainings, key = { it.id }) { training ->
                            val isUnlocked = uiState.isAdmin || uiState.enrolledTrainingIds.contains(training.id)
                            val myOrder = uiState.userTrainingOrders.firstOrNull { it.trainingId == training.id }
                            TrainingCourseCard(
                                training = training,
                                isAdmin = uiState.isAdmin,
                                isUnlocked = isUnlocked,
                                orderStatus = myOrder?.status,
                                onOpenContent = {
                                    openedTraining = training
                                    onLoadTrainingContent(training.id)
                                },
                                onRequestBuy = { trainingPendingRequest = training },
                                onDelete = { trainingPendingDelete = training }
                            )
                        }
                    }
                } else if (sectionIndex == 2 && uiState.isAdmin) {
                    if (uiState.adminTrainingOrders.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = s.trainingOrdersEmpty,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(uiState.adminTrainingOrders, key = { it.id }) { order ->
                            AdminOrderCard(
                                order = order,
                                onApprove = { onApproveOrder(order) },
                                onReject = { onRejectOrder(order) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog && uiState.isAdmin) {
        AddTrainingDialog(
            onDismiss = { showAddDialog = false },
            onCreate = { title, sub, desc, price, lessons, dur, pay, text, url ->
                onCreateTraining(title, sub, desc, price, lessons, dur, pay, text, url)
                showAddDialog = false
            }
        )
    }

    trainingPendingRequest?.let { training ->
        RequestTrainingDialog(
            training = training,
            onDismiss = { trainingPendingRequest = null },
            onSubmit = { note ->
                onRequestTrainingAccess(training, note)
                trainingPendingRequest = null
            }
        )
    }

    openedTraining?.let { training ->
        TrainingContentDialog(
            training = training,
            isLoading = isLoadingTrainingContent,
            content = openTrainingContent,
            onDismiss = {
                openedTraining = null
                onClearTrainingContent()
            }
        )
    }

    trainingPendingDelete?.let { training ->
        DeleteTrainingDialog(
            training = training,
            onDismiss = { trainingPendingDelete = null },
            onConfirm = {
                onDeleteTraining(training.id)
                trainingPendingDelete = null
            }
        )
    }
}

@Composable
private fun TrainingCourseCard(
    training: FsTraining,
    isAdmin: Boolean,
    isUnlocked: Boolean,
    orderStatus: String?,
    onOpenContent: () -> Unit,
    onRequestBuy: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("training_card_${training.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PillBadge(
                        text = when {
                            isUnlocked -> s.trainingUnlockedBadge
                            orderStatus == "PENDING" -> s.trainingPendingBadge
                            orderStatus == "REJECTED" -> s.trainingRejectedBadge
                            else -> s.trainingPaidBadge
                        },
                        containerColor = when {
                            isUnlocked -> MaterialTheme.colorScheme.primaryContainer
                            orderStatus == "PENDING" -> MaterialTheme.colorScheme.secondaryContainer
                            orderStatus == "REJECTED" -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = when {
                            isUnlocked -> MaterialTheme.colorScheme.onPrimaryContainer
                            orderStatus == "PENDING" -> MaterialTheme.colorScheme.onSecondaryContainer
                            orderStatus == "REJECTED" -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    PillBadge(
                        text = s.trainingLessonsCount(training.lessonCount.toInt()),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isAdmin) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(training.title, style = MaterialTheme.typography.titleLarge)
            if (training.subtitle.isNotBlank()) {
                Text(
                    training.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                training.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = s.trainingPriceText(training.priceSom),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (training.durationText.isNotBlank()) {
                        Text(
                            text = training.durationText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isUnlocked) {
                    Button(
                        onClick = onOpenContent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.trainingOpenBtn)
                    }
                } else {
                    Button(
                        onClick = onRequestBuy,
                        enabled = orderStatus != "PENDING",
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (orderStatus == "PENDING") s.trainingPendingBadge
                            else s.trainingRequestBtn
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminOrderCard(
    order: FsTrainingOrder,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val s = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(order.trainingTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                PillBadge(
                    text = when (order.status) {
                        "APPROVED" -> s.trainingUnlockedBadge
                        "REJECTED" -> s.trainingRejectedBadge
                        else -> s.trainingPendingBadge
                    },
                    containerColor = when (order.status) {
                        "APPROVED" -> MaterialTheme.colorScheme.primaryContainer
                        "REJECTED" -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = when (order.status) {
                        "APPROVED" -> MaterialTheme.colorScheme.onPrimaryContainer
                        "REJECTED" -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            }
            Text(
                text = "${order.userEmail} • ${s.trainingPriceText(order.priceSom)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (order.paymentNote.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = order.paymentNote,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            if (order.status == "PENDING") {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.trainingApproveBtn)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.trainingRejectBtn)
                    }
                }
            }
        }
    }
}
