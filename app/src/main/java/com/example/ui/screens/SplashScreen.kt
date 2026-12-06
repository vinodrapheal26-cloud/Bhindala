package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.BotanicalCornerLeavesCanvas
import com.example.ui.theme.BhindlaRoseAccent
import com.example.ui.theme.LocalBhindlaMoodColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BhindlaSplashScreen(
    onFinished: () -> Unit
) {
    val mood = LocalBhindlaMoodColors.current
    val accent = MaterialTheme.colorScheme.primary

    // Pop-up spring entrance for the 2nd image official logo
    val logoScale = remember { Animatable(0.22f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.55f) }
    val textAlpha = remember { Animatable(0f) }
    val screenAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        val popJob = launch {
            logoScale.animateTo(
                targetValue = 1.08f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        val ringJob = launch {
            ringScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        val fadeLogoJob = launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
            )
        }
        delay(240)
        textAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
        popJob.join()
        ringJob.join()
        fadeLogoJob.join()
        delay(1050)
        screenAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(screenAlpha.value)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        mood.gradientTop,
                        mood.gradientMid,
                        mood.gradientBottom
                    )
                )
            )
            .testTag("bhindla_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Decorative pastel waves & botanical leaves at bottom corners (matching mockup Screen 1)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Soft cloud wave at bottom
            val wave1 = Path().apply {
                moveTo(0f, h * 0.85f)
                quadraticTo(w * 0.28f, h * 0.78f, w * 0.55f, h * 0.86f)
                quadraticTo(w * 0.82f, h * 0.93f, w, h * 0.82f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(wave1, color = mood.leafTint.copy(alpha = 0.16f))

            // Subtle floating hearts around the top area
            drawCircle(
                color = accent.copy(alpha = 0.10f),
                radius = 120.dp.toPx(),
                center = Offset(w * 0.5f, h * 0.34f)
            )
        }
        BotanicalCornerLeavesCanvas(
            tint = mood.leafTint,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Pop-up official 2nd-image logo emblem inside luminous concentric halo
            Box(
                modifier = Modifier
                    .scale(ringScale.value)
                    .size(240.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.25f),
                                accent.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value)
                        .size(204.dp)
                        .shadow(18.dp, CircleShape, ambientColor = accent, spotColor = accent)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(4.dp, accent.copy(alpha = 0.65f), CircleShape)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_bhindla_logo),
                        contentDescription = "भिंडला (Bhindla) Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier.alpha(textAlpha.value),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "भिंडला",
                        fontSize = 46.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "♥",
                        fontSize = 28.sp,
                        color = BhindlaRoseAccent
                    )
                }

                Text(
                    text = "Your Daily Life Companion ♥",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontStyle = FontStyle.Italic,
                    color = accent,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Health • Routine • Happiness",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(26.dp))

                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.22f),
                    strokeWidth = 3.5.dp,
                    strokeCap = StrokeCap.Round
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Loading...",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                )
            }
        }
    }
}
