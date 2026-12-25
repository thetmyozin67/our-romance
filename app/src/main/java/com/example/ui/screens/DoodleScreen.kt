package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.theme.DoodleColors
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.MoonlightText
import com.example.ui.theme.RosePrimary
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.StarDustMuted
import com.example.ui.theme.TwilightBorder
import com.example.ui.theme.TwilightBorderStrong
import com.example.ui.theme.TwilightSurface
import com.example.util.DoodleEncoder
import com.example.util.DoodleStroke

@Composable
fun DoodleScreen(
    isBusy: Boolean,
    onSendDoodle: (base64Png: String, caption: String, onDone: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strokes = remember { mutableStateListOf<DoodleStroke>() }
    val currentPoints = remember { mutableStateListOf<Offset>() }
    var selectedColor by remember { mutableStateOf(DoodleColors.first()) }
    var brushFraction by remember { mutableFloatStateOf(0.018f) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var caption by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Midnight Doodle",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoseSoft,
                )
                Text(
                    text = "Draw a little note & send it straight to chat",
                    style = MaterialTheme.typography.bodySmall,
                    color = StarDustMuted,
                )
            }
            Row {
                IconButton(
                    onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    enabled = strokes.isNotEmpty(),
                    modifier = Modifier.testTag("doodle_undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo stroke",
                        tint = if (strokes.isNotEmpty()) RoseSoft else StarDustMuted.copy(alpha = 0.4f),
                    )
                }
                IconButton(
                    onClick = { strokes.clear() },
                    enabled = strokes.isNotEmpty(),
                    modifier = Modifier.testTag("doodle_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Clear canvas",
                        tint = if (strokes.isNotEmpty()) RosePrimary else StarDustMuted.copy(alpha = 0.4f),
                    )
                }
            }
        }

        // Drawing pad
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(TwilightSurface)
                .border(1.5.dp, TwilightBorderStrong, RoundedCornerShape(24.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(selectedColor, brushFraction) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            currentPoints.clear()
                            currentPoints.add(offset)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            currentPoints.add(change.position)
                        },
                        onDragEnd = {
                            if (currentPoints.isNotEmpty()) {
                                strokes.add(
                                    DoodleStroke(
                                        points = currentPoints.toList(),
                                        color = selectedColor,
                                        strokeWidthFraction = brushFraction,
                                    )
                                )
                                currentPoints.clear()
                            }
                        },
                        onDragCancel = { currentPoints.clear() },
                    )
                }
                .testTag("doodle_canvas"),
        ) {
            if (strokes.isEmpty() && currentPoints.isEmpty()) {
                Text(
                    text = "Trace a heart, a star, or anything sweet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StarDustMuted.copy(alpha = 0.45f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                fun drawStroke(points: List<Offset>, color: Color, widthFraction: Float) {
                    if (points.isEmpty()) return
                    val strokePx = (widthFraction * size.width).coerceAtLeast(3f)
                    if (points.size == 1) {
                        drawCircle(color = color, radius = strokePx / 2f, center = points.first())
                    } else {
                        val path = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val curr = points[i]
                                quadraticTo(
                                    prev.x,
                                    prev.y,
                                    (prev.x + curr.x) / 2f,
                                    (prev.y + curr.y) / 2f,
                                )
                            }
                            lineTo(points.last().x, points.last().y)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }

                strokes.forEach { s -> drawStroke(s.points, s.color, s.strokeWidthFraction) }
                if (currentPoints.isNotEmpty()) {
                    drawStroke(currentPoints, selectedColor, brushFraction)
                }
            }
        }

        // Controls card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = TwilightBorder,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Pastel color palette
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DoodleColors.forEach { color ->
                        val isSelected = color == selectedColor
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(if (isSelected) 34.dp else 28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.2f),
                                    shape = CircleShape,
                                )
                                .clickable { selectedColor = color }
                                .testTag("doodle_color_${color.value}"),
                        )
                    }
                }

                // Brush size slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Brush",
                        style = MaterialTheme.typography.labelMedium,
                        color = StarDustMuted,
                    )
                    Slider(
                        value = brushFraction,
                        onValueChange = { brushFraction = it },
                        valueRange = 0.008f..0.045f,
                        colors = SliderDefaults.colors(
                            thumbColor = selectedColor,
                            activeTrackColor = selectedColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("doodle_brush_slider"),
                    )
                    Box(
                        modifier = Modifier
                            .size(((brushFraction * 460f).coerceIn(6f, 22f)).dp)
                            .clip(CircleShape)
                            .background(selectedColor),
                    )
                }

                // Caption + Send to Chat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 80) caption = it },
                        placeholder = {
                            Text("Add a note (optional)", color = StarDustMuted.copy(alpha = 0.7f))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = TwilightBorder,
                            focusedTextColor = MoonlightText,
                            unfocusedTextColor = MoonlightText,
                            cursorColor = RosePrimary,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val base64 = DoodleEncoder.encodeToBase64Png(
                                strokes = strokes.toList(),
                                canvasWidth = canvasSize.width.toFloat(),
                                canvasHeight = canvasSize.height.toFloat(),
                            )
                            if (base64.isNotBlank()) {
                                onSendDoodle(base64, caption.trim()) { ok ->
                                    if (ok) {
                                        strokes.clear()
                                        caption = ""
                                    }
                                }
                            }
                        },
                        enabled = strokes.isNotEmpty() && !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RosePrimary,
                            contentColor = MidnightDeep,
                        ),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("doodle_send_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MidnightDeep,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Send")
                        }
                    }
                }
            }
        }
    }
}
