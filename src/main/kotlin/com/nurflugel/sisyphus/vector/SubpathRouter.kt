package com.nurflugel.sisyphus.vector

import kotlin.math.hypot

/**
 * Reorders disconnected SVG subpaths (and may reverse each) to shorten travel between stroke ends.
 * This reduces long "jumps" across the table when the next stroke is geometrically nearby but listed
 * far away in the file.
 */
object SubpathRouter {

  fun distance(a: Pair<Double, Double>, b: Pair<Double, Double>): Double =
    hypot(a.first - b.first, a.second - b.second)

  /**
   * @param preserveDocumentOrder if true, keep original SVG subpath order (and direction) unchanged.
   */
  fun orderForMinimalTravel(
    subpaths: List<List<Pair<Double, Double>>>,
    preserveDocumentOrder: Boolean
  ): List<List<Pair<Double, Double>>> {
    val paths = subpaths.filter { it.isNotEmpty() }
    if (paths.isEmpty()) return emptyList()
    if (preserveDocumentOrder || paths.size == 1) return paths

    var bestOrder: List<List<Pair<Double, Double>>>? = null
    var bestCost = Double.POSITIVE_INFINITY

    for (startIdx in paths.indices) {
      for (revFirst in listOf(false, true)) {
        val trial = greedyFromSeed(paths, startIdx, revFirst)
        val c = connectionCost(trial)
        if (c < bestCost) {
          bestCost = c
          bestOrder = trial
        }
      }
    }
    return bestOrder!!
  }

  /** Sum of Euclidean gaps between consecutive subpaths (end of one → start of next). */
  fun connectionCost(ordered: List<List<Pair<Double, Double>>>): Double {
    if (ordered.size <= 1) return 0.0
    var sum = 0.0
    for (i in 0 until ordered.size - 1) {
      sum += distance(ordered[i].last(), ordered[i + 1].first())
    }
    return sum
  }

  private fun greedyFromSeed(
    paths: List<List<Pair<Double, Double>>>,
    seedIndex: Int,
    reverseSeed: Boolean
  ): List<List<Pair<Double, Double>>> {
    val remaining = paths.toMutableList()
    val ordered = mutableListOf<List<Pair<Double, Double>>>()
    val seed = remaining.removeAt(seedIndex)
    val oriented = orient(seed, reverseSeed)
    ordered.add(oriented)
    var end = oriented.last()

    while (remaining.isNotEmpty()) {
      var bestIdx = 0
      var bestRev = false
      var bestDist = Double.POSITIVE_INFINITY
      for (i in remaining.indices) {
        val p = remaining[i]
        val dForward = distance(end, p.first())
        val dBack = distance(end, p.last())
        if (dForward < bestDist) {
          bestDist = dForward
          bestIdx = i
          bestRev = false
        }
        if (dBack < bestDist) {
          bestDist = dBack
          bestIdx = i
          bestRev = true
        }
      }
      val next = remaining.removeAt(bestIdx)
      ordered.add(orient(next, bestRev))
      end = ordered.last().last()
    }
    return ordered
  }

  private fun orient(path: List<Pair<Double, Double>>, reverse: Boolean): List<Pair<Double, Double>> =
    if (reverse) path.asReversed() else path
}
