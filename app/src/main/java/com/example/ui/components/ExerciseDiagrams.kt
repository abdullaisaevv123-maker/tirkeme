package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExerciseId
import com.example.ui.theme.ScaleAmber
import com.example.ui.theme.ScaleBlue
import com.example.ui.theme.ScaleDanger
import com.example.ui.theme.ScaleTeal

@Composable
fun ExerciseDiagram(
    exerciseId: ExerciseId,
    modifier: Modifier = Modifier.size(84.dp)
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            color = container,
            cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
            size = size
        )

        when (exerciseId) {
            ExerciseId.WARMUP -> {
                // Warm compress bar + rising steam waves
                drawRoundRect(
                    color = secondary.copy(alpha = 0.9f),
                    topLeft = Offset(w * 0.16f, h * 0.56f),
                    size = Size(w * 0.68f, h * 0.24f),
                    cornerRadius = CornerRadius(h * 0.1f, h * 0.1f)
                )
                val stroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
                listOf(0.32f, 0.50f, 0.68f).forEach { xFrac ->
                    val path = Path().apply {
                        moveTo(w * xFrac, h * 0.48f)
                        cubicTo(
                            w * (xFrac - 0.07f), h * 0.36f,
                            w * (xFrac + 0.07f), h * 0.28f,
                            w * xFrac, h * 0.18f
                        )
                    }
                    drawPath(path, color = primary, style = stroke)
                }
            }

            ExerciseId.STRETCH -> {
                // Horizontal balanced bar + directional arrows
                drawRoundRect(
                    color = ScaleBlue.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.14f, h * 0.40f),
                    size = Size(w * 0.38f, h * 0.20f),
                    cornerRadius = CornerRadius(h * 0.1f, h * 0.1f)
                )
                val stroke = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawLine(
                    color = primary,
                    start = Offset(w * 0.58f, h * 0.50f),
                    end = Offset(w * 0.85f, h * 0.50f),
                    strokeWidth = w * 0.065f,
                    cap = StrokeCap.Round
                )
                val arrow = Path().apply {
                    moveTo(w * 0.74f, h * 0.36f)
                    lineTo(w * 0.86f, h * 0.50f)
                    lineTo(w * 0.74f, h * 0.64f)
                }
                drawPath(arrow, color = primary, style = stroke)
            }

            ExerciseId.JELQ -> {
                // Ring symbol + gentle upward motion arrow
                drawCircle(
                    color = secondary,
                    radius = w * 0.21f,
                    center = Offset(w * 0.50f, h * 0.38f),
                    style = Stroke(width = w * 0.08f)
                )
                drawCircle(
                    color = secondary.copy(alpha = 0.3f),
                    radius = w * 0.06f,
                    center = Offset(w * 0.50f, h * 0.38f)
                )
                val stroke = Stroke(width = w * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawLine(
                    color = primary,
                    start = Offset(w * 0.50f, h * 0.84f),
                    end = Offset(w * 0.50f, h * 0.63f),
                    strokeWidth = w * 0.06f,
                    cap = StrokeCap.Round
                )
                val arrow = Path().apply {
                    moveTo(w * 0.39f, h * 0.71f)
                    lineTo(w * 0.50f, h * 0.61f)
                    lineTo(w * 0.61f, h * 0.71f)
                }
                drawPath(arrow, color = primary, style = stroke)
            }

            ExerciseId.KEGEL -> {
                // Smooth muscle arc + upward lift arrow
                val arc = Path().apply {
                    moveTo(w * 0.18f, h * 0.74f)
                    cubicTo(
                        w * 0.22f, h * 0.24f,
                        w * 0.78f, h * 0.24f,
                        w * 0.82f, h * 0.74f
                    )
                }
                drawPath(arc, color = ScaleBlue, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
                val stroke = Stroke(width = w * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawLine(
                    color = primary,
                    start = Offset(w * 0.50f, h * 0.82f),
                    end = Offset(w * 0.50f, h * 0.48f),
                    strokeWidth = w * 0.06f,
                    cap = StrokeCap.Round
                )
                val arrow = Path().apply {
                    moveTo(w * 0.38f, h * 0.58f)
                    lineTo(w * 0.50f, h * 0.46f)
                    lineTo(w * 0.62f, h * 0.58f)
                }
                drawPath(arrow, color = primary, style = stroke)
            }
        }
    }
}

@Composable
fun LevelScaleChart(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        val s = com.example.data.LocalAppStrings.current
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Text(
                text = s.scaleStretch,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ScaleBlue,
                modifier = Modifier.weight(0.40f)
            )
            Text(
                text = s.scaleJelq,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ScaleTeal,
                modifier = Modifier.weight(0.35f)
            )
            Text(
                text = s.scaleDanger,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ScaleDanger,
                modifier = Modifier.weight(0.25f)
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val h = size.height
            val w = size.width
            // Background track
            drawRoundRect(
                color = Color.LightGray.copy(alpha = 0.25f),
                cornerRadius = CornerRadius(h / 2f, h / 2f),
                size = size
            )
            // 0–40% blue zone (Stretch)
            drawRoundRect(
                color = ScaleBlue,
                topLeft = Offset.Zero,
                size = Size(w * 0.40f, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f)
            )
            // 40–50% transition buffer
            drawRect(
                color = ScaleAmber.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.40f, 0f),
                size = Size(w * 0.10f, h)
            )
            // 50–75% teal zone (Jelq)
            drawRect(
                color = ScaleTeal,
                topLeft = Offset(w * 0.50f, 0f),
                size = Size(w * 0.25f, h)
            )
            // 75–100% danger zone
            drawRoundRect(
                color = ScaleDanger,
                topLeft = Offset(w * 0.75f, 0f),
                size = Size(w * 0.25f, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f)
            )
            // Squaring inner join of right segment
            drawRect(
                color = ScaleDanger,
                topLeft = Offset(w * 0.75f, 0f),
                size = Size(w * 0.06f, h)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("0%", "25%", "50%", "75%", "100%").forEachIndexed { idx, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (idx < 4) Modifier.weight(1f) else Modifier
                )
            }
        }
    }
}
