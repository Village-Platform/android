package com.aghourservices.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import com.aghourservices.ui.theme.Aghour

/** A tappable part of user text: [start] until [end] (exclusive) opens [target] (`https://…` or `tel:…`). */
data class TextLink(val start: Int, val end: Int, val target: String)

// http(s):// or www., up to whitespace or a quote / angle bracket / guillemet.
private val URL = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"'«»]+""")

// Egyptian mobiles (010 / 011 / 012 / 015 + 8 digits), local or with +20 / 0020 / 20, with spaces or
// dashes between digits. Not inside a longer run of digits. Runs on text whose digits are Western.
private val MOBILE = Regex("""(?<![\d+])(?:(?:\+|00)20[\s-]?0?|20|0)1[0125](?:[\s-]?\d){8}(?!\d)""")

// Left off the end of a link: sentence punctuation (Latin and Arabic) and closing brackets.
private const val TRAILING = ".,!?;:)]}…،؛؟"

/**
 * Web links and Egyptian mobile numbers in [text], in order and never overlapping (a number inside a
 * link belongs to the link). Arabic-Indic digits are read as Western digits.
 */
fun findTextLinks(text: String): List<TextLink> {
    val urls = URL.findAll(text).mapNotNull { match ->
        val span = match.value.trimEnd { it in TRAILING }
        if (span.length <= "www.".length) return@mapNotNull null
        val target = if (span.startsWith("www.", ignoreCase = true)) "https://$span" else span
        TextLink(match.range.first, match.range.first + span.length, target)
    }.toList()

    // One char per digit either way, so indexes in the Western copy match the original text.
    val western = buildString(text.length) {
        text.forEach { ch ->
            append(
                when (ch) {
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    else -> ch
                },
            )
        }
    }
    val phones = MOBILE.findAll(western)
        .filter { match -> urls.none { match.range.first < it.end && match.range.last >= it.start } }
        .map { TextLink(it.range.first, it.range.last + 1, "tel:" + dialable(it.value)) }

    return (urls + phones).sortedBy { it.start }
}

/** 01xxxxxxxxx stays local; a number written with the country code dials as +201xxxxxxxxx. */
private fun dialable(match: String): String {
    val digits = match.filter { it.isDigit() }
    val national = when {
        digits.startsWith("0020") -> digits.drop(4)
        digits.startsWith("20") -> digits.drop(2)
        else -> return digits
    }
    return "+20" + national.removePrefix("0")
}

/**
 * Text people wrote (posts, comments, descriptions) with its links and mobile numbers tappable:
 * a link opens the browser (or the app that owns it), a number opens the dialer.
 */
@Composable
fun LinkifiedText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    val context = LocalContext.current
    val linkColor = Aghour.colors.brand
    val annotated: AnnotatedString = remember(text, linkColor) {
        val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
        buildAnnotatedString {
            var at = 0
            findTextLinks(text).forEach { link ->
                append(text, at, link.start)
                val open = LinkAnnotation.Clickable(link.target, styles) {
                    if (link.target.startsWith("tel:")) context.openDialer(link.target.removePrefix("tel:"))
                    else context.openLink(link.target)
                }
                withLink(open) { append(text, link.start, link.end) }
                at = link.end
            }
            append(text, at, text.length)
        }
    }
    Text(annotated, modifier, color = color, style = style, maxLines = maxLines, overflow = overflow, onTextLayout = onTextLayout)
}
