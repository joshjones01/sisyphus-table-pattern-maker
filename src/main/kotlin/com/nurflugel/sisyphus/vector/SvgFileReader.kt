package com.nurflugel.sisyphus.vector

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Loads all SVG `<path d="...">` descriptors from an SVG document. */
object SvgFileReader {

  data class SvgPaths(
    val pathData: List<String>,
    /** `viewBox` minX, minY, width, height when present. */
    val viewBox: DoubleArray?
  )

  fun readPaths(svgFile: File): SvgPaths {
    val factory = DocumentBuilderFactory.newInstance()
    factory.isNamespaceAware = true
    val doc = factory.newDocumentBuilder().parse(svgFile)
    val paths = mutableListOf<String>()
    walk(doc.documentElement, paths)
    val root = doc.documentElement as? Element
    val vb = root?.getAttribute("viewBox")?.takeIf { it.isNotBlank() }?.let { parseViewBox(it) }
    return SvgPaths(paths, vb)
  }

  private fun parseViewBox(s: String): DoubleArray? {
    val parts = s.trim().split(Regex("[,\\s]+")).filter { it.isNotBlank() }
    if (parts.size != 4) return null
    return try {
      doubleArrayOf(
        parts[0].toDouble(),
        parts[1].toDouble(),
        parts[2].toDouble(),
        parts[3].toDouble()
      )
    } catch (_: NumberFormatException) {
      null
    }
  }

  private fun walk(node: Node?, acc: MutableList<String>) {
    if (node == null || node.nodeType != Node.ELEMENT_NODE) return
    val el = node as Element
    val tag = el.localName ?: el.tagName
    if (tag.equals("path", ignoreCase = true)) {
      val d = el.getAttribute("d") ?: ""
      if (d.isNotBlank()) acc.add(d)
    }
    val children = el.childNodes
    for (i in 0 until children.length) {
      walk(children.item(i), acc)
    }
  }
}
