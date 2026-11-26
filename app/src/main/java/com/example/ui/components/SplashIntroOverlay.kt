package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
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
 * Smooth GPU-driven launch splash animation showcasing the Unique DL logo,
 * expanding ambient ring, wordmark reveal, and slim loading sweep.
 */
@Composable
fun SplashIntroOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.68f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.82f) }
    val ringAlpha = remember { Animatable(0.65f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(24f) }
    val barProgress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        launch {
            logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                1f,
                spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            delay(90L)
            launch {
                ringScale.animateTo(1.52f, tween(820, easing = FastOutSlowInEasing))
            }
            launch {
                ringAlpha.animateTo(0f, tween(820, easing = FastOutSlowInEasing))
            }
        }
        launch {
            delay(200L)
            launch { textAlpha.animateTo(1f, tween(360, easing = FastOutSlowInEasing)) }
            launch { textOffsetY.animateTo(0f, tween(380, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(180L)
            barProgress.animateTo(1f, tween(1050, easing = FastOutSlowInEasing))
        }
        delay(1420L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(300, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.04f, animationSpec = tween(300)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF08090D))
                .testTag("splash_intro_overlay"),
            contentAlignment = Alignment.Center
        ) {
            // Subtle ambient radial halo behind logo
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value * 0.42f
                    }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                UdlRed.copy(alpha = 0.55f),
                                UdlRedDark.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    // Expanding outer pulse ring
                    Surface(
                        modifier = Modifier
                            .size(116.dp)
                            .graphicsLayer {
                                scaleX = ringScale.value
                                scaleY = ringScale.value
                                alpha = ringAlpha.value
                            },
                        shape = RoundedCornerShape(32.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.5.dp, UdlRed.copy(alpha = 0.85f))
                    ) {}

                    // Main UDL App Logo
                    Surface(
                        modifier = Modifier
                            .size(106.dp)
                            .graphicsLayer {
                                scaleX = logoScale.value
                                scaleY = logoScale.value
                                alpha = logoAlpha.value
                            },
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFF151821),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        shadowElevation = 18.dp
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.unique_dl_logo),
                            contentDescription = "Unique DL Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(28.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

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
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Fast Video & Media Toolkit",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF8E96A8)
                    )
                }

                Spacer(modifier = Modifier.height(34.dp))

                // Sleek slim SaaS progress hairline
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barProgress.value)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(UdlRed, Color(0xFFFF6B5B))))
                    )
                }
            }

            // Quiet developer credit anchored cleanly at bottom
            Text(
                text = "Developed by Sajjad Sordar",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6B7280),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .graphicsLayer { alpha = textAlpha.value }
            )
        }
    }
}
