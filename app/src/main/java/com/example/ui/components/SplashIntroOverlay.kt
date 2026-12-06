package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandCrimsonGlow
import com.example.ui.theme.BrandCrimsonNight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Obsidian-Emerald aurora launch splash with expanding geometric halo ring and spring UDL emblem.
 */
@Composable
fun SplashIntroOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.84f) }
    val logoAlpha = remember { Animatable(0.25f) }
    val haloProgress = remember { Animatable(0.35f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(14f) }
    val overlayAlpha = remember { Animatable(1f) }

    val splashGradient = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0A0B0E), Color(0xFF28070D), BrandCrimsonNight, Color(0xFF121318))
        )
    }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
        launch {
            logoScale.animateTo(
                1f,
                spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            haloProgress.animateTo(1.25f, tween(760, easing = FastOutSlowInEasing))
        }
        launch {
            delay(90L)
            launch { textAlpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
            launch {
                textOffsetY.animateTo(
                    0f,
                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
        delay(840L)
        overlayAlpha.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0E))
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(splashGradient)
            .testTag("splash_intro_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.44f)
            val progress = haloProgress.value
            val ringAlpha = (1.3f - progress).coerceIn(0f, 0.35f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrandCrimson.copy(alpha = 0.34f), Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.62f
                ),
                radius = size.minDimension * 0.62f,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE2E8F0).copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.16f),
                    radius = size.minDimension * 0.50f
                ),
                radius = size.minDimension * 0.50f,
                center = Offset(size.width * 0.16f, size.height * 0.16f)
            )
            drawCircle(
                color = BrandCrimsonGlow.copy(alpha = ringAlpha),
                radius = size.minDimension * 0.24f * progress,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = Color(0xFFE2E8F0).copy(alpha = ringAlpha * 0.55f),
                radius = size.minDimension * 0.36f * progress,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color.White,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .size(98.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_udl_brand),
                        contentDescription = "Unique DL Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffsetY.value
                }
            ) {
                Text(
                    text = "Unique DL",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color.White.copy(alpha = 0.10f)
                ) {
                    Text(
                        text = "Media Saver  •  Postcards  •  Audio Studio",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFD6DA),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Text(
            text = "Crafted by Sajjad Sordar",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = Color.White.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 38.dp)
                .graphicsLayer { alpha = textAlpha.value }
        )
    }
}
