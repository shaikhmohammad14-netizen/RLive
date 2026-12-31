package app.rlive.mumbai.ui.background

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.ui.theme.RLiveTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-screen 3D Mumbai local train backdrop environment.
 * Features:
 * - Theme-matched photorealistic 3D EMU train render (Light, Dark, Discord Dark Glass)
 * - Fixed behind scrolling content with subtle scroll-linked parallax & 3D depth
 * - Optional restrained ambient breathing motion + headlight/sky shimmer
 * - Optional GPU-friendly Ambient Gradient layer (Soft / Balanced / Rich)
 * - Adaptive contrast scrim guaranteeing WCAG 2.2 AA readability in every mode
 * - Zero expensive continuous full-screen Gaussian blur
 */
@Composable
fun MumbaiTrainBackdrop(
    scrollProgress: Float = 0f,
    modifier: Modifier = Modifier
) {
    val prefs = RLiveTheme.preferences
    val colors = RLiveTheme.colors
    val depth = prefs.depthLevel

    val motionPhase = if (prefs.backgroundMotionEnabled) {
        val transition = rememberInfiniteTransition(label = "rliveTrainMotion")
        val t by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "motionPhase"
        )
        t
    } else 0f

    val breathe = if (prefs.backgroundMotionEnabled) sin(motionPhase * 2f * PI.toFloat()) else 0f
    val clampedScroll = scrollProgress.coerceIn(0f, 1f)
    val scale = depth.scaleRange + (breathe * 0.008f) + (clampedScroll * 0.02f)
    val translateX = breathe * (depth.parallaxPx * 0.25f)
    val translateY = (-clampedScroll * depth.parallaxPx) + (breathe * depth.parallaxPx * 0.14f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBase)
    ) {
        // Layer 1: High-res theme-matched 3D Mumbai local train scene
        Crossfade(
            targetState = prefs.theme,
            animationSpec = tween(420),
            label = "trainThemeCrossfade"
        ) { activeTheme ->
            val drawableRes = when (activeTheme) {
                AppTheme.LIGHT_GLASS -> R.drawable.bg_train_light
                AppTheme.DARK_GLASS -> R.drawable.bg_train_dark
                AppTheme.DISCORD_DARK -> R.drawable.bg_train_discord
            }
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = translateX
                        translationY = translateY
                    }
            )
        }

        // Layer 2: Restrained cinematic atmospheric lighting & rail glint overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Optional Ambient Gradient mode (NOT a fourth theme — adapts to active theme)
            if (prefs.ambientGradientEnabled) {
                val intensity = prefs.gradientIntensity.alphaScale
                val driftX = breathe * w * 0.06f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.ambientPrimary.copy(alpha = colors.ambientPrimary.alpha * intensity),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.18f + driftX, h * 0.16f),
                        radius = w * 0.92f
                    ),
                    radius = w * 0.92f,
                    center = Offset(w * 0.18f + driftX, h * 0.16f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.ambientSecondary.copy(alpha = colors.ambientSecondary.alpha * intensity),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.86f - driftX, h * 0.62f),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(w * 0.86f - driftX, h * 0.62f)
                )
            }

            // Subtle moving specular light sheen along horizon when motion is ON
            if (prefs.backgroundMotionEnabled) {
                val sheenCenterX = w * (0.2f + 0.6f * ((breathe + 1f) / 2f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isLight) 0.16f else 0.055f),
                            Color.Transparent
                        ),
                        center = Offset(sheenCenterX, h * 0.56f),
                        radius = w * 0.45f
                    ),
                    radius = w * 0.45f,
                    center = Offset(sheenCenterX, h * 0.56f)
                )
            }

            // Layer 3: Adaptive readability contrast scrim (protects header, cards, and bottom pill nav)
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to colors.scrimTop,
                        0.32f to colors.scrimMid,
                        0.66f to colors.scrimMid.copy(alpha = colors.scrimMid.alpha * 0.65f),
                        1.0f to colors.scrimBottom
                    )
                )
            )
        }
    }
}
