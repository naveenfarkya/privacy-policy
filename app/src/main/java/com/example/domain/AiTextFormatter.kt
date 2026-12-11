package com.example.domain

/**
 * Cleans and normalizes AI responses so raw Markdown syntax (such as ***, **, ###, ---, or `* ` bullets)
 * never leaks into UI bubbles, copy-to-clipboard text, or WhatsApp share drafts.
 */
object AiTextFormatter {

    private val horizontalRuleRegex = Regex("^\\s*(?:\\*\\s*){3,}$|^\\s*(?:-\\s*){3,}$|^\\s*(?:_\\s*){3,}$")
    private val headingPrefixRegex = Regex("^\\s*#{1,6}\\s*")
    private val bulletPrefixRegex = Regex("^(\\s*)[*\\-+]\\s+")
    private val tripleAsteriskRegex = Regex("\\*{3}([^*\\n]+?)\\*{3}")
    private val doubleAsteriskRegex = Regex("\\*{2}([^*\\n]+?)\\*{2}")
    private val singleAsteriskItalicRegex = Regex("(?<!\\w)\\*([^\\s*][^*\\n]*?[^\\s*]|[^\\s*])\\*(?!\\w)")
    private val doubleUnderscoreRegex = Regex("_{2}([^_\\n]+?)_{2}")
    private val inlineCodeRegex = Regex("`([^`\\n]+)`")
    private val codeFenceRegex = Regex("^\\s*```[a-zA-Z0-9_-]*\\s*$")
    private val strayMultipleAsterisksRegex = Regex("\\*{2,}")
    private val excessiveNewlinesRegex = Regex("\\n{3,}")

    /**
     * Converts raw model output into clean, copy-ready plain text with proper bullet dots (•)
     * and zero raw Markdown asterisks or divider junk.
     */
    fun cleanPlainText(raw: String): String {
        if (raw.isBlank()) return ""
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val cleanedLines = mutableListOf<String>()

        for (rawLine in normalized.split("\n")) {
            val trimmed = rawLine.trim()
            if (codeFenceRegex.matches(trimmed)) continue
            if (horizontalRuleRegex.matches(trimmed)) {
                if (cleanedLines.isNotEmpty() && cleanedLines.last().isNotBlank()) {
                    cleanedLines.add("")
                }
                continue
            }

            var line = rawLine
            line = headingPrefixRegex.replace(line, "")
            line = bulletPrefixRegex.replace(line, "$1• ")
            line = tripleAsteriskRegex.replace(line, "$1")
            line = doubleAsteriskRegex.replace(line, "$1")
            line = doubleUnderscoreRegex.replace(line, "$1")
            line = singleAsteriskItalicRegex.replace(line, "$1")
            line = inlineCodeRegex.replace(line, "$1")
            line = strayMultipleAsterisksRegex.replace(line, "")
            // Remove any leftover dangling single markdown asterisk at start/end of line or token
            line = line.replace(Regex("(^|\\s)\\*+(?=\\s|$)"), "$1")
            cleanedLines.add(line.trimEnd())
        }

        return excessiveNewlinesRegex
            .replace(cleanedLines.joinToString("\n").trim(), "\n\n")
    }

    /**
     * Represents a structured line parsed for rich Compose rendering (headings, bullets, bold spans)
     * while guaranteeing zero raw `***` / `**` / `###` artifacts.
     */
    data class ParsedAiLine(
        val isHeading: Boolean,
        val isBlank: Boolean,
        val segments: List<TextSegment>
    )

    data class TextSegment(
        val text: String,
        val bold: Boolean = false
    )

    fun parseForRichDisplay(raw: String): List<ParsedAiLine> {
        if (raw.isBlank()) return emptyList()
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val result = mutableListOf<ParsedAiLine>()
        var consecutiveBlank = 0

        for (rawLine in normalized.split("\n")) {
            val trimmed = rawLine.trim()
            if (codeFenceRegex.matches(trimmed)) continue
            if (horizontalRuleRegex.matches(trimmed)) {
                if (result.isNotEmpty() && consecutiveBlank == 0) {
                    result.add(ParsedAiLine(isHeading = false, isBlank = true, segments = emptyList()))
                    consecutiveBlank++
                }
                continue
            }

            if (trimmed.isEmpty()) {
                if (result.isNotEmpty() && consecutiveBlank == 0) {
                    result.add(ParsedAiLine(isHeading = false, isBlank = true, segments = emptyList()))
                    consecutiveBlank++
                }
                continue
            }
            consecutiveBlank = 0

            val isHeading = headingPrefixRegex.containsMatchIn(rawLine)
            var line = headingPrefixRegex.replace(rawLine, "")
            line = bulletPrefixRegex.replace(line, "$1• ")
            line = inlineCodeRegex.replace(line, "$1")
            line = doubleUnderscoreRegex.replace(line, "**$1**")
            line = tripleAsteriskRegex.replace(line, "**$1**")

            val segments = parseBoldSegments(line, defaultBold = isHeading)
            result.add(
                ParsedAiLine(
                    isHeading = isHeading,
                    isBlank = false,
                    segments = segments
                )
            )
        }

        while (result.lastOrNull()?.isBlank == true) {
            result.removeAt(result.lastIndex)
        }
        return result
    }

    private fun parseBoldSegments(line: String, defaultBold: Boolean): List<TextSegment> {
        val segments = mutableListOf<TextSegment>()
        var cursor = 0
        for (match in doubleAsteriskRegex.findAll(line)) {
            if (match.range.first > cursor) {
                val before = stripStrayAsterisks(line.substring(cursor, match.range.first))
                if (before.isNotEmpty()) {
                    segments.add(TextSegment(text = before, bold = defaultBold))
                }
            }
            val boldText = stripStrayAsterisks(match.groupValues[1])
            if (boldText.isNotEmpty()) {
                segments.add(TextSegment(text = boldText, bold = true))
            }
            cursor = match.range.last + 1
        }
        if (cursor < line.length) {
            val tail = stripStrayAsterisks(line.substring(cursor))
            if (tail.isNotEmpty()) {
                segments.add(TextSegment(text = tail, bold = defaultBold))
            }
        }
        return segments
    }

    private fun stripStrayAsterisks(input: String): String {
        var out = singleAsteriskItalicRegex.replace(input, "$1")
        out = strayMultipleAsterisksRegex.replace(out, "")
        out = out.replace(Regex("(^|\\s)\\*+(?=\\s|$)"), "$1")
        return out
    }
}
