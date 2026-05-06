package com.nurflugel.sisyphus.vector

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Normalizes flattened Cartesian polylines (SVG user space) to a unit disk and converts to theta–rho pairs with
 * continuous theta across each subpath.
 */
object ThetaRhoExporter {

  data class Normalization(val cx: Double, val cy: Double, val scale: Double)

  fun computeNormalization(points: List<Pair<Double, Double>>): Normalization {
    require(points.isNotEmpty()) { "No path points" }
    var minX = Double.POSITIVE_INFINITY
    var maxX = Double.NEGATIVE_INFINITY
    var minY = Double.POSITIVE_INFINITY
    var maxY = Double.NEGATIVE_INFINITY
    for ((x, y) in points) {
      minX = min(minX, x)
      maxX = max(maxX, x)
      minY = min(minY, y)
      maxY = max(maxY, y)
    }
    val mx = (minX + maxX) / 2.0
    val my = (minY + maxY) / 2.0
    var maxDist = 0.0
    for ((x, y) in points) {
      maxDist = max(maxDist, hypot(x - mx, y - my))
    }
    require(maxDist > 1e-12) { "Degenerate path (no extent)" }
    return Normalization(mx, my, 1.0 / maxDist)
  }

  fun applyNormalization(
    points: List<Pair<Double, Double>>,
    n: Normalization
  ): List<Pair<Double, Double>> =
    points.map { (x, y) ->
      (x - n.cx) * n.scale to (y - n.cy) * n.scale
    }

  /** Converts one XY polyline (already in unit disk) to unwrapped θ–ρ. Rho clamped to [0,1]. */
  fun xyToThetaRhoUnwrapped(xy: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
    if (xy.isEmpty()) return emptyList()
    val result = ArrayList<Pair<Double, Double>>(xy.size)
    val (x0, y0) = xy[0]
    val r0 = hypot(x0, y0)
    var prevRaw = kotlin.math.atan2(y0, x0)
    var thetaAcc = prevRaw
    if (r0 < 1e-10) {
      result.add(thetaAcc to 0.0)
    } else {
      result.add(thetaAcc to min(1.0, r0))
    }
    for (i in 1 until xy.size) {
      val (x, y) = xy[i]
      val rho = hypot(x, y)
      if (rho < 1e-10) {
        result.add(thetaAcc to 0.0)
        continue
      }
      val th = kotlin.math.atan2(y, x)
      var d = th - prevRaw
      while (d > PI) d -= 2 * PI
      while (d < -PI) d += 2 * PI
      thetaAcc += d
      prevRaw = th
      result.add(thetaAcc to min(1.0, max(0.0, rho)))
    }
    return result
  }

  fun formatLine(theta: Double, rho: Double): String {
    val r = min(1.0, max(0.0, rho))
    return "${theta}  ${r.formatRho()}"
  }

  private fun Double.formatRho(): String {
    val s = "%.6f".format(this).trimEnd('0').trimEnd('.')
    return if (s.isEmpty()) "0" else s
  }
}
