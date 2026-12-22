package com.sovia.music.importer

import kotlinx.serialization.json.*
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

internal fun JsonElement.path(vararg keys: String): JsonElement? =
    keys.fold(this as JsonElement?) { current,key -> (current as? JsonObject)?.get(key) }

private fun JsonObject.primitive(key: String): JsonPrimitive? = this[key] as? JsonPrimitive

internal fun JsonObject.string(key: String): String? =
    primitive(key)?.takeIf { it.isString }?.contentOrNull?.takeUnless { it.isBlank() }

internal fun JsonObject.long(key: String): Long? = primitive(key)?.longOrNull

internal fun JsonObject.idString(key: String): String? =
    primitive(key)?.contentOrNull?.takeUnless { it.isBlank() || it=="null" }

internal fun JsonElement?.obj(): JsonObject? = this as? JsonObject
internal fun JsonElement?.array(): List<JsonElement> = this as? JsonArray ?: emptyList()

private val compactOffset = DateTimeFormatterBuilder()
    .appendPattern("uuuu-MM-dd'T'HH:mm:ss")
    .optionalStart().appendFraction(ChronoField.NANO_OF_SECOND,0,9,true).optionalEnd()
    .appendOffset("+HHMM","Z").toFormatter(Locale.ROOT)

internal fun dateMs(text: String?): Long? {
    val value=text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    for(format in listOf(DateTimeFormatter.ISO_OFFSET_DATE_TIME,compactOffset)) {
        try { return OffsetDateTime.parse(value,format).toInstant().toEpochMilli() }
        catch(_:java.time.DateTimeException) {}
        catch(_:ArithmeticException) {}
    }
    return null
}
