package com.nurflugel.sisyphus.vector

/**
 * Minimal scanner for SVG path `d` attribute tokens (commands and signed numbers).
 */
internal class SvgPathScanner(private val d: String) {
  private var i = 0
  private val n = d.length

  fun hasMore(): Boolean {
    skipSeparators()
    return i < n
  }

  fun peekCommand(): Char {
    skipSeparators()
    return d[i]
  }

  fun readCommand(): Char {
    skipSeparators()
    if (i >= n) throw IllegalArgumentException("Unexpected end of SVG path")
    val c = d[i++]
    if (c.lowercaseChar() !in "mlhvcsqtaz") {
      throw IllegalArgumentException("Invalid SVG path command '$c' at position ${i - 1}")
    }
    return c
  }

  fun readNumber(): Double {
    skipSeparators()
    val start = i
    if (i < n && (d[i] == '+' || d[i] == '-')) i++
    while (i < n && d[i].isDigit()) i++
    if (i < n && d[i] == '.') {
      i++
      while (i < n && d[i].isDigit()) i++
    }
    if (i < n && (d[i] == 'e' || d[i] == 'E')) {
      i++
      if (i < n && (d[i] == '+' || d[i] == '-')) i++
      while (i < n && d[i].isDigit()) i++
    }
    if (start == i) throw IllegalArgumentException("Expected number at $i in SVG path")
    return d.substring(start, i).toDouble()
  }

  fun peekIsNumberStart(): Boolean {
    skipSeparators()
    if (i >= n) return false
    val c = d[i]
    return c.isDigit() || c == '.' || c == '-' || c == '+'
  }

  private fun skipSeparators() {
    while (i < n) {
      val c = d[i]
      if (c.isWhitespace() || c == ',') {
        i++
        continue
      }
      break
    }
  }
}
