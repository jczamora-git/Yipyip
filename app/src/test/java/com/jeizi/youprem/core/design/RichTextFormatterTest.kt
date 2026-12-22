package com.jeizi.youprem.core.design

import com.jeizi.youprem.data.model.DescriptionContent
import com.jeizi.youprem.data.model.DescriptionContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextFormatterTest {

    @Test
    fun fallbackHtmlToText_preservesLineBreaksAndParagraphs() {
        val html = "Performed by Cup of Joe<br>Executive Producer: Nine Degrees North<br><br>Watch more &amp; subscribe"
        val result = RichTextFormatter.normalizeLineBreaks(RichTextFormatter.fallbackHtmlToText(html))
        assertEquals(
            "Performed by Cup of Joe\nExecutive Producer: Nine Degrees North\n\nWatch more & subscribe",
            result
        )
    }

    @Test
    fun plainTextDescription_preservesOriginalParagraphs() {
        val plain = DescriptionContent(
            rawContent = "First paragraph.\n\nSecond paragraph.\nLine two.",
            type = DescriptionContentType.PLAIN_TEXT
        )
        val result = RichTextFormatter.toPlainFormattedText(plain)
        assertEquals("First paragraph.\n\nSecond paragraph.\nLine two.", result)
    }

    @Test
    fun markdownDescription_preservesLinksAndParagraphs() {
        val md = DescriptionContent(
            rawContent = "Review intro.\n\nMore info at https://example.com/linux #Linux",
            type = DescriptionContentType.MARKDOWN
        )
        val result = RichTextFormatter.toPlainFormattedText(md)
        assertTrue(result.contains("Review intro.\n\nMore info at https://example.com/linux #Linux"))
    }

    @Test
    fun emptyDescription_returnsEmptyString() {
        val empty = DescriptionContent.EMPTY
        assertEquals("", RichTextFormatter.toPlainFormattedText(empty))
    }
}
