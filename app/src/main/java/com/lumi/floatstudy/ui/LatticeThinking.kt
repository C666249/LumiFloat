package com.lumi.floatstudy.ui

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale

/** Native Compose adaptation of the supplied LatticeLoader 3x3 orbit pattern.
 * Nine dots occupy the same grid for loading, completion and error.
 * On success EVERY dot fades to green, one by one; no separate spinner layer.
 */
@Composable
fun LatticeThinking(
    working: Boolean,
    finished: Boolean,
    failed: Boolean = false,
    startedElapsedMs: Long? = null,
    completedElapsedMs: Long? = null,
    modifier: Modifier = Modifier,
    onStop: (() -> Unit)? = null,
    showLabel: Boolean = true,
    showInlineBrandIcon: Boolean = false
) {
    val reduce = reducedMotion()
    var liveElapsed by remember(startedElapsedMs) { mutableLongStateOf(0L) }
    LaunchedEffect(working, startedElapsedMs) {
        if (working && startedElapsedMs != null) {
            while (true) {
                liveElapsed = (SystemClock.elapsedRealtime() - startedElapsedMs).coerceAtLeast(0L)
                delay(100L)
            }
        }
    }
    // No infinite recomposition after a terminal reply. Smooth periodic trail instead
    // of nine discrete opacity jumps at each tick or transition boundary.
    val phase = if (working && !reduce) {
        val cycle = rememberInfiniteTransition(label = "lattice-orbit")
        cycle.animateFloat(0f, 9f, infiniteRepeatable(
            tween(2180, easing = LinearEasing), RepeatMode.Restart),
            label = "lattice-progress").value
    } else 0f
    val order = remember { intArrayOf(0, 1, 2, 7, 8, 3, 6, 5, 4) }
    val elapsed = if (working) liveElapsed else completedElapsedMs
    val duration = elapsed?.let { String.format(Locale.US, "%.1f", it / 1000f) }
    val message = when {
        working -> if (duration != null) "思考中 · ${duration} 秒" else "思考中"
        failed -> if (duration != null) "处理失败 · ${duration} 秒" else "处理失败"
        finished -> if (duration != null) "思考了 ${duration} 秒" else "已完成"
        else -> "准备就绪"
    }
    Row(modifier.semantics { contentDescription = message },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
            for (row in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                    for (col in 0 until 3) {
                        val ordinal = order[row * 3 + col]
                        val animatedColor by animateColorAsState(
                            when {
                                failed -> Color(0xFFDB6470)
                                finished -> Color(0xFF28AA77)
                                else -> Color(0xFF7861D7)
                            },
                            animationSpec = if (reduce) snap() else tween(
                                durationMillis = 200,
                                delayMillis = if (finished) ordinal * 85 else 0
                            ), label = "lattice-dot-color-$row-$col"
                        )
                        val wrapped = ((phase - ordinal + 9f) % 9f)
                        val distance = minOf(wrapped, 9f - wrapped)
                        val pulse = (1f - distance / 2.4f).coerceIn(0f, 1f)
                        val runningAlpha = .22f + .78f * pulse * pulse * (3f - 2f * pulse)
                        Box(Modifier.size(3.5.dp)
                            .alpha(if (working && !reduce) runningAlpha else 1f)
                            .background(animatedColor.copy(alpha = if (!working && !finished && !failed) .35f else 1f), CircleShape))
                    }
                }
            }
        }
        // Integrated completion mark: never allocate a separate "Lumi" title row.
        // The 3x3 dots still complete their green transition as before.
        if (showInlineBrandIcon && finished && !working) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null,
                tint = Color(0xFF378C70), modifier = Modifier.size(12.dp))
        }
        if (showLabel) Text(message, color = if (failed) Danger else if (finished) Color(0xFF378C70) else SoftText,
            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
        if (showLabel && working && onStop != null) {
            androidx.compose.material3.TextButton(onClick = onStop,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                modifier = Modifier.height(29.dp)) {
                Text("停止", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
