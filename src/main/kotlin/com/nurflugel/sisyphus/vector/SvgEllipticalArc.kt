package com.nurflugel.sisyphus.vector

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sample an SVG elliptical arc (absolute endpoints) as a polyline.
 * Based on SVG 1.1 F.6 / F.6.5 (endpoint → center parametrization).
 */
internal object SvgEllipticalArc {

  fun sample(
    x1: Double,
    y1: Double,
    rx: Double,
    ry: Double,
    angleDeg: Double,
    largeArc: Boolean,
    sweep: Boolean,
    x2: Double,
    y2: Double,
    minSegments: Int = 8,
    maxSegmentDegrees: Double = 10.0
  ): List<Pair<Double, Double>> {
    if (rx == 0.0 && ry == 0.0) return listOf(x1 to y1, x2 to y2)
    if (x1 == x2 && y1 == y2) return listOf(x1 to y1)

    var rxr = abs(rx)
    var ryr = abs(ry)
    val phi = angleDeg * PI / 180.0
    val sinPhi = sin(phi)
    val cosPhi = cos(phi)

    val dx = (x1 - x2) / 2.0
    val dy = (y1 - y2) / 2.0
    val x1p = cosPhi * dx + sinPhi * dy
    val y1p = -sinPhi * dx + cosPhi * dy

    var lam = (x1p * x1p) / (rxr * rxr) + (y1p * y1p) / (ryr * ryr)
    if (lam > 1.0) {
      val s = sqrt(lam)
      rxr *= s
      ryr *= s
    }

    val rxSq = rxr * rxr
    val rySq = ryr * ryr
    val x1pSq = x1p * x1p
    val y1pSq = y1p * y1p

    var num = rxSq * rySq - rxSq * y1pSq - rySq * x1pSq
    val den = rxSq * y1pSq + rySq * x1pSq
    if (den < 1e-30) return listOf(x1 to y1, x2 to y2)
    num = max(0.0, num)
    val root = sqrt(num / den)
    val coefSign = if (largeArc != sweep) -1.0 else 1.0
    val coef = coefSign * root

    val cxp = coef * rxr * y1p / ryr
    val cyp = coef * -ryr * x1p / rxr

    val cx = cosPhi * cxp - sinPhi * cyp + (x1 + x2) / 2.0
    val cy = sinPhi * cxp + cosPhi * cyp + (y1 + y2) / 2.0

    val ux = (x1p - cxp) / rxr
    val uy = (y1p - cyp) / ryr
    val vx = (-x1p - cxp) / rxr
    val vy = (-y1p - cyp) / ryr

    var theta1 = atan2(uy, ux)
    var theta2 = atan2(vy, vx)

    var delta = theta2 - theta1
    if (!sweep && delta > 0) delta -= 2 * PI
    if (sweep && delta < 0) delta += 2 * PI

    val arcLenDegrees = abs(delta) * 180.0 / PI
    val steps = max(minSegments, ceil(arcLenDegrees / maxSegmentDegrees).roundToInt())

    val out = ArrayList<Pair<Double, Double>>(steps + 1)
    for (s in 0..steps) {
      val t = theta1 + delta * (s / steps.toDouble())
      val xt = rxr * cos(t)
      val yt = ryr * sin(t)
      val x = cosPhi * xt - sinPhi * yt + cx
      val y = sinPhi * xt + cosPhi * yt + cy
      out.add(x to y)
    }
    return out
  }
}
