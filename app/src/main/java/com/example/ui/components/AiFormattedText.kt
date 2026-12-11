package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.example.domain.AiTextFormatter

/**
 * Converts AI text into a richly styled AnnotatedString with real bold headings/phrases,
 * clean bullet dots (•), and zero raw `***` / `**` / `###` markdown artifacts.
 */
@Composable
fun rememberFormattedAiText(
    rawText: String,
    headingColor: Color
): AnnotatedString = remember(rawText, headingColor) {
    buildFormattedAiAnnotatedString(rawText = rawText, headingColor = headingColor)
}

fun buildFormattedAiAnnotatedString(
    rawText: String,
    headingColor: Color
): AnnotatedString {
    val lines = AiTextFormatter.parseForRichDisplay(rawText)
    return buildAnnotatedString {
        lines.forEachIndexed { index, line ->
            if (index > 0) append("\n")
            if (!line.isBlank) {
                line.segments.forEach { seg ->
                    when {
                        line.isHeading -> withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = headingColor
                            )
                        ) {
                            append(seg.text)
                        }
                        seg.bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(seg.text)
                        }
                        else -> append(seg.text)
                    }
                }
            }
        }
    }
}
