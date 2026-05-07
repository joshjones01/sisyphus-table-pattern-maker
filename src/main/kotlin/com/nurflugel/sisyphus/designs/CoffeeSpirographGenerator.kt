package com.nurflugel.sisyphus.designs

import com.nurflugel.sisyphus.gui.GuiUtils.Companion.tracksDir
import com.nurflugel.sisyphus.vector.GapBridger
import com.nurflugel.sisyphus.vector.ThetaRhoExporter
import org.apache.commons.io.FileUtils
import java.io.File
import java.nio.charset.StandardCharsets
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Generates a classic **spirograph** (hypotrochoid) and weaves in **coffee**:
 * a parametric **coffee bean** at the center and three **steam** wisps rising above.
 *
 * Run: `./gradlew coffeeSpirograph`  
 * Output: `tracks4/coffee_spirograph.thr`
 */
object CoffeeSpirographGenerator {

  private const val TRACK_NAME = "coffee_spirograph.thr"

  @JvmStatic
  fun main(args: Array<String>) {
    val subpaths = buildSubpaths()
    val flat = subpaths.flatten()
    val norm = ThetaRhoExporter.computeNormalization(flat)
    val normalized = subpaths.map { ThetaRhoExporter.applyNormalization(it, norm) }
    val mergedXy = GapBridger.mergeOrderedSubpathsWithBridges(
      normalized,
      maxCartesianStep = 0.012
    )
    val polar = ThetaRhoExporter.xyToThetaRhoUnwrapped(mergedXy)

    val lines = ArrayList<String>(polar.size + 8)
    lines.add("// Spirograph hypotrochoid + coffee bean + steam wisps")
    lines.add("// θ radians, ρ on unit disk")
    for ((th, rho) in polar) {
      lines.add(ThetaRhoExporter.formatLine(th, rho))
    }

    FileUtils.forceMkdir(File(tracksDir))
    val out = File("$tracksDir/$TRACK_NAME")
    FileUtils.writeLines(out, StandardCharsets.UTF_8.name(), lines)

    println("Wrote ${out.absolutePath}  (${lines.size} lines)")
  }

  private fun buildSubpaths(): List<List<Pair<Double, Double>>> {
    val R = 8.0
    val r = 3.0
    val d = 2.55
    val hypo = hypotrochoid(R, r, d)
    val bean = coffeeBeanCurve(a = 1.05, b = 1.52, samples = 176)
    val steamYs = 4.2
    val steam1 = steamWisp(xCenter = -1.35, yBase = steamYs, height = 2.9, segments = 55)
    val steam2 = steamWisp(xCenter = 0.0, yBase = steamYs + 0.15, height = 3.35, segments = 62)
    val steam3 = steamWisp(xCenter = 1.35, yBase = steamYs, height = 2.9, segments = 55)
    return listOf(hypo, bean, steam1, steam2, steam3)
  }

  /** Hypotrochoid: small circle r rolls inside R; pen at distance d from small wheel's center. */
  private fun hypotrochoid(R: Double, r: Double, d: Double): List<Pair<Double, Double>> {
    val num = kotlin.math.abs((R - r).roundToInt()).coerceAtLeast(1)
    val den = r.roundToInt().coerceAtLeast(1)
    val g = gcdi(num, den)
    val period = 2.0 * PI * r / g
    val samples = 7200
    val out = ArrayList<Pair<Double, Double>>(samples)
    var prev: Pair<Double, Double>? = null
    for (k in 0 until samples) {
      val t = period * k / samples
      val xr = (R - r) * cos(t) + d * cos((R - r) / r * t)
      val yr = (R - r) * sin(t) - d * sin((R - r) / r * t)
      val p = xr to yr
      if (prev == null || hypot(p.first - prev.first, p.second - prev.second) > 1e-9) {
        out.add(p)
      }
      prev = p
    }
    if (out.size > 2) {
      val a = out.first()
      val z = out.last()
      if (hypot(a.first - z.first, a.second - z.second) < 1e-4) {
        out.removeAt(out.size - 1)
      }
    }
    return out
  }

  private fun gcdi(a: Int, b: Int): Int {
    var x = kotlin.math.abs(a)
    var y = kotlin.math.abs(b)
    while (y != 0) {
      val t = x % y
      x = y
      y = t
    }
    return x
  }

  /** Closed coffee-bean silhouette (parametric pinch). */
  private fun coffeeBeanCurve(a: Double, b: Double, samples: Int): List<Pair<Double, Double>> {
    val out = ArrayList<Pair<Double, Double>>(samples)
    for (i in 0 until samples) {
      val t = 2 * PI * i / samples
      val x = a * cos(t) * (1 + 0.45 * cos(2 * t))
      val y = b * sin(t)
      out.add(x to y)
    }
    return out
  }

  /** Rising steam wisp; `segments` = number of Euler steps (segments+1 points). */
  private fun steamWisp(
    xCenter: Double,
    yBase: Double,
    height: Double,
    segments: Int
  ): List<Pair<Double, Double>> {
    val out = ArrayList<Pair<Double, Double>>(segments + 1)
    for (i in 0..segments) {
      val u = i.toDouble() / segments
      val wobble =
        0.11 * sin(2.4 * PI * u) * sin(4.1 * PI * u) + 0.05 * sin(9 * PI * u)
      val x = xCenter + wobble
      val y = yBase + height * (1 - (1 - u) * (1 - u))
      out.add(x to y)
    }
    return out
  }
}
