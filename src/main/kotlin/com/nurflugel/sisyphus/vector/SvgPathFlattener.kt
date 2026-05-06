package com.nurflugel.sisyphus.vector

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Flattens SVG path `d` strings into polylines (user units). Each inner list is one subpath.
 */
object SvgPathFlattener {

  fun flatten(
    d: String,
    stepsPerCurve: Int = 16
  ): List<List<Pair<Double, Double>>> {
    val normalized = d.replace("\n", " ").replace("\r", "").trim()
    if (normalized.isEmpty()) return emptyList()

    val scanner = SvgPathScanner(normalized)
    var cx = 0.0
    var cy = 0.0
    var subStartX = 0.0
    var subStartY = 0.0
    var lastC2x = cx
    var lastC2y = cy
    /// Last quadratic control point (absolute), for smooth T.
    var lastQ1x = cx
    var lastQ1y = cy
    var lastCmd = ' '

    val subpaths = mutableListOf<MutableList<Pair<Double, Double>>>()
    var current = mutableListOf<Pair<Double, Double>>()

    fun moveTo(mx: Double, my: Double) {
      if (current.isNotEmpty()) {
        subpaths.add(current)
        current = mutableListOf()
      }
      cx = mx
      cy = my
      subStartX = cx
      subStartY = cy
      current.add(cx to cy)
    }

    fun lineTo(lx: Double, ly: Double) {
      if (current.isEmpty()) moveTo(cx, cy)
      if (abs(lx - cx) < 1e-15 && abs(ly - cy) < 1e-15) return
      cx = lx
      cy = ly
      current.add(cx to cy)
    }

    fun appendPoints(pts: List<Pair<Double, Double>>) {
      if (pts.isEmpty()) return
      if (current.isEmpty()) {
        val p0 = pts.first()
        moveTo(p0.first, p0.second)
        for (i in 1 until pts.size) {
          lineTo(pts[i].first, pts[i].second)
        }
        return
      }
      for (p in pts) {
        lineTo(p.first, p.second)
      }
    }

    fun cubicSteps(ax: Double, ay: Double, bx: Double, by: Double, cx_: Double, cy_: Double, dx: Double, dy: Double): Int {
      val est = hypot(ax - bx, ay - by) + hypot(bx - cx_, by - cy_) + hypot(cx_ - dx, cy_ - dy)
      return maxOf(4, minOf(128, (stepsPerCurve * est / 3.0).roundToInt()))
    }

    fun quadSteps(ax: Double, ay: Double, bx: Double, by: Double, cx: Double, cy: Double): Int {
      val est = hypot(ax - bx, ay - by) + hypot(bx - cx, by - cy)
      return maxOf(4, minOf(128, (stepsPerCurve * est / 2.0).roundToInt()))
    }

    fun sampleCubic(x0: Double, y0: Double, x1: Double, y1: Double, x2: Double, y2: Double, x3: Double, y3: Double, steps: Int): List<Pair<Double, Double>> {
      val out = ArrayList<Pair<Double, Double>>(steps)
      for (i in 1..steps) {
        val t = i / steps.toDouble()
        val u = 1 - t
        val x =
          u.pow(3) * x0 + 3 * u.pow(2) * t * x1 + 3 * u * t.pow(2) * x2 + t.pow(3) * x3
        val y =
          u.pow(3) * y0 + 3 * u.pow(2) * t * y1 + 3 * u * t.pow(2) * y2 + t.pow(3) * y3
        out.add(x to y)
      }
      return out
    }

    fun sampleQuad(x0: Double, y0: Double, x1: Double, y1: Double, x2: Double, y2: Double, steps: Int): List<Pair<Double, Double>> {
      val out = ArrayList<Pair<Double, Double>>(steps)
      for (i in 1..steps) {
        val t = i / steps.toDouble()
        val u = 1 - t
        val x = u * u * x0 + 2 * u * t * x1 + t * t * x2
        val y = u * u * y0 + 2 * u * t * y1 + t * t * y2
        out.add(x to y)
      }
      return out
    }

    while (scanner.hasMore()) {
      val canImplicit =
        scanner.peekIsNumberStart() && lastCmd != ' ' && lastCmd.lowercaseChar() != 'z'
      val cmdRaw = if (canImplicit) lastCmd else scanner.readCommand()
      val cmd = cmdRaw.lowercaseChar()
      val relative = cmdRaw.isLowerCase()

      when (cmd) {
        'm' -> {
          var fx = scanner.readNumber()
          var fy = scanner.readNumber()
          if (relative) {
            fx += cx
            fy += cy
          }
          moveTo(fx, fy)
          while (scanner.peekIsNumberStart()) {
            var lx = scanner.readNumber()
            var ly = scanner.readNumber()
            if (relative) {
              lx += cx
              ly += cy
            }
            lineTo(lx, ly)
          }
          lastC2x = cx
          lastC2y = cy
          lastQ1x = cx
          lastQ1y = cy
          lastCmd = if (relative) 'l' else 'L'
        }
        'l' -> {
          do {
            var lx = scanner.readNumber()
            var ly = scanner.readNumber()
            if (relative) {
              lx += cx
              ly += cy
            }
            lineTo(lx, ly)
            lastC2x = cx
            lastC2y = cy
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        'h' -> {
          do {
            var lx = scanner.readNumber()
            if (relative) lx += cx
            lineTo(lx, cy)
            lastC2x = cx
            lastC2y = cy
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        'v' -> {
          do {
            var ly = scanner.readNumber()
            if (relative) ly += cy
            lineTo(cx, ly)
            lastC2x = cx
            lastC2y = cy
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        'c' -> {
          do {
            val x0 = cx
            val y0 = cy
            var x1 = scanner.readNumber()
            var y1 = scanner.readNumber()
            var x2 = scanner.readNumber()
            var y2 = scanner.readNumber()
            var x3 = scanner.readNumber()
            var y3 = scanner.readNumber()
            if (relative) {
              x1 += cx
              y1 += cy
              x2 += cx
              y2 += cy
              x3 += cx
              y3 += cy
            }
            val st = cubicSteps(x0, y0, x1, y1, x2, y2, x3, y3)
            appendPoints(sampleCubic(x0, y0, x1, y1, x2, y2, x3, y3, st))
            cx = x3
            cy = y3
            lastC2x = x2
            lastC2y = y2
            lastQ1x = cx
            lastQ1y = cy
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        's' -> {
          do {
            val x0 = cx
            val y0 = cy
            var x1 = 2 * cx - lastC2x
            var y1 = 2 * cy - lastC2y
            val prev = lastCmd.lowercaseChar()
            if (prev != 'c' && prev != 's') {
              x1 = cx
              y1 = cy
            }
            var x2 = scanner.readNumber()
            var y2 = scanner.readNumber()
            var x3 = scanner.readNumber()
            var y3 = scanner.readNumber()
            if (relative) {
              x2 += cx
              y2 += cy
              x3 += cx
              y3 += cy
            }
            val st = cubicSteps(x0, y0, x1, y1, x2, y2, x3, y3)
            appendPoints(sampleCubic(x0, y0, x1, y1, x2, y2, x3, y3, st))
            cx = x3
            cy = y3
            lastC2x = x2
            lastC2y = y2
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        'q' -> {
          do {
            val x0 = cx
            val y0 = cy
            var qx = scanner.readNumber()
            var qy = scanner.readNumber()
            var x2 = scanner.readNumber()
            var y2 = scanner.readNumber()
            if (relative) {
              qx += cx
              qy += cy
              x2 += cx
              y2 += cy
            }
            val st = quadSteps(x0, y0, qx, qy, x2, y2)
            appendPoints(sampleQuad(x0, y0, qx, qy, x2, y2, st))
            cx = x2
            cy = y2
            lastQ1x = qx
            lastQ1y = qy
            lastC2x = cx
            lastC2y = cy
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        't' -> {
          do {
            val x0 = cx
            val y0 = cy
            var qx = 2 * cx - lastQ1x
            var qy = 2 * cy - lastQ1y
            val prev = lastCmd.lowercaseChar()
            if (prev != 'q' && prev != 't') {
              qx = cx
              qy = cy
            }
            var x2 = scanner.readNumber()
            var y2 = scanner.readNumber()
            if (relative) {
              x2 += cx
              y2 += cy
            }
            val st = quadSteps(x0, y0, qx, qy, x2, y2)
            appendPoints(sampleQuad(x0, y0, qx, qy, x2, y2, st))
            lastQ1x = qx
            lastQ1y = qy
            cx = x2
            cy = y2
            lastC2x = cx
            lastC2y = cy
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        'a' -> {
          do {
            val x0 = cx
            val y0 = cy
            val rx = scanner.readNumber()
            val ry = scanner.readNumber()
            val rot = scanner.readNumber()
            val largeArc = scanner.readNumber() != 0.0
            val sweep = scanner.readNumber() != 0.0
            var x2 = scanner.readNumber()
            var y2 = scanner.readNumber()
            if (relative) {
              x2 += cx
              y2 += cy
            }
            val pts = SvgEllipticalArc.sample(x0, y0, rx, ry, rot, largeArc, sweep, x2, y2, minSegments = 8)
            appendPoints(pts)
            cx = x2
            cy = y2
            lastC2x = cx
            lastC2y = cy
            lastQ1x = cx
            lastQ1y = cy
          } while (scanner.peekIsNumberStart())
          lastCmd = cmdRaw
        }
        'z' -> {
          if (current.isNotEmpty()) {
            if (abs(cx - subStartX) > 1e-12 || abs(cy - subStartY) > 1e-12) {
              lineTo(subStartX, subStartY)
            }
          }
          cx = subStartX
          cy = subStartY
          lastC2x = cx
          lastC2y = cy
          lastQ1x = cx
          lastQ1y = cy
          lastCmd = cmdRaw
        }
        else -> throw IllegalArgumentException("Unsupported SVG path command: $cmdRaw")
      }
    }

    if (current.isNotEmpty()) {
      subpaths.add(current)
    }
    return subpaths.filter { it.isNotEmpty() }
  }
}
