package com.maxplayer.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val infiniteTransition = rememberInfiniteTransition(label = "splash")

    // Simple smooth circular spinner rotation at the bottom
    val spinnerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinnerAngle"
    )

    // Subtle breathing glow on the center green ring
    val ringGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringGlowAlpha"
    )

    val badgeScale by infiniteTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badgeScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF14161A))
    ) {
        // Spotlight backdrop & stage glow matching reference splash layout
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.44f

            // Top overhead spotlight cone
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2B323D).copy(alpha = 0.72f),
                        Color(0xFF1B1F26).copy(alpha = 0.40f),
                        Color.Transparent
                    ),
                    center = Offset(cx, size.height * 0.08f),
                    radius = size.width * 0.95f
                )
            )

            // Subtle illuminated curved horizon stage beneath the emblem
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF252A33).copy(alpha = 0.65f),
                        Color(0xFF181B20).copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy + size.height * 0.14f),
                    radius = size.width * 0.85f
                ),
                topLeft = Offset(-size.width * 0.2f, cy + 28.dp.toPx()),
                size = Size(size.width * 1.4f, size.height * 0.48f)
            )

            // Soft drop shadow directly under the center badge
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.75f),
                        Color.Black.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy + 62.dp.toPx()),
                    radius = 52.dp.toPx()
                ),
                topLeft = Offset(cx - 52.dp.toPx(), cy + 50.dp.toPx()),
                size = Size(104.dp.toPx(), 24.dp.toPx())
            )
        }

        // Center Neon-Ring Play Emblem
        Canvas(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
        ) {
            val center = Offset(size.width * 0.5f, size.height * 0.50f)
            val outerRadius = 56.dp.toPx() * badgeScale
            val ringRadius = 43.dp.toPx() * badgeScale

            // Outer ambient green halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF25E639).copy(alpha = ringGlowAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius * 1.38f
                ),
                radius = outerRadius * 1.38f,
                center = center
            )

            // Glossy dark circular housing
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF2B2F36), Color(0xFF121418)),
                    start = Offset(center.x - outerRadius, center.y - outerRadius),
                    end = Offset(center.x + outerRadius, center.y + outerRadius)
                ),
                radius = outerRadius,
                center = center
            )

            // Subtle dark bevel rim
            drawCircle(
                color = Color(0xFF0A0C0E),
                radius = outerRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Inner dark face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2D333B), Color(0xFF171A1F)),
                    center = Offset(center.x, center.y - 10.dp.toPx()),
                    radius = ringRadius
                ),
                radius = ringRadius,
                center = center
            )

            // Vibrant green neon ring
            drawCircle(
                color = Color(0xFF25E639),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 6.5.dp.toPx())
            )

            // Crisp centered white Play triangle
            val triSize = 20.dp.toPx() * badgeScale
            val playPath = Path().apply {
                moveTo(center.x - triSize * 0.48f, center.y - triSize * 0.72f)
                lineTo(center.x + triSize * 0.82f, center.y)
                lineTo(center.x - triSize * 0.48f, center.y + triSize * 0.72f)
                close()
            }
            drawPath(path = playPath, color = Color.White)
        }

        // Bottom Simple Green Circular Arc Spinner + Tagline
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Canvas(modifier = Modifier.size(30.dp)) {
                val strokeW = 3.2.dp.toPx()
                val pad = strokeW / 2f
                val arcSize = Size(size.width - strokeW, size.height - strokeW)
                rotate(degrees = spinnerAngle) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color(0xFF1DB954).copy(alpha = 0.05f),
                            0.65f to Color(0xFF1DB954).copy(alpha = 0.85f),
                            1.0f to Color(0xFF25E639)
                        ),
                        startAngle = 0f,
                        sweepAngle = 215f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Video",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "|",
                    color = Color.White.copy(alpha = 0.40f),
                    fontSize = 15.sp
                )
                Text(
                    text = "Music",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "|",
                    color = Color.White.copy(alpha = 0.40f),
                    fontSize = 15.sp
                )
                Text(
                    text = "Downloader",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
