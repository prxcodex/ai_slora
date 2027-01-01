package com.slora.ai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SpanStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slora.ai.ui.copyToClipboard

sealed interface MdBlock {
    data class Para(val text: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val text: String, val number: String?) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
}

/** A small Markdown subset: headings, paragraphs, lists, fenced code, bold, italic, inline code. */
object MarkdownParser {
    private val bullet = Regex("^[-*+]\\s+(.*)$")
    private val numbered = Regex("^(\\d+)[.)]\\s+(.*)$")

    fun parse(src: String): List<MdBlock> {
        val lines = src.replace("\r\n", "\n").lines()
        val out = mutableListOf<MdBlock>()
        val para = StringBuilder()
        fun flush() {
            if (para.isNotBlank()) out += MdBlock.Para(para.toString().trimEnd())
            para.clear()
        }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("```") -> {
                    flush()
                    val lang = trimmed.removePrefix("```").trim()
                    val code = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                        code.append(lines[i]).append('\n')
                        i++
                    }
                    out += MdBlock.Code(lang, code.toString().trimEnd('\n'))
                }
                trimmed.isBlank() -> flush()
                trimmed.startsWith("#") -> {
                    flush()
                    val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 3)
                    out += MdBlock.Heading(level, trimmed.drop(level).trim())
                }
                bullet.matches(trimmed) -> {
                    flush()
                    out += MdBlock.Bullet(bullet.find(trimmed)!!.groupValues[1], null)
                }
                numbered.matches(trimmed) -> {
                    flush()
                    val m = numbered.find(trimmed)!!
                    out += MdBlock.Bullet(m.groupValues[2], m.groupValues[1] + ".")
                }
                else -> {
                    if (para.isNotEmpty()) para.append('\n')
                    para.append(line)
                }
            }
            i++
        }
        flush()
        return out
    }
}

data class CodeColors(val comment: Color, val string: Color, val number: Color, val keyword: Color)

/** Lightweight keyword-based highlighter. Good enough for readability without a heavy library. */
object CodeHighlighter {
    private val keywords = setOf(
        "fun", "val", "var", "if", "else", "for", "while", "return", "class", "object", "import", "package",
        "def", "const", "let", "function", "try", "catch", "when", "is", "in", "null", "true", "false",
        "void", "int", "String", "new", "public", "private", "static", "async", "await", "from", "struct",
        "interface", "enum", "switch", "case", "break", "continue", "throw", "do", "yield", "override",
    )

    // Groups: 1 comment, 2 string, 3 number, 4 identifier.
    private val token = Regex(
        "(//[^\\n]*|#[^\\n]*)|(\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*')|\\b(\\d+(?:\\.\\d+)?)\\b|\\b([A-Za-z_][A-Za-z0-9_]*)\\b",
    )

    fun highlight(code: String, colors: CodeColors): AnnotatedString = buildAnnotatedString {
        var last = 0
        for (m in token.findAll(code)) {
            append(code.substring(last, m.range.first))
            val text = m.value
            val style: SpanStyle? = when {
                m.groups[1] != null -> SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic)
                m.groups[2] != null -> SpanStyle(color = colors.string)
                m.groups[3] != null -> SpanStyle(color = colors.number)
                m.groups[4] != null && text in keywords -> SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold)
                else -> null
            }
            if (style != null) withStyle(style) { append(text) } else append(text)
            last = m.range.last + 1
        }
        append(code.substring(last))
    }
}

private fun inlineAnnotated(text: String, codeBackground: Color): AnnotatedString = buildAnnotatedString {
    val regex = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`|\\*([^*\\n]+)\\*")
    var last = 0
    for (m in regex.findAll(text)) {
        append(text.substring(last, m.range.first))
        when {
            m.groups[1] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
            m.groups[2] != null -> withStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground),
            ) { append(m.groupValues[2]) }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { MarkdownParser.parse(text) }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val codeBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Para -> Text(
                    text = inlineAnnotated(block.text, codeBg),
                    style = MaterialTheme.typography.bodyLarge,
                    color = onSurface,
                )
                is MdBlock.Heading -> Text(
                    text = block.text,
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    },
                    color = onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                is MdBlock.Bullet -> Row {
                    Text(
                        text = block.number ?: "•",
                        style = MaterialTheme.typography.bodyLarge,
                        color = onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = inlineAnnotated(block.text, codeBg),
                        style = MaterialTheme.typography.bodyLarge,
                        color = onSurface,
                    )
                }
                is MdBlock.Code -> CodeBlock(block.lang, block.code)
            }
        }
    }
}

@Composable
private fun CodeBlock(lang: String, code: String) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme) {
        CodeColors(
            comment = scheme.onSurfaceVariant,
            string = Color(0xFFE6A23C),
            number = Color(0xFF3CC3B0),
            keyword = scheme.primary,
        )
    }
    val annotated = remember(code, colors) { CodeHighlighter.highlight(code, colors) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(scheme.surfaceVariant, RoundedCornerShape(12.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = lang.ifBlank { "code" },
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            TextButton(onClick = { copyToClipboard(context, code) }) { Text("Copy") }
        }
        Text(
            text = annotated,
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = scheme.onSurface,
        )
    }
}
