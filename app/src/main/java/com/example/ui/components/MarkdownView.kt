package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppFontOption
import com.example.data.model.AppLanguage
import com.example.data.model.SummaryFormatConfig
import com.example.data.model.SummaryTextAlign
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.CopticFontFamily
import com.example.ui.theme.resolveFontFamily

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val indent: Int, val text: String) : MdBlock
    data class Numbered(val number: String, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class CodeBlock(val content: String) : MdBlock
    data class QaLine(val isQuestion: Boolean, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data object Divider : MdBlock
}

@Composable
fun MarkdownView(
    markdown: String,
    fontSizeSp: Float = 15.5f,
    formatConfig: SummaryFormatConfig = SummaryFormatConfig(),
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    val language = LocalAppLanguage.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val bodyFont = resolveFontFamily(formatConfig.fontOption, language)
    val headingFont = when {
        language == AppLanguage.COP -> CopticFontFamily
        formatConfig.fontOption == AppFontOption.IBM_PLEX_ARABIC -> CairoFontFamily
        else -> bodyFont
    }
    val bodyAlign = when (formatConfig.textAlignment) {
        SummaryTextAlign.START -> TextAlign.Start
        SummaryTextAlign.JUSTIFY -> TextAlign.Justify
        SummaryTextAlign.CENTER -> TextAlign.Center
    }
    val lineHeightMult = formatConfig.lineSpacingMultiplier.coerceIn(1.3f, 2.25f)
    val paragraphGap = formatConfig.paragraphSpacingDp.coerceIn(6, 20).dp

    SelectionContainer {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(paragraphGap)
        ) {
            blocks.forEachIndexed { idx, block ->
                when (block) {
                    is MdBlock.Heading -> {
                        if (formatConfig.showSectionDividers && block.level <= 2 && idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                        val size = when (block.level) {
                            1 -> (fontSizeSp + 6f).sp
                            2 -> (fontSizeSp + 3.5f).sp
                            else -> (fontSizeSp + 1.5f).sp
                        }
                        Spacer(modifier = Modifier.height(if (block.level == 1) 6.dp else 2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (formatConfig.textAlignment == SummaryTextAlign.CENTER) {
                                Arrangement.Center
                            } else {
                                Arrangement.Start
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (block.level <= 2 && formatConfig.textAlignment != SummaryTextAlign.CENTER) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(if (block.level == 1) 24.dp else 20.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (block.level == 1) primary else secondary)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = parseInline(block.text, primary, onSurface),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = headingFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = size,
                                    lineHeight = (size.value * 1.4f).sp
                                ),
                                textAlign = if (formatConfig.textAlignment == SummaryTextAlign.CENTER) {
                                    TextAlign.Center
                                } else {
                                    TextAlign.Start
                                },
                                color = if (block.level == 1) primary else onSurface
                            )
                        }
                    }

                    is MdBlock.Bullet -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (block.indent * 16).dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .size(if (block.indent == 0) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(if (block.indent == 0) primary else secondary.copy(alpha = 0.85f))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = parseInline(block.text, primary, onSurface),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = bodyFont,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * lineHeightMult).sp
                                ),
                                textAlign = bodyAlign,
                                color = onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MdBlock.Numbered -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = block.number,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = parseInline(block.text, primary, onSurface),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = bodyFont,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * lineHeightMult).sp
                                ),
                                textAlign = bodyAlign,
                                color = onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MdBlock.Quote -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(primary.copy(alpha = 0.7f))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = parseInline(block.text, primary, onSurfaceVariant),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = bodyFont,
                                        fontSize = (fontSizeSp - 0.5f).sp,
                                        lineHeight = (fontSizeSp * (lineHeightMult - 0.05f).coerceAtLeast(1.3f)).sp,
                                        fontStyle = FontStyle.Normal
                                    ),
                                    textAlign = bodyAlign,
                                    color = onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    is MdBlock.CodeBlock -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = block.content,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = (fontSizeSp - 1.5f).sp,
                                        lineHeight = (fontSizeSp * 1.55f).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    is MdBlock.QaLine -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (block.isQuestion) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (block.isQuestion) primary else secondary
                                ) {
                                    Text(
                                        text = if (block.isQuestion) "س" else "ج",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (block.isQuestion) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSecondary
                                        },
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = parseInline(block.text, primary, onSurface),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = if (block.isQuestion) headingFont else bodyFont,
                                        fontWeight = if (block.isQuestion) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * lineHeightMult).sp
                                    ),
                                    textAlign = bodyAlign,
                                    color = onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    is MdBlock.Paragraph -> {
                        Text(
                            text = parseInline(block.text, primary, onSurface),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = bodyFont,
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * lineHeightMult).sp
                            ),
                            textAlign = bodyAlign,
                            color = onSurface,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    MdBlock.Divider -> {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

private fun parseMarkdown(md: String): List<MdBlock> {
    val lines = md.replace("\r\n", "\n").split("\n")
    val out = mutableListOf<MdBlock>()
    var inCode = false
    val codeBuf = StringBuilder()

    for (rawLine in lines) {
        val trimmedStart = rawLine.trimStart()
        val trimmed = rawLine.trim()

        if (trimmed.startsWith("```")) {
            if (inCode) {
                out.add(MdBlock.CodeBlock(codeBuf.toString().trimEnd()))
                codeBuf.clear()
                inCode = false
            } else {
                inCode = true
            }
            continue
        }

        if (inCode) {
            codeBuf.appendLine(rawLine)
            continue
        }

        if (trimmed.isEmpty()) continue

        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            out.add(MdBlock.Divider)
            continue
        }

        val headingMatch = Regex("^(#{1,4})\\s+(.+)$").matchEntire(trimmed)
        if (headingMatch != null) {
            out.add(MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2].trim()))
            continue
        }

        val qMatch = Regex("^(?:\\*\\*)?س\\s*:?(?:\\*\\*)?\\s*:?\\s*(.+)$").matchEntire(trimmed)
        if (qMatch != null && (trimmed.startsWith("**س") || trimmed.startsWith("س:"))) {
            out.add(MdBlock.QaLine(isQuestion = true, text = qMatch.groupValues[1].trim()))
            continue
        }

        val aMatch = Regex("^(?:\\*\\*)?ج\\s*:?(?:\\*\\*)?\\s*:?\\s*(.+)$").matchEntire(trimmed)
        if (aMatch != null && (trimmed.startsWith("**ج") || trimmed.startsWith("ج:"))) {
            out.add(MdBlock.QaLine(isQuestion = false, text = aMatch.groupValues[1].trim()))
            continue
        }

        val bulletMatch = Regex("^([-*•])\\s+(.+)$").matchEntire(trimmedStart)
        if (bulletMatch != null) {
            val spaces = rawLine.length - trimmedStart.length
            val indent = (spaces / 2).coerceIn(0, 3)
            out.add(MdBlock.Bullet(indent, bulletMatch.groupValues[2].trim()))
            continue
        }

        val numMatch = Regex("^([0-9٠-٩]+)[.)\\-]\\s+(.+)$").matchEntire(trimmedStart)
        if (numMatch != null) {
            out.add(MdBlock.Numbered(numMatch.groupValues[1], numMatch.groupValues[2].trim()))
            continue
        }

        if (trimmed.startsWith(">")) {
            out.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            continue
        }

        out.add(MdBlock.Paragraph(trimmed))
    }

    if (inCode && codeBuf.isNotEmpty()) {
        out.add(MdBlock.CodeBlock(codeBuf.toString().trimEnd()))
    }

    return out
}

private val BARE_URL_AT_PREFIX = Regex("""^https?://[^\s)\]>،;]+""", RegexOption.IGNORE_CASE)
private val CITATION_TAG_PREFIX = Regex("""^\[(\d{1,2})]""")

private fun parseInline(
    text: String,
    accent: androidx.compose.ui.graphics.Color,
    baseColor: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = accent,
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline
        )
    )
    while (i < text.length) {
        when {
            // Markdown link: [title](https://...)
            text[i] == '[' -> {
                val closeBracket = text.indexOf(']', i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = text.substring(i + 1, closeBracket)
                        val url = text.substring(closeBracket + 2, closeParen).trim()
                        if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                            withLink(LinkAnnotation.Url(url = url, styles = linkStyle)) {
                                append(label)
                            }
                            i = closeParen + 1
                            continue
                        }
                    }
                }
                // Inline citation badge: [1], [12]
                val citMatch = CITATION_TAG_PREFIX.find(text.substring(i))
                if (citMatch != null) {
                    withStyle(
                        SpanStyle(
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append(citMatch.value)
                    }
                    i += citMatch.value.length
                } else {
                    append('[')
                    i++
                }
            }
            // Bare http(s):// URL
            (text.startsWith("https://", i, ignoreCase = true) || text.startsWith("http://", i, ignoreCase = true)) -> {
                val urlMatch = BARE_URL_AT_PREFIX.find(text.substring(i))
                if (urlMatch != null) {
                    val cleanUrl = urlMatch.value.trimEnd('.', ',')
                    withLink(LinkAnnotation.Url(url = cleanUrl, styles = linkStyle)) {
                        append(cleanUrl)
                    }
                    i += cleanUrl.length
                } else {
                    append(text[i])
                    i++
                }
            }
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    val inner = text.substring(i + 2, end)
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)) {
                        append(parseInline(inner, accent, baseColor))
                    }
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = accent,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append('`')
                    i++
                }
            }
            text[i] == '*' && (i + 1 < text.length && text[i + 1] != ' ') -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = baseColor)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append('*')
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
