package com.jeizi.youprem.core.design

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.URLSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.text.HtmlCompat
import com.jeizi.youprem.data.model.DescriptionContent
import com.jeizi.youprem.data.model.DescriptionContentType

object RichTextFormatter {
    const val TAG_URL = "URL"
    const val TAG_HASHTAG = "HASHTAG"

    private val PLAIN_URL_REGEX = Regex("https?://[^\\s<>\")\\]]+")
    private val HASHTAG_REGEX = Regex("(?<=^|[\\s(])#[\\p{L}\\p{N}_]+")
    private val TIMESTAMP_REGEX = Regex("(?<=^|[\\s(])(?:\\d{1,2}:)?\\d{1,2}:\\d{2}(?=$|[\\s).,;])")
    private val HTML_BLOCK_TAG_REGEX = Regex("<(?:br|p|div|li|h[1-6])[\\s/>]", RegexOption.IGNORE_CASE)

    /**
     * Converts raw NewPipeExtractor [DescriptionContent] (HTML, Markdown, or plain text)
     * into readable plain text while preserving original line breaks and paragraph spacing.
     *
     * Uses [HtmlCompat.fromHtml] directly on intact HTML (matching NewPipe's TextLinkifier)
     * so `<br>`, `<p>`, and `<div>` boundaries become real newlines instead of being collapsed.
     */
    fun toPlainFormattedText(content: DescriptionContent): String {
        val raw = content.rawContent
        if (raw.isBlank()) return ""

        val text = when (content.type) {
            DescriptionContentType.HTML -> parseHtmlToSpanned(raw)?.toString() ?: fallbackHtmlToText(raw)
            DescriptionContentType.MARKDOWN,
            DescriptionContentType.PLAIN_TEXT -> raw.replace("\r\n", "\n").replace("\r", "\n")
        }

        return normalizeLineBreaks(text)
    }

    /**
     * Builds a Compose [AnnotatedString] with preserved paragraph boundaries,
     * bold/italic spans from HTML, clickable safe URLs, highlighted hashtags,
     * and subtle timestamp styling.
     */
    fun buildRichAnnotatedString(
        content: DescriptionContent,
        linkColor: Color = PlayerLavender,
        hashtagColor: Color = PlayerLavender,
        timestampColor: Color = Color(0xFFD6CCF7)
    ): AnnotatedString {
        val raw = content.rawContent
        if (raw.isBlank()) return AnnotatedString("")

        if (content.type == DescriptionContentType.HTML) {
            val spanned = parseHtmlToSpanned(raw)
            if (spanned != null) {
                return buildAnnotatedFromSpanned(
                    spanned = spanned,
                    linkColor = linkColor,
                    hashtagColor = hashtagColor,
                    timestampColor = timestampColor
                )
            }
        }

        val text = toPlainFormattedText(content)
        if (text.isEmpty()) return AnnotatedString("")

        return buildAnnotatedString {
            append(text)
            applyPatternHighlights(
                text = text,
                isMarkdown = content.type == DescriptionContentType.MARKDOWN,
                linkColor = linkColor,
                hashtagColor = hashtagColor,
                timestampColor = timestampColor
            )
        }
    }

    fun openSafeUrl(context: Context, url: String): Boolean {
        if (!isSafeWebUrl(url)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun parseHtmlToSpanned(rawHtml: String): Spanned? {
        // If an HTML-typed description contains raw newlines without any block tags,
        // convert them to <br> first so HtmlCompat.fromHtml preserves them.
        val normalizedInput = rawHtml.replace("\r\n", "\n").replace("\r", "\n")
        val htmlToParse = if (!HTML_BLOCK_TAG_REGEX.containsMatchIn(normalizedInput) && normalizedInput.contains('\n')) {
            normalizedInput.replace("\n", "<br>")
        } else {
            normalizedInput
        }
        return runCatching {
            HtmlCompat.fromHtml(htmlToParse, HtmlCompat.FROM_HTML_MODE_COMPACT)
        }.getOrNull()
    }

    private fun buildAnnotatedFromSpanned(
        spanned: Spanned,
        linkColor: Color,
        hashtagColor: Color,
        timestampColor: Color
    ): AnnotatedString {
        // Keep trailing trim only at end boundaries while preserving all internal newlines.
        val fullString = spanned.toString()
        val startOffset = fullString.indexOfFirst { !it.isWhitespace() }
        if (startOffset < 0) return AnnotatedString("")
        val endOffset = fullString.indexOfLast { !it.isWhitespace() } + 1
        val trimmedText = fullString.substring(startOffset, endOffset)
            .replace(Regex("[ \\t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")

        // Map indices only when no collapsing occurred; otherwise re-apply URLSpan safely.
        val simpleTrim = trimmedText.length == (endOffset - startOffset)

        return buildAnnotatedString {
            append(trimmedText)

            if (simpleTrim) {
                val styleSpans = spanned.getSpans(startOffset, endOffset, StyleSpan::class.java)
                for (span in styleSpans) {
                    val s = (spanned.getSpanStart(span) - startOffset).coerceIn(0, trimmedText.length)
                    val e = (spanned.getSpanEnd(span) - startOffset).coerceIn(0, trimmedText.length)
                    if (s >= e) continue
                    when (span.style) {
                        Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), s, e)
                        Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), s, e)
                        Typeface.BOLD_ITALIC -> addStyle(
                            SpanStyle(fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic),
                            s,
                            e
                        )
                    }
                }

                val urlSpans = spanned.getSpans(startOffset, endOffset, URLSpan::class.java)
                for (span in urlSpans) {
                    val url = span.url ?: continue
                    if (!isSafeWebUrl(url)) continue
                    val s = (spanned.getSpanStart(span) - startOffset).coerceIn(0, trimmedText.length)
                    val e = (spanned.getSpanEnd(span) - startOffset).coerceIn(0, trimmedText.length)
                    if (s >= e) continue
                    addStyle(
                        SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        s,
                        e
                    )
                    addStringAnnotation(TAG_URL, url, s, e)
                }
            } else {
                // Fallback when triple newlines were collapsed: match anchor display text safely.
                val urlSpans = spanned.getSpans(startOffset, endOffset, URLSpan::class.java)
                for (span in urlSpans) {
                    val url = span.url ?: continue
                    if (!isSafeWebUrl(url)) continue
                    val rawStart = spanned.getSpanStart(span).coerceIn(startOffset, endOffset)
                    val rawEnd = spanned.getSpanEnd(span).coerceIn(startOffset, endOffset)
                    val label = fullString.substring(rawStart, rawEnd).trim()
                    if (label.isEmpty()) continue
                    val idx = trimmedText.indexOf(label)
                    if (idx >= 0) {
                        val end = idx + label.length
                        addStyle(
                            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                            idx,
                            end
                        )
                        addStringAnnotation(TAG_URL, url, idx, end)
                    }
                }
            }

            applyPatternHighlights(
                text = trimmedText,
                isMarkdown = false,
                linkColor = linkColor,
                hashtagColor = hashtagColor,
                timestampColor = timestampColor
            )
        }
    }

    private fun AnnotatedString.Builder.applyPatternHighlights(
        text: String,
        isMarkdown: Boolean,
        linkColor: Color,
        hashtagColor: Color,
        timestampColor: Color
    ) {
        PLAIN_URL_REGEX.findAll(text).forEach { match ->
            val rawUrl = match.value.trimEnd('.', ',', ';', ')', '!')
            val endIndex = match.range.first + rawUrl.length
            if (isSafeWebUrl(rawUrl)) {
                addStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    match.range.first,
                    endIndex
                )
                addStringAnnotation(TAG_URL, rawUrl, match.range.first, endIndex)
            }
        }

        HASHTAG_REGEX.findAll(text).forEach { match ->
            addStyle(
                SpanStyle(color = hashtagColor, fontWeight = FontWeight.Medium),
                match.range.first,
                match.range.last + 1
            )
            addStringAnnotation(TAG_HASHTAG, match.value, match.range.first, match.range.last + 1)
        }

        TIMESTAMP_REGEX.findAll(text).forEach { match ->
            addStyle(
                SpanStyle(color = timestampColor, fontWeight = FontWeight.Medium),
                match.range.first,
                match.range.last + 1
            )
        }

        var cursor = 0
        text.split('\n').forEach { line ->
            val trimmed = line.trim()
            val isMarkdownHeading = isMarkdown && trimmed.startsWith("#")
            val isHeadingLike = trimmed.length in 3..42 &&
                trimmed.endsWith(":") &&
                !trimmed.contains("http")
            if (isMarkdownHeading || isHeadingLike) {
                val lineEnd = (cursor + line.length).coerceAtMost(text.length)
                addStyle(
                    SpanStyle(color = TextPrimary, fontWeight = FontWeight.SemiBold),
                    cursor,
                    lineEnd
                )
            }
            cursor += line.length + 1
        }
    }

    internal fun fallbackHtmlToText(html: String): String {
        return html
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p\\s*>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("</div\\s*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "\n• ")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
    }

    internal fun normalizeLineBreaks(text: String): String {
        return text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun isSafeWebUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }
}
