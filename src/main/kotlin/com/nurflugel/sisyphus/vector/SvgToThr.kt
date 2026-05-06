package com.nurflugel.sisyphus.vector

import java.io.File

/**
 * Command-line entry: convert SVG path geometry to a Sisyphus `.thr` (theta–rho) file.
 *
 * Usage:
 * ```
 * SvgToThr <input.svg> <output.thr> [--steps N] [--no-comments] [--preserve-svg-order] [--bridge-step D]
 * ```
 *
 * Gradle:
 * ```
 * ./gradlew svgToThr --args='design.svg out.thr --steps 24'
 * ```
 */
object SvgToThr {

  @JvmStatic
  fun main(args: Array<String>) {
    val config = parseArgs(ArgsNormalizer.normalize(args))
    val (lines, stats) = SvgVectorImporter.svgToThrLines(
      config.input,
      stepsPerCurve = config.steps,
      includeComments = !config.noComments,
      preserveSvgSubpathOrder = config.preserveSvgOrder,
      maxCartesianBridgeStep = config.bridgeStep
    )
    config.output.writeText(lines.joinToString("\n") + "\n")
    println(
      "Wrote ${config.output.path}  (${stats.pathElementCount} <path> elements, " +
        "${stats.subpathCount} subpaths, ${stats.thrLineCount} θ–ρ lines; " +
        "travel Σ ≈ ${"%.5f".format(stats.travelBetweenStrokes)} " +
        "(doc-order ≈ ${"%.5f".format(stats.travelIfDocumentOrder)}) norm. XY)"
    )
  }

  private data class Config(
    val input: File,
    val output: File,
    val steps: Int,
    val noComments: Boolean,
    val preserveSvgOrder: Boolean,
    val bridgeStep: Double
  )

  /**
   * Gradle can split args at `=` (e.g. `--bridge-step=0.008`). Merge those into separate tokens.
   */
  private object ArgsNormalizer {
    fun normalize(args: Array<String>): Array<String> {
      val out = ArrayList<String>()
      for (a in args) {
        if (a.startsWith("--") && "=" in a && a !in setOf("--")) {
          val idx = a.indexOf('=')
          val key = a.substring(0, idx)
          val value = a.substring(idx + 1)
          if (value.isNotEmpty()) {
            out.add(key)
            out.add(value)
          } else {
            out.add(a)
          }
        } else {
          out.add(a)
        }
      }
      return out.toTypedArray()
    }
  }

  private fun parseArgs(args: Array<String>): Config {
    if (args.isEmpty()) {
      printUsageAndExit()
    }
    val positional = mutableListOf<String>()
    var steps = 16
    var noComments = false
    var preserveSvgOrder = false
    var bridgeStep = GapBridger.DEFAULT_MAX_CARTESIAN_STEP
    var i = 0
    while (i < args.size) {
      when (args[i]) {
        "--steps" -> {
          require(i + 1 < args.size) { "--steps needs a value" }
          steps = args[i + 1].toIntOrNull() ?: error("Invalid --steps: ${args[i + 1]}")
          require(steps in 4..256) { "--steps must be between 4 and 256" }
          i += 2
        }
        "--bridge-step" -> {
          require(i + 1 < args.size) { "--bridge-step needs a value" }
          bridgeStep = args[i + 1].toDoubleOrNull() ?: error("Invalid --bridge-step: ${args[i + 1]}")
          require(bridgeStep in 1e-4..0.5) { "--bridge-step must be between 1e-4 and 0.5" }
          i += 2
        }
        "--no-comments" -> {
          noComments = true
          i++
        }
        "--preserve-svg-order" -> {
          preserveSvgOrder = true
          i++
        }
        "--help", "-h" -> printUsageAndExit()
        else -> {
          if (args[i].startsWith("-")) {
            System.err.println("Unknown flag: ${args[i]}")
            printUsageAndExit()
          }
          positional.add(args[i])
          i++
        }
      }
    }
    if (positional.size < 2) printUsageAndExit()
    val input = File(positional[0])
    require(input.isFile) { "Input SVG not found: ${input.path}" }
    return Config(
      input = input,
      output = File(positional[1]),
      steps = steps,
      noComments = noComments,
      preserveSvgOrder = preserveSvgOrder,
      bridgeStep = bridgeStep
    )
  }

  private fun printUsageAndExit(): Nothing {
    System.err.println(
      """
      SvgToThr — SVG path → Sisyphus .thr (theta–rho)

      Usage:
        SvgToThr <input.svg> <output.thr> [options]

      Options:
        --steps N             Bezier / arc sampling density (default 16, range 4–256)
        --bridge-step D       Max distance between XY samples along chord joins in normalized
                              disk coords (default ${GapBridger.DEFAULT_MAX_CARTESIAN_STEP}; smaller = denser)
        --preserve-svg-order  Do not reorder strokes for shorter travel (keeps SVG order/direction)
        --no-comments         Omit // header comments from the .thr file

      Example:
        ./gradlew svgToThr --args='my.svg tracks4/my.thr --steps 32 --bridge-step=0.008'
      """.trimIndent()
    )
    kotlin.system.exitProcess(1)
  }
}
