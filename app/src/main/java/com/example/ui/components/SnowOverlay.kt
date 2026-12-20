package com.example.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val xFraction: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val driftPhase: Float,
    val alpha: Float,
)

@Composable
fun SnowOverlay(
    enabled: Boolean,
    tint: Color = Color.White,
    flakeCount: Int = 46,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animationsAllowed = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        } catch (_: Exception) {
            true
        }
    }

    if (!enabled || !animationsAllowed) return

    val flakes = remember(flakeCount) {
        val rng = Random(42)
        List(flakeCount) {
            Snowflake(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                radiusDp = 1.6f + rng.nextFloat() * 3.0f,
                speedFactor = 0.032f + rng.nextFloat() * 0.048f,
                driftPhase = (rng.nextFloat() * 2f * PI).toFloat(),
                alpha = 0.25f + rng.nextFloat() * 0.55f,
            )
        }
    }

    var frameTimeNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(enabled) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            frameTimeNanos = now - start
        }
    }

    val seconds = frameTimeNanos / 1_000_000_000f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        flakes.forEach { flake ->
            val yNorm = (flake.yOffset + seconds * flake.speedFactor) % 1f
            val driftPx = sin(flake.driftPhase + seconds * 1.05f) * 14.dp.toPx()
            val x = (flake.xFraction * w + driftPx + w) % w
            val y = yNorm * h
            drawCircle(
                color = tint.copy(alpha = flake.alpha),
                radius = flake.radiusDp.dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}
