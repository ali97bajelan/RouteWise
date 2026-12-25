package com.example.routewise.data

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.IOException
import java.io.StringReader
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime

/** A staging-format or structural validation failure; no dataset is returned on failure. */
class DatasetDecodeException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Decode an in-memory staging document. The caller owns I/O and must bound input before reading it.
 * This does not establish operational status, licensing, coverage, or suitability for routing.
 */
object MetroDatasetDecoder {
    private const val MAX_CHARACTERS = 5_000_000
    private const val MAX_DEPTH = 32

    fun decode(json: String): MetroDataset {
        if (json.length > MAX_CHARACTERS) throw DatasetDecodeException("Dataset exceeds size limit")
        try {
            val reader = JsonReader(StringReader(json)).apply { strictness = Strictness.STRICT }
            val root = readValue(reader, 0)
            require(reader.peek() == JsonToken.END_DOCUMENT) { "Trailing JSON content" }
            val dataset = decodeDataset(root)
            val errors = dataset.validateStructure()
            if (errors.isNotEmpty()) throw DatasetDecodeException(errors.joinToString("; "))
            return dataset
        } catch (error: DatasetDecodeException) {
            throw error
        } catch (error: IOException) {
            throw DatasetDecodeException("Malformed dataset JSON", error)
        } catch (error: RuntimeException) {
            throw DatasetDecodeException("Invalid dataset JSON: ${error.message}", error)
        }
    }

    private data class NumberToken(val value: String)

    private fun readValue(reader: JsonReader, depth: Int): Any? {
        require(depth <= MAX_DEPTH) { "JSON nesting exceeds limit" }
        return when (reader.peek()) {
            JsonToken.BEGIN_OBJECT -> {
                val values = linkedMapOf<String, Any?>()
                reader.beginObject()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    require(!values.containsKey(key)) { "Duplicate key: $key" }
                    values[key] = readValue(reader, depth + 1)
                }
                reader.endObject()
                values
            }
            JsonToken.BEGIN_ARRAY -> {
                val values = mutableListOf<Any?>()
                reader.beginArray()
                while (reader.hasNext()) values += readValue(reader, depth + 1)
                reader.endArray()
                values
            }
            JsonToken.STRING -> reader.nextString()
            JsonToken.NUMBER -> NumberToken(reader.nextString())
            JsonToken.BOOLEAN -> reader.nextBoolean()
            JsonToken.NULL -> { reader.nextNull(); null }
            else -> throw IllegalArgumentException("Expected JSON value at ${reader.path}")
        }
    }

    private fun obj(value: Any?, vararg fields: String): Map<String, Any?> {
        require(value is Map<*, *>) { "Expected an object" }
        val expected = fields.toSet()
        require(value.keys == expected) { "Unexpected or missing object fields" }
        @Suppress("UNCHECKED_CAST")
        return value as Map<String, Any?>
    }

    private fun text(value: Any?): String = value as? String ?: throw IllegalArgumentException("Expected a string")
    private fun optionalText(value: Any?): String? = value?.let(::text)
    private fun array(value: Any?): List<Any?> = value as? List<*> ?: throw IllegalArgumentException("Expected an array")
    private fun strings(value: Any?): List<String> = array(value).map(::text)
    private fun integer(value: Any?): Int = BigDecimal((value as? NumberToken)?.value ?: throw IllegalArgumentException("Expected a number")).intValueExact()
    private fun number(value: Any?): Double {
        val result = (value as? NumberToken)?.value?.toDouble() ?: throw IllegalArgumentException("Expected a number")
        require(result.isFinite()) { "Non-finite number" }
        return result
    }
    private inline fun <reified T : Enum<T>> enum(value: Any?): T = enumValueOf(text(value))
    private fun instant(value: Any?): Instant {
        val s = text(value)
        require(s.matches(Regex("""\d{4}-\d{2}-\d{2}[Tt]\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?(?:[Zz]|[+-](?:(?:0\d|1[0-7]):[0-5]\d|18:00))"""))) { "Invalid timestamp" }
        val parsed = OffsetDateTime.parse(s.uppercase())
        require(parsed.year >= 1) { "Invalid timestamp year" }
        return parsed.toInstant()
    }
    private fun date(value: Any?): LocalDate? = value?.let {
        val s = text(it)
        require(s.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) { "Invalid date" }
        LocalDate.parse(s).also { require(it.year >= 1) { "Invalid date year" } }
    }
    private fun time(value: Any?): LocalTime {
        val s = text(value)
        require(s.matches(Regex("""(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?"""))) { "Invalid local time" }
        return LocalTime.parse(s)
    }
    private fun coordinate(value: Any?): DatasetCoordinate {
        val o = obj(value, "latitude", "longitude")
        return DatasetCoordinate(number(o["latitude"]), number(o["longitude"]))
    }
    private fun duration(value: Any?): DatasetDuration? = value?.let {
        val o = obj(it, "seconds", "kind", "sourceIds", "explanation")
        DatasetDuration(integer(o["seconds"]), enum(o["kind"]), strings(o["sourceIds"]), optionalText(o["explanation"]))
    }
    private fun state(value: Any?): DatasetState {
        val o = obj(value, "stationId", "patternId")
        return DatasetState(text(o["stationId"]), text(o["patternId"]))
    }
    private fun window(value: Any?): DatasetServiceWindow? = value?.let {
        val o = obj(it, "start", "end")
        DatasetServiceWindow(time(o["start"]), time(o["end"]))
    }

    private fun decodeDataset(value: Any?): MetroDataset {
        val root = obj(value, "metadata", "sources", "stations", "entrances", "lines", "patterns", "rides", "transfers", "timings")
        val m = obj(root["metadata"], "schemaVersion", "datasetVersion", "generatedAt")
        val metadata = DatasetMetadata(integer(m["schemaVersion"]), text(m["datasetVersion"]), instant(m["generatedAt"]))
        val sources = array(root["sources"]).map {
            val o = obj(it, "id", "url", "license", "extractedAt")
            DatasetSource(text(o["id"]), text(o["url"]), text(o["license"]), instant(o["extractedAt"]))
        }
        val stations = array(root["stations"]).map {
            val fields = arrayOf("id", "nameFa", "nameEn", "coordinate", "status", "sourceIds")
            val hasAliases = it is Map<*, *> && it.containsKey("aliases")
            val o = obj(it, *(if (hasAliases) fields + "aliases" else fields))
            DatasetStation(text(o["id"]), text(o["nameFa"]), optionalText(o["nameEn"]), coordinate(o["coordinate"]), enum(o["status"]), strings(o["sourceIds"]), if (hasAliases) strings(o["aliases"]) else emptyList())
        }
        val entrances = array(root["entrances"]).map {
            val o = obj(it, "id", "stationId", "coordinate", "accessibility", "sourceIds")
            DatasetEntrance(text(o["id"]), text(o["stationId"]), coordinate(o["coordinate"]), enum(o["accessibility"]), strings(o["sourceIds"]))
        }
        val lines = array(root["lines"]).map {
            val o = obj(it, "id", "nameFa", "nameEn", "colorHex", "sourceIds")
            DatasetLine(text(o["id"]), text(o["nameFa"]), optionalText(o["nameEn"]), optionalText(o["colorHex"]), strings(o["sourceIds"]))
        }
        val patterns = array(root["patterns"]).map {
            val o = obj(it, "id", "lineId", "directionFa", "directionEn", "orderedStationIds", "sourceIds")
            DatasetPattern(text(o["id"]), text(o["lineId"]), optionalText(o["directionFa"]), optionalText(o["directionEn"]), strings(o["orderedStationIds"]), strings(o["sourceIds"]))
        }
        val rides = array(root["rides"]).map {
            val o = obj(it, "patternId", "fromStationId", "toStationId", "duration", "sourceIds")
            DatasetRide(text(o["patternId"]), text(o["fromStationId"]), text(o["toStationId"]), duration(o["duration"]), strings(o["sourceIds"]))
        }
        val transfers = array(root["transfers"]).map {
            val o = obj(it, "from", "to", "duration", "accessibility", "sourceIds")
            DatasetTransfer(state(o["from"]), state(o["to"]), duration(o["duration"]), enum(o["accessibility"]), strings(o["sourceIds"]))
        }
        val timings = array(root["timings"]).map {
            val o = obj(it, "patternId", "window", "headway", "validFrom", "validUntil", "sourceIds", "daysOfWeek")
            val days = o["daysOfWeek"]?.let { d ->
                val list = array(d).map { day -> enum<DayOfWeek>(day) }
                require(list.distinct().size == list.size) { "Duplicate service day" }
                list.toSet()
            }
            DatasetServiceTiming(text(o["patternId"]), window(o["window"]), duration(o["headway"]), date(o["validFrom"]), date(o["validUntil"]), strings(o["sourceIds"]), days)
        }
        return MetroDataset(metadata, sources, stations, entrances, lines, patterns, rides, transfers, timings)
    }
}
