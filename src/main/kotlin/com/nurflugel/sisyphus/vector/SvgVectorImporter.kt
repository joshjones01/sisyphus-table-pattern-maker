package com.nurflugel.sisyphus.vector

import java.io.File

/**
 * End-to-end: read an SVG file, flatten all `<path>` elements, fit geometry to ρ≤1, emit `.thr` text lines.
 *
 * **Path joins:** Independent SVG subpaths are merged into one θ–ρ polyline by:
 * 1. Optionally **reordering** strokes (with optional reversal) to minimize total travel between endpoints.
 * 2. Inserting **Cartesian straight-line bridges** between stroke ends so short gaps are crossed with
 *    short chords instead of appearing as huge θ sweeps in polar coordinates.
 */
object SvgVectorImporter {

  data class ImportStats(
    val pathElementCount: Int,
    val subpathCount: Int,
    val thrLineCount: Int,
    /** Sum of endpoint gaps in normalized (unit-disk) space after routing. */
    val travelBetweenStrokes: Double,
    /** Same metric if subpaths stayed in SVG document order (for comparison). */
    val travelIfDocumentOrder: Double
  )

  fun svgToThrLines(
    svgFile: File,
    stepsPerCurve: Int = 16,
    includeComments: Boolean = true,
    preserveSvgSubpathOrder: Boolean = false,
    maxCartesianBridgeStep: Double = GapBridger.DEFAULT_MAX_CARTESIAN_STEP
  ): Pair<List<String>, ImportStats> {
    val read = SvgFileReader.readPaths(svgFile)
    require(read.pathData.isNotEmpty()) { "No <path> elements with a non-empty d attribute in ${svgFile.path}" }

    val allSubpaths = mutableListOf<List<Pair<Double, Double>>>()
    for (d in read.pathData) {
      allSubpaths.addAll(SvgPathFlattener.flatten(d, stepsPerCurve))
    }
    require(allSubpaths.isNotEmpty()) { "No drawable geometry after flattening paths" }

    val globalPoints = allSubpaths.flatten()
    val norm = ThetaRhoExporter.computeNormalization(globalPoints)

    val normalizedDocOrder = allSubpaths.map { ThetaRhoExporter.applyNormalization(it, norm) }
    val travelIfDocumentOrder = SubpathRouter.connectionCost(normalizedDocOrder)

    val ordered =
      SubpathRouter.orderForMinimalTravel(normalizedDocOrder, preserveSvgSubpathOrder)
    val travelBetweenStrokes = SubpathRouter.connectionCost(ordered)

    val mergedXy = GapBridger.mergeOrderedSubpathsWithBridges(ordered, maxCartesianBridgeStep)
    val polar = ThetaRhoExporter.xyToThetaRhoUnwrapped(mergedXy)

    val lines = mutableListOf<String>()
    if (includeComments) {
      lines.add("// Converted from ${svgFile.name}")
      read.viewBox?.let { vb ->
        lines.add("// viewBox=${vb.joinToString(" ")}")
      }
      val mode = if (preserveSvgSubpathOrder) "document order" else "greedy min travel (multi-seed)"
      lines.add(
        "// routing: $mode; Σ endpoint gaps (norm. XY) ≈ ${"%.5f".format(travelBetweenStrokes)} " +
          "(doc-order ≈ ${"%.5f".format(travelIfDocumentOrder)})"
      )
      lines.add(
        "// joins: straight chords in XY, max step=$maxCartesianBridgeStep → fewer long polar arcs"
      )
    }

    for ((th, rho) in polar) {
      lines.add(ThetaRhoExporter.formatLine(th, rho))
    }

    val stats = ImportStats(
      pathElementCount = read.pathData.size,
      subpathCount = allSubpaths.size,
      thrLineCount = polar.size,
      travelBetweenStrokes = travelBetweenStrokes,
      travelIfDocumentOrder = travelIfDocumentOrder
    )
    return lines to stats
  }
}
