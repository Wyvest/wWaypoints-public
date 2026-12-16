package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.max

// Layouts that reproduce the classic details panel geometry, where cards share edges. They
// compose their content twice (natural size, then final size) instead of asking for intrinsic
// sizes, which several design-ui controls do not support.

/**
 * [count] children side by side with [weights] of the width and the same height: the tallest
 * child's, so the classic Label and Block Display cards always end on one line.
 */
@Composable
internal fun EqualHeightRow(weights: List<Float>, gap: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SubcomposeLayout(modifier) { constraints ->
        val gapPx = gap.roundToPx()
        val probe = subcompose(Pass.Probe, content)
        val count = probe.size
        val total = weights.take(count).sum().coerceAtLeast(0.0001f)
        val available = max(0, constraints.maxWidth - gapPx * (count - 1).coerceAtLeast(0))
        val widths = IntArray(count) { (available * (weights.getOrElse(it) { 1f } / total)).toInt() }
        if (count > 0) widths[count - 1] += available - widths.sum()
        val height = probe.mapIndexed { i, m -> m.measure(Constraints(maxWidth = widths[i])).height }.maxOrNull() ?: 0
        val fixed = height.coerceIn(constraints.minHeight, constraints.maxHeight)
        val placeables = subcompose(Pass.Final, content).mapIndexed { i, m -> m.measure(Constraints.fixed(widths.getOrElse(i) { 0 }, fixed)) }
        layout(constraints.maxWidth, fixed) {
            var x = 0
            placeables.forEachIndexed { i, p ->
                p.placeRelative(x, 0)
                x += widths.getOrElse(i) { 0 } + gapPx
            }
        }
    }
}

/**
 * A column whose last child takes whatever height is left of [minHeight] (at least its own),
 * like the classic Advanced card that runs down to the footer. Taller content simply grows.
 */
@Composable
internal fun FillLastColumn(minHeight: Int, gap: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SubcomposeLayout(modifier) { constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val probe = subcompose(Pass.Probe, content).map { it.measure(loose) }
        val final = subcompose(Pass.Final, content)
        val placeables = final.mapIndexed { i, m ->
            if (i < final.lastIndex) return@mapIndexed m.measure(loose)
            val used = probe.dropLast(1).sumOf { it.height } + gapPx * (probe.size - 1)
            val target = max(probe.getOrNull(i)?.height ?: 0, minHeight - used)
            m.measure(Constraints(maxWidth = width, minHeight = target, maxHeight = target))
        }
        val height = placeables.sumOf { it.height } + gapPx * (placeables.size - 1).coerceAtLeast(0)
        layout(width, max(height, constraints.minHeight)) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height + gapPx
            }
        }
    }
}

private enum class Pass { Probe, Final }
