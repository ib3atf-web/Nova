package com.example.file_analysis

sealed interface ProseMathSegment {
    data class PlainProse(val text: String) : ProseMathSegment
    data class BlockFormula(val rawLatex: String, val formatted: String) : ProseMathSegment
}

object LatexMathFormatter {

    private val BLOCK_DOLLAR_REGEX = Regex("\\$\\$([\\s\\S]+?)\\$\\$")
    private val BLOCK_BRACKET_REGEX = Regex("\\\\\\[([\\s\\S]+?)\\\\\\]")
    private val INLINE_PAREN_REGEX = Regex("\\\\\\((.+?)\\\\\\)")
    private val INLINE_DOLLAR_REGEX = Regex("(?<!\\$)\\$(?!\\s)([^$\\n]{1,120}?)(?<!\\s)\\$(?!\\$)")

    private val SYMBOL_REPLACEMENTS: List<Pair<String, String>> = listOf(
        "\\Rightarrow" to "⇒",
        "\\rightarrow" to "→",
        "\\Leftarrow" to "⇐",
        "\\leftarrow" to "←",
        "\\leftrightarrow" to "↔",
        "\\to" to "→",
        "\\times" to "×",
        "\\cdot" to "·",
        "\\div" to "÷",
        "\\pm" to "±",
        "\\mp" to "∓",
        "\\leq" to "≤",
        "\\le" to "≤",
        "\\geq" to "≥",
        "\\ge" to "≥",
        "\\neq" to "≠",
        "\\ne" to "≠",
        "\\approx" to "≈",
        "\\equiv" to "≡",
        "\\infty" to "∞",
        "\\sum" to "∑",
        "\\prod" to "∏",
        "\\int" to "∫",
        "\\partial" to "∂",
        "\\nabla" to "∇",
        "\\forall" to "∀",
        "\\exists" to "∃",
        "\\in" to "∈",
        "\\notin" to "∉",
        "\\subset" to "⊂",
        "\\subseteq" to "⊆",
        "\\cup" to "∪",
        "\\cap" to "∩",
        "\\deg" to "°",
        "\\alpha" to "α",
        "\\beta" to "β",
        "\\gamma" to "γ",
        "\\delta" to "δ",
        "\\Delta" to "Δ",
        "\\epsilon" to "ε",
        "\\theta" to "θ",
        "\\Theta" to "Θ",
        "\\lambda" to "λ",
        "\\mu" to "μ",
        "\\pi" to "π",
        "\\Pi" to "Π",
        "\\sigma" to "σ",
        "\\Sigma" to "∑",
        "\\phi" to "φ",
        "\\omega" to "ω",
        "\\Omega" to "Ω",
        "\\left" to "",
        "\\right" to ""
    )

    private val SUPERSCRIPTS = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ'
    )

    private val SUBSCRIPTS = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'i' to 'ᵢ', 'j' to 'ⱼ', 'n' to 'ₙ', 'x' to 'ₓ'
    )

    fun splitBlockFormulas(prose: String): List<ProseMathSegment> {
        if (prose.isBlank()) return emptyList()
        val combinedRegex = Regex("\\$\\$([\\s\\S]+?)\\$\\$|\\\\\\[([\\s\\S]+?)\\\\\\]")
        val matches = combinedRegex.findAll(prose).toList()
        if (matches.isEmpty()) return listOf(ProseMathSegment.PlainProse(prose))

        val out = mutableListOf<ProseMathSegment>()
        var cursor = 0
        for (match in matches) {
            if (match.range.first > cursor) {
                val before = prose.substring(cursor, match.range.first)
                if (before.isNotBlank()) {
                    out += ProseMathSegment.PlainProse(before)
                }
            }
            val rawLatex = (match.groupValues[1].ifBlank { match.groupValues[2] }).trim()
            if (rawLatex.isNotBlank()) {
                out += ProseMathSegment.BlockFormula(
                    rawLatex = rawLatex,
                    formatted = formatExpression(rawLatex)
                )
            }
            cursor = match.range.last + 1
        }
        if (cursor < prose.length) {
            val tail = prose.substring(cursor)
            if (tail.isNotBlank()) {
                out += ProseMathSegment.PlainProse(tail)
            }
        }
        return out
    }

    fun formatInlineMath(text: String): String {
        if (!text.contains('$') && !text.contains('\\')) return text
        var res = INLINE_PAREN_REGEX.replace(text) { m ->
            formatExpression(m.groupValues[1])
        }
        res = INLINE_DOLLAR_REGEX.replace(res) { m ->
            val inner = m.groupValues[1]
            // Avoid accidentally altering currency like "$10 and $20"
            val looksCurrencyOnly = inner.matches(Regex("^[\\d,.]+$"))
            if (looksCurrencyOnly) m.value else formatExpression(inner)
        }
        return res
    }

    fun formatExpression(raw: String): String {
        var expr = raw.trim()

        // Convert \frac{a}{b} (iteratively for simple nested braces)
        val fracRegex = Regex("\\\\(?:d|t)?frac\\{([^{}]+)\\}\\{([^{}]+)\\}")
        repeat(4) {
            expr = fracRegex.replace(expr) { m ->
                val num = m.groupValues[1].trim()
                val den = m.groupValues[2].trim()
                val numFmt = if (num.length <= 3 && !num.contains(' ')) num else "($num)"
                val denFmt = if (den.length <= 3 && !den.contains(' ')) den else "($den)"
                "$numFmt / $denFmt"
            }
        }

        // Convert \sqrt[n]{x} and \sqrt{x}
        expr = Regex("\\\\sqrt\\[([^\\]]+)\\]\\{([^{}]+)\\}").replace(expr) { m ->
            "${m.groupValues[1]}√(${m.groupValues[2].trim()})"
        }
        expr = Regex("\\\\sqrt\\{([^{}]+)\\}").replace(expr) { m ->
            "√(${m.groupValues[1].trim()})"
        }

        // Convert \text{...} or \mathrm{...}
        expr = Regex("\\\\(?:text|mathrm|mathbf|mathit)\\{([^{}]+)\\}").replace(expr) { m ->
            m.groupValues[1]
        }

        for ((latexCmd, unicode) in SYMBOL_REPLACEMENTS) {
            expr = expr.replace(latexCmd, unicode)
        }

        // Superscripts ^{...} or ^c
        expr = Regex("\\^\\{([^{}]+)\\}").replace(expr) { m ->
            convertScriptOrFallback(m.groupValues[1], SUPERSCRIPTS, "^")
        }
        expr = Regex("\\^([0-9ni+-])").replace(expr) { m ->
            convertScriptOrFallback(m.groupValues[1], SUPERSCRIPTS, "^")
        }

        // Subscripts _{...} or _c
        expr = Regex("_\\{([^{}]+)\\}").replace(expr) { m ->
            convertScriptOrFallback(m.groupValues[1], SUBSCRIPTS, "_")
        }
        expr = Regex("_([0-9ijnx+-])").replace(expr) { m ->
            convertScriptOrFallback(m.groupValues[1], SUBSCRIPTS, "_")
        }

        return expr
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun convertScriptOrFallback(
        token: String,
        table: Map<Char, Char>,
        prefix: String
    ): String {
        val clean = token.trim()
        return if (clean.all { it in table }) {
            clean.map { table.getValue(it) }.joinToString("")
        } else {
            "$prefix($clean)"
        }
    }
}
