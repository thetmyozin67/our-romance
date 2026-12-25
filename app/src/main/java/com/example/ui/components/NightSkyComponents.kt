package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.LavenderSecondary
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.RosePrimary
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.StarlightGold
import com.example.ui.theme.TwilightBorder
import com.example.ui.theme.TwilightGlass
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class StarPoint(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val phase: Float,
    val color: Color,
)

@Composable
fun NightSkyBackdrop(
    modifier: Modifier = Modifier,
    scrimAlpha: Float = 0.62f,
    content: @Composable BoxScope.() -> Unit,
) {
    val stars = remember {
        val rng = Random(42)
        List(38) {
            val tint = when (rng.nextInt(5)) {
                0 -> RoseSoft
                1 -> LavenderSecondary
                2 -> StarlightGold
                else -> Color.White
            }
            StarPoint(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat() * 0.85f,
                radius = 1.2f + rng.nextFloat() * 2.2f,
                phase = rng.nextFloat() * 6.28f,
                color = tint,
            )
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "stars_twinkle")
    val twinkleTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "twinkle_phase",
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_night_sky_bg_1798202063614)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightDeep),
    ) {
        AsyncImage(
            model = R.drawable.img_night_sky_bg_1798202063614,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MidnightNavy.copy(alpha = scrimAlpha + 0.14f),
                            MidnightNavy.copy(alpha = scrimAlpha - 0.08f),
                            MidnightDeep.copy(alpha = (scrimAlpha + 0.24f).coerceAtMost(0.95f)),
                        )
                    )
                ),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft rose ambient nebula glow in top right
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(RosePrimary.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.width * 0.72f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.14f),
                radius = size.width * 0.72f,
            )
            // Soft lavender glow bottom left
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(LavenderSecondary.copy(alpha = 0.09f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.78f),
                    radius = size.width * 0.65f,
                ),
                center = Offset(size.width * 0.12f, size.height * 0.78f),
                radius = size.width * 0.65f,
            )
            stars.forEach { star ->
                val pulse = 0.25f + 0.75f * ((sin(twinkleTime + star.phase) + 1f) / 2f)
                drawCircle(
                    color = star.color.copy(alpha = pulse * 0.75f),
                    radius = star.radius * density * 0.65f,
                    center = Offset(star.xFraction * size.width, star.yFraction * size.height),
                )
            }
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    borderColor: Color = TwilightBorder,
    containerColor: Color = TwilightGlass,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}

private data class FloatingParticle(
    val xStart: Float,
    val yStart: Float,
    val speedY: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val sizeDp: Float,
    val rotation: Float,
    val color: Color,
    val isSparkle: Boolean,
    val delayFraction: Float,
)

@Composable
fun FloatingHeartsOverlay(
    burstTrigger: Int,
    modifier: Modifier = Modifier,
) {
    if (burstTrigger <= 0) return

    val particles = remember(burstTrigger) {
        val rng = Random(burstTrigger * 7919)
        List(22) { idx ->
            val palette = listOf(RosePrimary, RoseSoft, LavenderSecondary, StarlightGold)
            FloatingParticle(
                xStart = 0.12f + rng.nextFloat() * 0.76f,
                yStart = 0.78f + rng.nextFloat() * 0.24f,
                speedY = 0.42f + rng.nextFloat() * 0.42f,
                swayAmp = 0.025f + rng.nextFloat() * 0.045f,
                swayFreq = 3f + rng.nextFloat() * 4f,
                sizeDp = if (idx % 4 == 0) 10f + rng.nextFloat() * 6f else 15f + rng.nextFloat() * 14f,
                rotation = -24f + rng.nextFloat() * 48f,
                color = palette[rng.nextInt(palette.size)],
                isSparkle = idx % 4 == 0,
                delayFraction = rng.nextFloat() * 0.26f,
            )
        }
    }

    var startNanos by remember(burstTrigger) { mutableLongStateOf(0L) }
    var elapsedSec by remember(burstTrigger) { mutableLongStateOf(0L) }

    LaunchedEffect(burstTrigger) {
        startNanos = 0L
        while (true) {
            val done = withFrameNanos { frame ->
                if (startNanos == 0L) startNanos = frame
                elapsedSec = frame - startNanos
                elapsedSec > 2_600_000_000L
            }
            if (done) break
        }
    }

    val progress = (elapsedSec / 2_600_000_000f).coerceIn(0f, 1f)
    if (progress >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        particles.forEach { p ->
            val localT = ((progress - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
            if (localT <= 0f || localT >= 1f) return@forEach

            val alpha = when {
                localT < 0.15f -> localT / 0.15f
                localT > 0.72f -> (1f - localT) / 0.28f
                else -> 1f
            }.coerceIn(0f, 1f)

            val cx = (p.xStart + sin(localT * p.swayFreq * PI).toFloat() * p.swayAmp) * size.width
            val cy = (p.yStart - localT * p.speedY) * size.height
            val pxSize = p.sizeDp * density * (0.75f + 0.35f * sin(localT * PI).toFloat())

            rotate(degrees = p.rotation * (1f - localT * 0.4f), pivot = Offset(cx, cy)) {
                if (p.isSparkle) {
                    val path = Path().apply {
                        moveTo(cx, cy - pxSize * 0.65f)
                        quadraticTo(cx, cy, cx + pxSize * 0.65f, cy)
                        quadraticTo(cx, cy, cx, cy + pxSize * 0.65f)
                        quadraticTo(cx, cy, cx - pxSize * 0.65f, cy)
                        quadraticTo(cx, cy, cx, cy - pxSize * 0.65f)
                        close()
                    }
                    drawPath(path, color = p.color.copy(alpha = alpha))
                } else {
                    val path = Path().apply {
                        moveTo(cx, cy + pxSize * 0.42f)
                        cubicTo(
                            cx - pxSize * 0.72f, cy - pxSize * 0.05f,
                            cx - pxSize * 0.56f, cy - pxSize * 0.70f,
                            cx, cy - pxSize * 0.28f,
                        )
                        cubicTo(
                            cx + pxSize * 0.56f, cy - pxSize * 0.70f,
                            cx + pxSize * 0.72f, cy - pxSize * 0.05f,
                            cx, cy + pxSize * 0.42f,
                        )
                        close()
                    }
                    drawPath(path, color = p.color.copy(alpha = alpha * 0.92f))
                }
            }
        }
    }
}

@Composable
fun ThinkingToastBanner(
    message: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        ) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xEE2B1633),
            border = BorderStroke(1.dp, RosePrimary.copy(alpha = 0.65f)),
            shadowElevation = 10.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = RosePrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = RoseSoft,
                )
            }
        }
    }
}
