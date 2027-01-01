package com.maxplayer.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val logoAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "logoAlpha"
    )

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.90f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "logoScale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splashSpinner")
    val spinnerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinnerAngle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E1114))
    ) {
        // Center: Unique Geometric Max Player Logo + Minimal Wordmark
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-24).dp)
                .alpha(logoAlpha)
                .scale(logoScale),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1A2026), Color(0xFF12161B))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF26E07F).copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val sx = size.width / 108f
                    val sy = size.height / 108f

                    // Left geometric M-pillar & inner fold (crisp white)
                    val mWingPath = Path().apply {
                        moveTo(22f * sx, 80f * sy)
                        lineTo(22f * sx, 28f * sy)
                        lineTo(35f * sx, 28f * sy)
                        lineTo(54f * sx, 51f * sy)
                        lineTo(45f * sx, 61f * sy)
                        lineTo(34f * sx, 47f * sy)
                        lineTo(34f * sx, 80f * sy)
                        close()
                    }
                    drawPath(path = mWingPath, color = Color(0xFFF5F7FA))

                    // Right integrated Play chevron — upper bright mint-emerald facet
                    val upperPlayPath = Path().apply {
                        moveTo(52f * sx, 28f * sy)
                        lineTo(88f * sx, 54f * sy)
                        lineTo(52f * sx, 54f * sy)
                        close()
                    }
                    drawPath(path = upperPlayPath, color = Color(0xFF26E07F))

                    // Right integrated Play chevron — lower deep-emerald facet
                    val lowerPlayPath = Path().apply {
                        moveTo(52f * sx, 54f * sy)
                        lineTo(88f * sx, 54f * sy)
                        lineTo(52f * sx, 80f * sy)
                        close()
                    }
                    drawPath(path = lowerPlayPath, color = Color(0xFF16A34A))
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "MAX",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )
                Text(
                    text = "PLAYER",
                    color = Color(0xFF26E07F),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 3.sp
                )
            }
        }

        // Bottom: Minimal Circular Arc Loader
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(bottom = 44.dp)
                .size(26.dp)
        ) {
            val strokeW = 2.8.dp.toPx()
            val pad = strokeW / 2f
            val arcSize = Size(size.width - strokeW, size.height - strokeW)
            rotate(degrees = spinnerAngle) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color(0xFF26E07F).copy(alpha = 0.04f),
                        0.65f to Color(0xFF1DB954).copy(alpha = 0.85f),
                        1.0f to Color(0xFF26E07F)
                    ),
                    startAngle = 0f,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }
        }
    }
}
