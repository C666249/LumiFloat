package com.lumi.floatstudy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class ListItem(val text: String, val ordered: Boolean, val number: Int?, val depth: Int) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val language: String?, val text: String) : MarkdownBlock
    data object Rule : MarkdownBlock
}

/**
 * Lightweight Markdown renderer used only for AI answer/explanation text.
 *
 * Supported syntax:
 * - #..###### headings
 * - **bold**, __bold__, *italic*, _italic_, ***bold italic***
 * - ~~strikethrough~~, `inline code`, [label](url)
 * - unordered/ordered lists, block quotes, fenced code blocks, horizontal rules
 *
 * It deliberately stays local to Compose instead of adding a WebView or a large Markdown dependency,
 * so result cards keep the existing Lumi layout, typography and animation behavior.
 */
@Composable
fun MarkdownRichText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: Color = Ink,
    baseStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    paragraphSpacing: androidx.compose.ui.unit.Dp = 8.dp
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    SelectionContainer {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(paragraphSpacing)) {
            blocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.Heading -> {
                        val style = when (block.level) {
                            1 -> MaterialTheme.typography.headlineMedium
                            2 -> MaterialTheme.typography.titleLarge
                            3 -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = markdownInline(block.text),
                            color = color,
                            style = style,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    is MarkdownBlock.Paragraph -> Text(
                        text = markdownInline(block.text),
                        color = color,
                        style = baseStyle
                    )
                    is MarkdownBlock.ListItem -> {
                        Row(
                            modifier = Modifier.padding(start = (block.depth * 14).dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (block.ordered) "${block.number ?: 1}." else "•",
                                color = Lavender,
                                style = baseStyle,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = markdownInline(block.text),
                                color = color,
                                style = baseStyle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    is MarkdownBlock.Quote -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                Modifier.width(3.dp).heightIn(min = 22.dp)
                                    .background(Lavender.copy(alpha = .55f), RoundedCornerShape(99.dp))
                            )
                            Text(
                                text = markdownInline(block.text),
                                color = SoftText,
                                style = baseStyle.copy(fontStyle = FontStyle.Italic),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    is MarkdownBlock.Code -> {
                        Column(
                            Modifier.fillMaxWidth()
                                .background(Color(0xFFF2F1F8), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (!block.language.isNullOrBlank()) {
                                Text(
                                    block.language.uppercase(),
                                    color = SoftText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = block.text,
                                color = Color(0xFF35384B),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 19.sp
                                ),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                    MarkdownBlock.Rule -> Divider(color = Hairline, thickness = 1.dp)
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(source: String): List<MarkdownBlock> {
    if (source.isBlank()) return emptyList()
    val lines = source.replace("\r\n", "\n").replace('\r', '\n').lines()
    val result = mutableListOf<MarkdownBlock>()
    val paragraph = mutableListOf<String>()
    var inCode = false
    var codeLanguage: String? = null
    val code = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            result += MarkdownBlock.Paragraph(paragraph.joinToString("\n").trim())
            paragraph.clear()
        }
    }

    for (rawLine in lines) {
        val line = rawLine.trimEnd()
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            if (inCode) {
                result += MarkdownBlock.Code(codeLanguage, code.joinToString("\n"))
                code.clear(); codeLanguage = null; inCode = false
            } else {
                flushParagraph()
                codeLanguage = trimmed.removePrefix("```").trim().ifBlank { null }
                inCode = true
            }
            continue
        }
        if (inCode) {
            code += rawLine
            continue
        }
        if (trimmed.isBlank()) {
            flushParagraph()
            continue
        }
        if (trimmed.matches(Regex("^([-*_])(?:\\s*\\1){2,}$"))) {
            flushParagraph(); result += MarkdownBlock.Rule; continue
        }

        val heading = Regex("^(#{1,6})\\s+(.+)$").find(trimmed)
        if (heading != null) {
            flushParagraph()
            result += MarkdownBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim())
            continue
        }

        val quote = Regex("^>\\s?(.*)$").find(trimmed)
        if (quote != null) {
            flushParagraph(); result += MarkdownBlock.Quote(quote.groupValues[1]); continue
        }

        val unordered = Regex("^(\\s*)[-+*]\\s+(.+)$").find(line)
        if (unordered != null) {
            flushParagraph()
            val depth = (unordered.groupValues[1].length / 2).coerceAtMost(4)
            result += MarkdownBlock.ListItem(unordered.groupValues[2], false, null, depth)
            continue
        }

        val ordered = Regex("^(\\s*)(\\d+)[.)]\\s+(.+)$").find(line)
        if (ordered != null) {
            flushParagraph()
            val depth = (ordered.groupValues[1].length / 2).coerceAtMost(4)
            result += MarkdownBlock.ListItem(
                ordered.groupValues[3], true, ordered.groupValues[2].toIntOrNull(), depth
            )
            continue
        }

        paragraph += line
    }
    if (inCode) result += MarkdownBlock.Code(codeLanguage, code.joinToString("\n"))
    flushParagraph()
    return result
}

private fun markdownInline(source: String): AnnotatedString = buildAnnotatedString {
    appendMarkdownSegment(source)
}

private fun AnnotatedString.Builder.appendMarkdownSegment(source: String) {
    var i = 0
    while (i < source.length) {
        if (source[i] == '\\' && i + 1 < source.length) {
            append(source[i + 1]); i += 2; continue
        }

        fun close(marker: String, from: Int): Int = source.indexOf(marker, from).takeIf { it >= 0 } ?: -1

        when {
            source.startsWith("***", i) || source.startsWith("___", i) -> {
                val marker = source.substring(i, i + 3)
                val end = close(marker, i + 3)
                if (end > i + 3) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                    appendMarkdownSegment(source.substring(i + 3, end))
                    pop(); i = end + 3; continue
                }
            }
            source.startsWith("**", i) || source.startsWith("__", i) -> {
                val marker = source.substring(i, i + 2)
                val end = close(marker, i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    appendMarkdownSegment(source.substring(i + 2, end))
                    pop(); i = end + 2; continue
                }
            }
            source.startsWith("~~", i) -> {
                val end = close("~~", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = SoftText))
                    appendMarkdownSegment(source.substring(i + 2, end))
                    pop(); i = end + 2; continue
                }
            }
            source[i] == '`' -> {
                val end = source.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = Color(0xFFF0EEF7),
                        color = Color(0xFF504A70)
                    ))
                    append(source.substring(i + 1, end))
                    pop(); i = end + 1; continue
                }
            }
            source[i] == '[' -> {
                val labelEnd = source.indexOf(']', i + 1)
                if (labelEnd > i + 1 && labelEnd + 1 < source.length && source[labelEnd + 1] == '(') {
                    val urlEnd = source.indexOf(')', labelEnd + 2)
                    if (urlEnd > labelEnd + 2) {
                        pushStyle(SpanStyle(color = Lavender, textDecoration = TextDecoration.Underline))
                        appendMarkdownSegment(source.substring(i + 1, labelEnd))
                        pop(); i = urlEnd + 1; continue
                    }
                }
            }
            source[i] == '*' || source[i] == '_' -> {
                val marker = source[i].toString()
                val end = close(marker, i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    appendMarkdownSegment(source.substring(i + 1, end))
                    pop(); i = end + 1; continue
                }
            }
        }
        append(source[i])
        i++
    }
}
