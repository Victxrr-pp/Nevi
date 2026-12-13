package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Markdown básico (Etapa A.2) — parser puro. */
class MarkdownTest {

    @Test
    fun `texto simples vira um paragrafo`() {
        val blocks = MarkdownParser.parse("Olá, mundo")
        assertEquals(1, blocks.size)
        val paragraph = blocks[0] as MarkdownBlock.Paragraph
        assertEquals(listOf(MarkdownSpan("Olá, mundo")), paragraph.spans)
    }

    @Test
    fun `negrito italico codigo riscado e link inline`() {
        val spans = MarkdownParser.parseInline(
            "um **forte** e *leve* com `x=1`, ~~fora~~ e [site](https://exemplo.com)"
        )
        assertTrue(spans.any { it.text == "forte" && it.bold })
        assertTrue(spans.any { it.text == "leve" && it.italic })
        assertTrue(spans.any { it.text == "x=1" && it.code })
        assertTrue(spans.any { it.text == "fora" && it.strikethrough })
        assertTrue(spans.any { it.text == "site" && it.link })
        // URL não vaza como texto solto.
        assertTrue(spans.none { it.text.contains("exemplo.com") })
    }

    @Test
    fun `marcador sem fechamento vira texto literal`() {
        val spans = MarkdownParser.parseInline("isso **não fecha")
        assertEquals("isso **não fecha", spans.joinToString("") { it.text })
    }

    @Test
    fun `titulo lista citacao divisor e bloco de codigo`() {
        val blocks = MarkdownParser.parse(
            "# Título\n\n- um\n- dois\n\n1. primeiro\n\n> citação\n\n---\n\n```kotlin\nval x = 1\n```"
        )
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals(1, (blocks[0] as MarkdownBlock.Heading).level)
        assertEquals(2, blocks.count { it is MarkdownBlock.Bullet && !it.ordered })
        assertEquals(1, blocks.count { it is MarkdownBlock.Bullet && it.ordered })
        assertTrue(blocks.any { it is MarkdownBlock.Quote })
        assertTrue(blocks.any { it is MarkdownBlock.Divider })
        val code = blocks.filterIsInstance<MarkdownBlock.CodeBlock>().single()
        assertEquals("val x = 1", code.code)
    }

    @Test
    fun `bloco de codigo sem fechamento nao perde o conteudo`() {
        val blocks = MarkdownParser.parse("antes\n\n```\ncódigo solto")
        val code = blocks.filterIsInstance<MarkdownBlock.CodeBlock>().single()
        assertEquals("código solto", code.code)
    }

    @Test
    fun `paragrafos separados por linha em branco`() {
        val blocks = MarkdownParser.parse("um\n\ndois")
        assertEquals(2, blocks.size)
    }
}
