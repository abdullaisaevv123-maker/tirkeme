package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FsTraining
import com.example.data.FsTrainingContent
import com.example.data.LocalAppStrings

@Composable
fun AddTrainingDialog(
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        subtitle: String,
        description: String,
        priceSom: Double,
        lessonCount: Int,
        durationText: String,
        paymentInfo: String,
        lessonText: String,
        contentUrl: String
    ) -> Unit
) {
    val s = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var lessons by remember { mutableStateOf("8") }
    var duration by remember { mutableStateOf("") }
    var paymentInfo by remember { mutableStateOf("") }
    var lessonText by remember { mutableStateOf("") }
    var contentUrl by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.trainingAddTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120); showError = false },
                    label = { Text(s.trainingTitleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("training_title_input")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it.take(200) },
                    label = { Text(s.trainingSubtitleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it.take(1000); showError = false },
                    label = { Text(s.trainingDescLabel) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("training_desc_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it.filter { ch -> ch.isDigit() || ch == '.' }; showError = false },
                        label = { Text(s.trainingPriceLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("training_price_input")
                    )
                    OutlinedTextField(
                        value = lessons,
                        onValueChange = { lessons = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text(s.trainingLessonsLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.take(60) },
                    label = { Text(s.trainingDurationLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = paymentInfo,
                    onValueChange = { paymentInfo = it.take(400) },
                    label = { Text(s.trainingPaymentInfoLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lessonText,
                    onValueChange = { lessonText = it; showError = false },
                    label = { Text(s.trainingContentTextLabel) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("training_content_input")
                )
                OutlinedTextField(
                    value = contentUrl,
                    onValueChange = { contentUrl = it.take(1000); showError = false },
                    label = { Text(s.trainingContentUrlLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showError) {
                    Text(
                        text = s.invalidNumberError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = price.toDoubleOrNull() ?: 0.0
                    val l = (lessons.toIntOrNull() ?: 1).coerceIn(1, 500)
                    val cleanUrl = contentUrl.trim()
                    val badUrl = cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://")
                    if (title.isBlank() || desc.isBlank() || lessonText.isBlank() || p <= 0.0 || badUrl) {
                        showError = true
                    } else {
                        onCreate(
                            title.trim(),
                            subtitle.trim(),
                            desc.trim(),
                            p,
                            l,
                            duration.trim(),
                            paymentInfo.trim(),
                            lessonText.trim(),
                            cleanUrl
                        )
                    }
                },
                modifier = Modifier.testTag("training_save_button")
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun RequestTrainingDialog(
    training: FsTraining,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.trainingRequestTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${training.title} • ${s.trainingPriceText(training.priceSom)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (training.paymentInfo.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = training.paymentInfo,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Text(
                    text = s.trainingRequestHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text(s.trainingRequestNoteLabel) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("training_order_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(note.trim()) },
                modifier = Modifier.testTag("training_order_submit_button")
            ) {
                Text(s.trainingRequestBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun TrainingContentDialog(
    training: FsTraining,
    isLoading: Boolean,
    content: FsTrainingContent?,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Outlined.LockOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(training.title) },
        text = {
            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text(s.trainingContentLoading, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (content != null && content.lessonText.isNotBlank()) {
                        Text(
                            text = content.lessonText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = training.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val rawUrl = content?.contentUrl.orEmpty().trim()
                    if (rawUrl.startsWith("https://")) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(s.trainingOpenLinkBtn, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
fun DeleteTrainingDialog(
    training: FsTraining,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val s = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.trainingDeleteTitle) },
        text = { Text(s.trainingDeleteBody(training.title)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(s.delete)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
