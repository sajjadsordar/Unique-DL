package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.UdlRed
import com.example.ui.theme.UdlRedDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Crisp, lightweight GPU-driven launch splash animation using the optimized xxxhdpi brand logo.
 * Unmounts completely once [onFinished] triggers so zero animation resources remain in memory.
 */
@Composable
fun SplashIntroOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.86f) }
    val ringAlpha = remember { Animatable(0.6f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(18f) }
    val overlayAlpha = remember { Animatable(1f) }
    val barProgress = remember { Animatable(0f) }

    val haloBrush = remember {
        Brush.radialGradient(
            colors = listOf(
                UdlRed.copy(alpha = 0.45f),
                UdlRedDark.copy(alpha = 0.12f),
                Color.Transparent
            )
        )
    }
    val barBrush = remember {
        Brush.horizontalGradient(listOf(UdlRed, Color(0xFFFF6B5B)))
    }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch {
            logoScale.animateTo(
                1f,
                spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessMedium)
            )
        }
        launch {
            delay(70L)
            launch { ringScale.animateTo(1.45f, tween(700, easing = FastOutSlowInEasing)) }
            launch { ringAlpha.animateTo(0f, tween(700, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(160L)
            launch { textAlpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
            launch { textOffsetY.animateTo(0f, tween(300, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(140L)
            barProgress.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
        }
        delay(1080L)
        overlayAlpha.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(Color(0xFF0A0C12))
            .testTag("splash_intro_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(250.dp)
                .graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha = logoAlpha.value * 0.45f
                }
                .background(haloBrush, CircleShape)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier
                        .size(112.dp)
                        .graphicsLayer {
                            scaleX = ringScale.value
                            scaleY = ringScale.value
                            alpha = ringAlpha.value
                        },
                    shape = RoundedCornerShape(30.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, UdlRed.copy(alpha = 0.8f))
                ) {}

                Surface(
                    modifier = Modifier
                        .size(100.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        },
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF151822),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_udl_brand),
                        contentDescription = "Unique DL Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(26.dp))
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
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF8FAFC),
                    letterSpacing = (-0.5).sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "All-in-One Video & Media Downloader",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barProgress.value)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(barBrush)
                )
            }
        }

        Text(
            text = "Developed by Sajjad Sordar",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF64748B),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
                .graphicsLayer { alpha = textAlpha.value }
        )
    }
}
