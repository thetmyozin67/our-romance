package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.Base64
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.ByteArrayOutputStream

data class DoodleStroke(
    val points: List<Offset>,
    val color: Color,
    val strokeWidthFraction: Float,
)

object DoodleEncoder {
    fun encodeToBase64Png(
        strokes: List<DoodleStroke>,
        canvasWidth: Float,
        canvasHeight: Float,
        outputWidth: Int = 480,
    ): String {
        if (strokes.isEmpty() || canvasWidth <= 0f || canvasHeight <= 0f) return ""
        val aspect = (canvasHeight / canvasWidth).coerceIn(0.6f, 1.4f)
        val outputHeight = (outputWidth * aspect).toInt().coerceAtLeast(240)
        val bitmap = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.parseColor("#111834"))

        val scaleX = outputWidth / canvasWidth
        val scaleY = outputHeight / canvasHeight
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            paint.color = stroke.color.toArgb()
            paint.strokeWidth = (stroke.strokeWidthFraction * outputWidth).coerceAtLeast(3f)

            if (stroke.points.size == 1) {
                paint.style = Paint.Style.FILL
                val p = stroke.points.first()
                canvas.drawCircle(p.x * scaleX, p.y * scaleY, paint.strokeWidth / 2f, paint)
                paint.style = Paint.Style.STROKE
            } else {
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.x * scaleX, first.y * scaleY)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val curr = stroke.points[i]
                    val midX = (prev.x + curr.x) / 2f * scaleX
                    val midY = (prev.y + curr.y) / 2f * scaleY
                    path.quadTo(prev.x * scaleX, prev.y * scaleY, midX, midY)
                }
                val last = stroke.points.last()
                path.lineTo(last.x * scaleX, last.y * scaleY)
                canvas.drawPath(path, paint)
            }
        }

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
        bitmap.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
