package com.nurflugel.sisyphus.vector

import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.min

/**
 * Inserts extra XY samples along straight chords between subpaths so θ–ρ output does not rely on
 * polar-space interpolation across a gap (which would trace wide arcs). The physical shortest join
 * in the table plane is a straight line in Cartesian coordinates; we approximate it as a dense polyline.
 */
object GapBridger {

  const val DEFAULT_MAX_CARTESIAN_STEP = 0.012
  private const val MAX_BRIDGE_SEGMENTS = 8000

  fun mergeOrderedSubpathsWithBridges(
    ordered: List<List<Pair<Double, Double>>>,
    maxCartesianStep: Double = DEFAULT_MAX_CARTESIAN_STEP
  ): List<Pair<Double, Double>> {
    require(maxCartesianStep > 1e-9) { "maxCartesianStep must be positive" }
    val out = ArrayList<Pair<Double, Double>>()
    for (sub in ordered) {
      if (sub.isEmpty()) continue
      if (out.isNotEmpty()) {
        val a = out.last()
        val b = sub.first()
        out.addAll(straightLineBridge(a, b, maxCartesianStep))
      }
      out.addAll(sub)
    }
    return dedupeConsecutive(out, eps = 1e-12)
  }

  /**
   * Points strictly between [a] and [b] (excluding a, ending before b). Caller then appends vertices
   * starting at b.
   */
  fun straightLineBridge(
    a: Pair<Double, Double>,
    b: Pair<Double, Double>,
    maxCartesianStep: Double
  ): List<Pair<Double, Double>> {
    val dx = b.first - a.first
    val dy = b.second - a.second
    val dist = hypot(dx, dy)
    if (dist < 1e-12) return emptyList()

    var segments = ceil(dist / maxCartesianStep).toInt().coerceAtLeast(2)
    segments = min(MAX_BRIDGE_SEGMENTS, segments)

    if (segments <= 1) return emptyList()

    val out = ArrayList<Pair<Double, Double>>(segments - 1)
    for (k in 1 until segments) {
      val t = k.toDouble() / segments
      out.add(a.first + t * dx to a.second + t * dy)
    }
    return out
  }

  fun dedupeConsecutive(points: List<Pair<Double, Double>>, eps: Double): List<Pair<Double, Double>> {
    if (points.isEmpty()) return points
    val out = ArrayList<Pair<Double, Double>>(points.size)
    out.add(points[0])
    for (i in 1 until points.size) {
      val p = points[i]
      val q = out.last()
      if (hypot(p.first - q.first, p.second - q.second) > eps) {
        out.add(p)
      }
    }
    return out
  }
}
