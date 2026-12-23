package com.tanush.bouncer.network

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.stream.JsonReader
import java.io.StringReader

// Reads the React "flight" stream Cricbuzz's pages carry their data in. The server's copy is
// `appwrite/functions/match-sync/src/nextflight.js`; the two follow the same rules.

internal fun normalizeNextFlightPayload(rawPayload: String): String? {
    var normalized = rawPayload.trim()
    val colonIndex = normalized.indexOf(':')
    if (colonIndex in 1..9) {
        val prefix = normalized.take(colonIndex)
        if (prefix.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            normalized = normalized.substring(colonIndex + 1)
        }
    }
    if (normalized.startsWith("I")) normalized = normalized.substring(1)
    normalized = normalized.trim()
    return normalized.takeIf { it.startsWith("{") || it.startsWith("[") }
}

internal fun unwrapNextFlightPayload(scriptContent: String): String? =
    pushedString(scriptContent)?.let(::normalizeNextFlightPayload)

/** The string a `push([1, "..."])` call carries, or null for any other push. */
private fun pushedString(scriptContent: String): String? {
    val jsonElement = parseLenientJson(scriptContent) ?: return null
    if (!jsonElement.isJsonArray) return null
    val array = jsonElement.asJsonArray
    if (array.size() <= 1 || !array[1].isJsonPrimitive || !array[1].asJsonPrimitive.isString) return null
    return array[1].asString
}

private fun parseLenientJson(payload: String): JsonElement? = try {
    val reader = JsonReader(StringReader(payload))
    reader.isLenient = true
    JsonParser.parseReader(reader)
} catch (_: Exception) {
    null
}

private fun findMatchingParenEnd(html: String, openParenIdx: Int): Int {
    var depth = 0
    var i = openParenIdx
    while (i < html.length) {
        when (html[i]) {
            '"' -> i = closingQuote(html, i)
            '(' -> depth++
            ')' -> if (--depth == 0) return i
        }
        i++
    }
    return -1
}

/** Index of the quote that ends the string opening at [openQuoteIdx], or the end of [text]. */
private fun closingQuote(text: String, openQuoteIdx: Int): Int {
    var i = openQuoteIdx + 1
    while (i < text.length && text[i] != '"') {
        i += if (text[i] == '\\') 2 else 1
    }
    return minOf(i, text.length)
}

/** `id:T<byte length in hex>,` — a text row, the one kind that does not end at a newline. */
private val FLIGHT_TEXT_ROW = """[0-9a-f]+:T([0-9a-f]+),""".toRegex()

/**
 * The `id:value` rows of a stretch of flight stream. A row ends at a newline, except a text row, which
 * ends after its stated number of UTF-8 bytes, so the next row starts right behind it.
 */
private fun flightRows(stream: String): List<String> = buildList {
    var pos = 0
    while (pos < stream.length) {
        val text = FLIGHT_TEXT_ROW.matchAt(stream, pos)
        if (text != null) {
            pos = skipUtf8Bytes(stream, text.range.last + 1, text.groupValues[1].toInt(radix = 16))
        } else {
            val end = stream.indexOf('\n', pos).takeIf { it >= 0 } ?: stream.length
            add(stream.substring(pos, end))
            pos = end + 1
        }
    }
}

private fun skipUtf8Bytes(text: String, from: Int, byteCount: Int): Int {
    var pos = from
    var left = byteCount
    while (left > 0 && pos < text.length) {
        val codePoint = text.codePointAt(pos)
        left -= when {
            codePoint < 0x80 -> 1
            codePoint < 0x800 -> 2
            codePoint < 0x10000 -> 3
            else -> 4
        }
        pos += Character.charCount(codePoint)
    }
    return pos
}

/**
 * Every RSC flight payload on the page, in order.
 *
 * Cricbuzz used to send one row per push. Since late November 2026 it sends the whole stream in one push,
 * and Next.js may also cut a row across two. So a push that is not one row by itself is joined with its
 * neighbours and split on the stream's own row boundaries. Same rules as `nextflight.js` on the server.
 *
 * `internal` rather than private, and no longer `inline`, so [PlayerProfileRsc] can walk the same
 * stream: Cricbuzz moved profile pages onto the App Router the way it moved the match pages, so
 * there is one flight format to understand and one place that understands it.
 */
internal fun forEachNextFlightPayload(html: String, block: (JsonElement) -> Unit) {
    val pending = StringBuilder()
    fun flush() {
        flightRows(pending.toString()).forEach { row ->
            normalizeNextFlightPayload(row)?.let(::parseLenientJson)?.let(block)
        }
        pending.clear()
    }
    pushedScripts(html).mapNotNull(::pushedString).forEach { pushed ->
        // Gson stops after the first value, so several rows must not reach it as one.
        val single = pushed.takeIf { '\n' !in it.trim() }
            ?.let(::normalizeNextFlightPayload)
            ?.let(::parseLenientJson)
        if (single != null) {
            flush()
            block(single)
        } else {
            pending.append(pushed)
        }
    }
    flush()
}

/** The argument of every `self.__next_f.push(...)` call on the page. */
private fun pushedScripts(html: String): Sequence<String> = sequence {
    val startMarker = "self.__next_f.push("
    var startIndex = 0
    while (true) {
        val idx = html.indexOf(startMarker, startIndex)
        if (idx == -1) break
        val openParenIdx = idx + startMarker.length - 1
        val endIdx = findMatchingParenEnd(html, openParenIdx)
        if (endIdx == -1) {
            startIndex = idx + 1
        } else {
            yield(html.substring(openParenIdx + 1, endIdx))
            startIndex = endIdx + 1
        }
    }
}
