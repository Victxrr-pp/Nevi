package com.nevi.app

/**
 * Markdown básico das bolhas (Etapa A.2) — parser próprio, sem lib nova.
 * Suporta: títulos (#..###), parágrafos, listas (-, *, 1.), citação (>),
 * bloco de código cercado (```), divisor (---) e inline **negrito**,
 * *itálico* / _itálico_, `código`, ~~riscado~~ e [texto](url) (mostra o
 * texto; copiar preserva o markdown original). Marcador sem fechamento
 * vira texto literal — nunca some conteúdo da resposta.
 */
sealed class MarkdownBlock {
    data class Heading(val level: Int, val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class Paragraph(val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class Bullet(val spans: List<MarkdownSpan>, val ordered: Boolean, val number: Int) : MarkdownBlock()
    data class Quote(val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class CodeBlock(val code: String) : MarkdownBlock()
    object Divider : MarkdownBlock()
}

data class MarkdownSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val strikethrough: Boolean = false,
    val link: Boolean = false
)

object MarkdownParser {

    fun parse(markdown: String): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        val lines = markdown.replace("\r\n", "\n").split("\n")
        var i = 0
        val paragraph = mutableListOf<String>()
        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(parseInline(paragraph.joinToString("\n"))))
                paragraph.clear()
            }
        }
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                trimmed.startsWith("```") -> {
                    flushParagraph()
                    val code = mutableListOf<String>()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) {
                        code.add(lines[i]); i++
                    }
                    blocks.add(MarkdownBlock.CodeBlock(code.joinToString("\n")))
                }
                trimmed.isEmpty() -> flushParagraph()
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    flushParagraph(); blocks.add(MarkdownBlock.Divider)
                }
                trimmed.startsWith("#") -> {
                    val level = trimmed.takeWhile { it == '#' }.length
                    if (level in 1..3 && trimmed.length > level && trimmed[level] == ' ') {
                        flushParagraph()
                        blocks.add(
                            MarkdownBlock.Heading(
                                level,
                                parseInline(trimmed.substring(level + 1).trim())
                            )
                        )
                    } else {
                        paragraph.add(line)
                    }
                }
                trimmed.startsWith("> ") || trimmed == ">" -> {
                    flushParagraph()
                    blocks.add(
                        MarkdownBlock.Quote(
                            parseInline(trimmed.removePrefix(">").trim())
                        )
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    flushParagraph()
                    blocks.add(
                        MarkdownBlock.Bullet(
                            parseInline(trimmed.substring(2).trim()),
                            ordered = false, number = 0
                        )
                    )
                }
                orderedItem(trimmed) != null -> {
                    flushParagraph()
                    val (number, text) = orderedItem(trimmed)!!
                    blocks.add(
                        MarkdownBlock.Bullet(parseInline(text), ordered = true, number = number)
                    )
                }
                else -> paragraph.add(line)
            }
            i++
        }
        flushParagraph()
        if (blocks.isEmpty() && markdown.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(listOf(MarkdownSpan(markdown))))
        }
        return blocks
    }

    private fun orderedItem(line: String): Pair<Int, String>? {
        val match = Regex("^(\\d{1,3})[.)]\\s+(.+)$").find(line) ?: return null
        return match.groupValues[1].toInt() to match.groupValues[2].trim()
    }

    /** Inline com varredura simples; sem fechamento = literal. */
    fun parseInline(text: String): List<MarkdownSpan> {
        val spans = mutableListOf<MarkdownSpan>()
        val plain = StringBuilder()
        fun flushPlain() {
            if (plain.isNotEmpty()) {
                spans.add(MarkdownSpan(plain.toString()))
                plain.setLength(0)
            }
        }
        var i = 0
        while (i < text.length) {
            val rest = text.substring(i)
            val handled: Int = when {
                rest.startsWith("**") -> {
                    val end = rest.indexOf("**", 2)
                    if (end > 2) {
                        flushPlain()
                        spans.addAll(
                            parseInline(rest.substring(2, end))
                                .map { it.copy(bold = true) }
                        )
                        end + 2
                    } else 0
                }
                rest.startsWith("~~") -> {
                    val end = rest.indexOf("~~", 2)
                    if (end > 2) {
                        flushPlain()
                        spans.add(
                            MarkdownSpan(rest.substring(2, end), strikethrough = true)
                        )
                        end + 2
                    } else 0
                }
                rest.startsWith("`") -> {
                    val end = rest.indexOf('`', 1)
                    if (end > 1) {
                        flushPlain()
                        spans.add(MarkdownSpan(rest.substring(1, end), code = true))
                        end + 1
                    } else 0
                }
                rest.startsWith("[") -> {
                    val closeText = rest.indexOf("](")
                    val closeUrl = if (closeText > 0) rest.indexOf(')', closeText + 2) else -1
                    if (closeText > 1 && closeUrl > closeText + 2) {
                        flushPlain()
                        spans.add(
                            MarkdownSpan(rest.substring(1, closeText), link = true)
                        )
                        closeUrl + 1
                    } else 0
                }
                rest.startsWith("*") || rest.startsWith("_") -> {
                    val marker = rest[0]
                    val end = rest.indexOf(marker, 1)
                    if (end > 1) {
                        flushPlain()
                        spans.add(
                            MarkdownSpan(rest.substring(1, end), italic = true)
                        )
                        end + 1
                    } else 0
                }
                else -> 0
            }
            if (handled > 0) {
                i += handled
            } else {
                plain.append(text[i])
                i++
            }
        }
        flushPlain()
        return spans.ifEmpty { listOf(MarkdownSpan(text)) }
    }
}
