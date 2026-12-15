package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.exp

/**
 * Observes the current screen's [Lifecycle] so animations automatically pause on
 * ON_PAUSE / ON_STOP and resume smoothly on ON_RESUME.
 */
@Composable
fun rememberIsScreenResumed(): State<Boolean> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isResumedState = remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumedState.value =
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    return isResumedState
}

/**
 * Monotonic frame-clock animation timer bound strictly to [active] and the screen's
 * RESUMED lifecycle state.
 *
 * Uses [withFrameNanos] directly rather than `rememberInfiniteTransition` or
 * `MotionDurationScale`, ensuring smooth continuous motion even when Android
 * Battery Saver / Power-Saving Mode sets `ANIMATOR_DURATION_SCALE = 0f`.
 */
@Composable
fun rememberPowerSafeAnimationClock(active: Boolean = true): FloatState {
    val isResumed by rememberIsScreenResumed()
    val elapsedSeconds = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(active, isResumed) {
        if (!active || !isResumed) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (isActive) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSeconds =
                        ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSeconds.floatValue += deltaSeconds
                }
                lastFrameNanos = frameTimeNanos
            }
        }
    }

    return elapsedSeconds
}

/**
 * Smooth lifecycle-bound float interpolator immune to `MotionDurationScale = 0f`
 * under device power-saving modes. Stops ticking cleanly once settled at [targetValue].
 */
@Composable
fun rememberPowerSafeSmoothFloat(
    targetValue: Float,
    dampingSpeed: Float = 8f
): FloatState {
    val isResumed by rememberIsScreenResumed()
    val currentValue = remember { mutableFloatStateOf(targetValue) }

    LaunchedEffect(targetValue, isResumed) {
        if (!isResumed) {
            currentValue.floatValue = targetValue
            return@LaunchedEffect
        }
        if (abs(targetValue - currentValue.floatValue) < 0.0005f) {
            currentValue.floatValue = targetValue
            return@LaunchedEffect
        }

        var lastFrameNanos = 0L
        while (isActive && abs(targetValue - currentValue.floatValue) >= 0.0005f) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrameNanos != 0L) {
                    val dt = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val factor = 1f - exp(-dampingSpeed * dt)
                    currentValue.floatValue += (targetValue - currentValue.floatValue) * factor
                }
                lastFrameNanos = frameTimeNanos
            }
        }
        if (abs(targetValue - currentValue.floatValue) < 0.0005f) {
            currentValue.floatValue = targetValue
        }
    }

    return currentValue
}
