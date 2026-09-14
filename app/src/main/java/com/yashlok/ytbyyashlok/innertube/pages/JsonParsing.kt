package com.yashlok.ytbyyashlok.innertube.pages

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.schabi.newpipe.extractor.utils.Utils

internal fun JsonElement?.objectOrNull(): JsonObject? = this as? JsonObject

internal fun JsonElement?.arrayOrNull(): JsonArray? = this as? JsonArray

internal fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

/** Reads the primitive and structured text shapes used by YouTube renderers and entity payloads. */
internal fun JsonElement?.youtubeText(): String? {
    stringOrNull()?.let { return it }
    val value = objectOrNull() ?: return null
    value["simpleText"].stringOrNull()?.let { return it }
    value["content"].stringOrNull()?.let { return it }
    return value["runs"]
        .arrayOrNull()
        ?.joinToString("") { run ->
            val runValue = run.objectOrNull()
            runValue?.get("text").stringOrNull()
                ?: runValue?.get("content").stringOrNull().orEmpty()
        }?.takeIf { it.isNotBlank() }
}

internal fun parseYouTubeViewCount(text: String?): Long {
    if (text.isNullOrBlank()) return 0L
    val hasAbbreviatedSuffix = Regex("""\d[\d.,]*\s*[KkMmBb]\b""").containsMatchIn(text)
    val exactDigits = Utils.removeNonDigitCharacters(text)
    if (!hasAbbreviatedSuffix && exactDigits.length >= 4) {
        exactDigits.toLongOrNull()?.let { return it }
    }
    return runCatching { Utils.mixedNumberWordToLong(text) }
        .getOrElse {
            val match = Regex("""([\d.,]+)\s*([KkMmBb])?""").find(text) ?: return 0L
            val number = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return 0L
            val multiplier =
                when (match.groupValues[2].lowercase()) {
                    "k" -> 1_000.0
                    "m" -> 1_000_000.0
                    "b" -> 1_000_000_000.0
                    else -> 1.0
                }
            (number * multiplier).toLong()
        }
}

internal fun JsonElement?.largestThumbnailUrl(): String? {
    var largest: Pair<Int, String>? = null

    fun collect(element: JsonElement?) {
        when (element) {
            is JsonArray -> {
                element.forEach(::collect)
            }

            is JsonObject -> {
                element["url"].stringOrNull()?.let { url ->
                    val width = element["width"].stringOrNull()?.toIntOrNull()
                        ?: (element["width"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
                    if (largest == null || width >= largest!!.first) largest = width to url
                }
                element.values.forEach(::collect)
            }

            else -> Unit
        }
    }

    collect(this)
    return largest?.second
}

internal fun JsonElement?.collectImageUrls(): List<String> {
    val urls = mutableListOf<String>()

    fun collect(element: JsonElement?) {
        when (element) {
            is JsonArray -> {
                element.forEach(::collect)
            }

            is JsonObject -> {
                val url = element["url"].stringOrNull()
                if (url != null && ("width" in element || "height" in element)) urls += url
                element.values.forEach(::collect)
            }

            else -> Unit
        }
    }

    collect(this)
    return urls
}

internal fun JsonElement?.findFirstString(key: String): String? {
    when (this) {
        is JsonArray -> {
            forEach { element -> element.findFirstString(key)?.let { return it } }
        }

        is JsonObject -> {
            this[key].stringOrNull()?.let { return it }
            values.forEach { element -> element.findFirstString(key)?.let { return it } }
        }

        else -> Unit
    }
    return null
}

internal fun JsonElement?.findFirstText(pattern: Regex): String? {
    stringOrNull()?.let { if (pattern.containsMatchIn(it)) return it }
    when (this) {
        is JsonArray -> forEach { element -> element.findFirstText(pattern)?.let { return it } }
        is JsonObject -> values.forEach { element -> element.findFirstText(pattern)?.let { return it } }
        else -> Unit
    }
    return null
}

internal fun JsonElement?.containsString(
    key: String,
    value: String,
): Boolean =
    when (this) {
        is JsonArray -> any { it.containsString(key, value) }
        is JsonObject -> this[key].stringOrNull() == value || values.any { it.containsString(key, value) }
        else -> false
    }

internal fun JsonElement?.containsKey(key: String): Boolean =
    when (this) {
        is JsonArray -> any { it.containsKey(key) }
        is JsonObject -> key in this || values.any { it.containsKey(key) }
        else -> false
    }

internal fun parseDuration(text: String?): Int {
    val parts = text?.split(':')?.mapNotNull(String::toIntOrNull) ?: return 0
    return when (parts.size) {
        3 -> parts[0] * 3_600 + parts[1] * 60 + parts[2]
        2 -> parts[0] * 60 + parts[1]
        else -> 0
    }
}
