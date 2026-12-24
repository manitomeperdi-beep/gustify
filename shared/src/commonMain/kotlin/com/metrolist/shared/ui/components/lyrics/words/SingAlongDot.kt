/**
 * Gustify, based on Metrolist (C) 2026
 * Licensed under GPL-3.0
 */

package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val MAX_HOP_MS = 420L

/** Where and when the dot lands on a sung word. */
internal class SingAlongBeat(
    val startMs: Long,
    val endMs: Long,
    val x: Float,
    val top: Float,
)

internal fun singAlongBeats(
    clusters: List<VisualCluster>,
    statics: ClusterStatics,
    syllables: List<AlignedSyllable>,
): List<SingAlongBeat> =
    clusters.indices
        .filter { clusters[it].syllableIndex in syllables.indices }
        .groupBy { clusters[it].syllableIndex }
        .map { (syllableIndex, indices) ->
            val syllable = syllables[syllableIndex].syllable
            // A syllable split across two rows is sung from its first row.
            val firstRow = indices.filter { statics.baseY[it] == statics.baseY[indices.first()] }
            SingAlongBeat(
                startMs = (syllable.startTime * 1000).toLong(),
                endMs = (syllable.endTime * 1000).toLong(),
                x = (firstRow.minOf { statics.baseX[it] } + firstRow.maxOf { statics.baseX[it] + clusters[it].width }) / 2f,
                top = statics.baseY[firstRow.first()],
            )
        }.sortedBy { it.startMs }

/** Draws the dot that hops onto each word as it has to be sung. */
internal fun DrawScope.drawSingAlongDot(
    beats: List<SingAlongBeat>,
    positionMs: Long,
    color: Color,
    paddingPx: Float,
) {
    val last = beats.lastOrNull() ?: return
    val current = beats.indexOfLast { it.startMs <= positionMs }
    val next = beats.getOrNull(current + 1)
    val from = beats[current.coerceAtLeast(0)]
    var x = from.x
    var top = from.top
    var hop = 0f
    var alpha = 1f
    if (next == null) {
        alpha = 1f - ((positionMs - last.endMs) / 300f).coerceIn(0f, 1f)
    } else {
        val gap = if (current < 0) MAX_HOP_MS else next.startMs - from.startMs
        val hopMs = gap.coerceIn(1L, MAX_HOP_MS)
        val progress = (1f - (next.startMs - positionMs) / hopMs.toFloat()).coerceIn(0f, 1f)
        if (current < 0) alpha = progress
        x += (next.x - x) * progress
        top += (next.top - top) * progress
        hop = sin(progress * PI.toFloat()) * 8.dp.toPx()
    }
    if (alpha <= 0f) return
    drawCircle(
        color = color.copy(alpha = color.alpha * alpha),
        radius = 3.5.dp.toPx(),
        center = Offset(x + paddingPx, top + paddingPx - hop),
    )
}
