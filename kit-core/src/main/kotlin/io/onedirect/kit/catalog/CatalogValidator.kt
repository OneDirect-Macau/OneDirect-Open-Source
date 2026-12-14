package io.onedirect.kit.catalog

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Validates the portable Transit Catalog contract and returns immutable models.
 *
 * The standard JSON Schema lives in `schemas/transit-catalog.schema.json`.
 * Runtime validation additionally enforces non-empty collections, unique IDs,
 * cross-references, finite coordinates, and ISO-8601 `meta.updatedAt`.
 */
class CatalogValidator {
    fun validate(json: String): ValidatedCatalog {
        if (json.isBlank()) {
            fail("Catalog JSON must not be blank", "$")
        }
        val root = try {
            JSONObject(json)
        } catch (error: JSONException) {
            throw CatalogValidationException("Catalog is not valid JSON", "$", error)
        }

        root.requireOnlyKeys(setOf("schemaVersion", "meta", "bus", "lrt"), "$")
        val schemaVersion = root.requireString("schemaVersion", "$.schemaVersion")
        if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            fail(
                "Unsupported schemaVersion '$schemaVersion'; expected '$SUPPORTED_SCHEMA_VERSION'",
                "$.schemaVersion",
            )
        }

        val meta = parseMeta(root.requireObject("meta", "$.meta"))
        val bus = root.requireObject("bus", "$.bus")
        bus.requireOnlyKeys(setOf("routes", "stops"), "$.bus")
        val routes = parseBusRoutes(bus.requireArray("routes", "$.bus.routes"), "$.bus.routes")
        val stops = parseBusStops(bus.requireArray("stops", "$.bus.stops"), "$.bus.stops")

        val lrt = root.requireObject("lrt", "$.lrt")
        lrt.requireOnlyKeys(setOf("lines", "stations"), "$.lrt")
        val lines = parseLrtLines(lrt.requireArray("lines", "$.lrt.lines"), "$.lrt.lines")
        val stations = parseLrtStations(
            lrt.requireArray("stations", "$.lrt.stations"),
            "$.lrt.stations",
        )

        requireNonEmpty(routes, "$.bus.routes")
        requireNonEmpty(stops, "$.bus.stops")
        requireNonEmpty(lines, "$.lrt.lines")
        requireNonEmpty(stations, "$.lrt.stations")
        requireUniqueIds(routes.map(BusRoute::id), "$.bus.routes")
        requireUniqueIds(stops.map(BusStop::id), "$.bus.stops")
        requireUniqueIds(lines.map(LrtLine::id), "$.lrt.lines")
        requireUniqueIds(stations.map(LrtStation::id), "$.lrt.stations")

        val knownRouteIds = routes.mapTo(HashSet(), BusRoute::id)
        stops.forEachIndexed { index, stop ->
            val unknown = stop.routeIds.filterNot(knownRouteIds::contains)
            if (unknown.isNotEmpty()) {
                fail(
                    "Unknown bus routeIds: ${unknown.joinToString()}",
                    "$.bus.stops[$index].routeIds",
                )
            }
        }

        val knownLineIds = lines.mapTo(HashSet(), LrtLine::id)
        stations.forEachIndexed { index, station ->
            val unknown = station.lineIds.filterNot(knownLineIds::contains)
            if (unknown.isNotEmpty()) {
                fail(
                    "Unknown LRT lineIds: ${unknown.joinToString()}",
                    "$.lrt.stations[$index].lineIds",
                )
            }
        }

        val catalog = TransitCatalog(
            schemaVersion = schemaVersion,
            meta = meta,
            busRoutes = routes,
            busStops = stops,
            lrtLines = lines,
            lrtStations = stations,
        )
        return ValidatedCatalog(catalog = catalog, json = json)
    }

    private fun parseMeta(meta: JSONObject): CatalogMeta {
        meta.requireOnlyKeys(setOf("updatedAt", "generatedAt", "sourceName"), "$.meta")
        val updatedAt = meta.requireString("updatedAt", "$.meta.updatedAt")
        val updatedInstant = parseIsoInstant(updatedAt, "$.meta.updatedAt")
        val generatedAt = meta.optionalString("generatedAt", "$.meta.generatedAt")
        if (generatedAt != null) {
            parseIsoInstant(generatedAt, "$.meta.generatedAt")
        }
        return CatalogMeta(
            updatedAt = updatedAt,
            updatedAtInstant = updatedInstant,
            generatedAt = generatedAt,
            sourceName = meta.optionalString("sourceName", "$.meta.sourceName"),
        )
    }

    private fun parseBusRoutes(array: JSONArray, path: String): List<BusRoute> {
        if (array.length() == 0) fail("Must contain at least one route", path)
        return array.objects(path).mapIndexed { index, item ->
            val itemPath = "$path[$index]"
            item.requireOnlyKeys(setOf("id", "code", "names", "color"), itemPath)
            val color = item.optionalString("color", "$itemPath.color")
            if (color != null) requireHexColor(color, "$itemPath.color")
            BusRoute(
                id = item.requireString("id", "$itemPath.id"),
                code = item.requireString("code", "$itemPath.code"),
                names = item.requireNames("names", "$itemPath.names"),
                colorHex = color,
            )
        }
    }

    private fun parseBusStops(array: JSONArray, path: String): List<BusStop> {
        if (array.length() == 0) fail("Must contain at least one bus stop", path)
        return array.objects(path).mapIndexed { index, item ->
            val itemPath = "$path[$index]"
            item.requireOnlyKeys(setOf("id", "code", "names", "position", "routeIds"), itemPath)
            val position = item.requireObject("position", "$itemPath.position")
            position.requireOnlyKeys(setOf("latitude", "longitude"), "$itemPath.position")
            val latitude = position.requireFiniteDouble("latitude", "$itemPath.position.latitude")
            val longitude = position.requireFiniteDouble("longitude", "$itemPath.position.longitude")
            if (latitude !in -90.0..90.0) {
                fail("Latitude must be within -90..90", "$itemPath.position.latitude")
            }
            if (longitude !in -180.0..180.0) {
                fail("Longitude must be within -180..180", "$itemPath.position.longitude")
            }
            BusStop(
                id = item.requireString("id", "$itemPath.id"),
                names = item.requireNames("names", "$itemPath.names"),
                latitude = latitude,
                longitude = longitude,
                routeIds = item.requireUniqueStringArray("routeIds", "$itemPath.routeIds"),
                code = item.optionalString("code", "$itemPath.code"),
            )
        }
    }

    private fun parseLrtLines(array: JSONArray, path: String): List<LrtLine> {
        if (array.length() == 0) fail("Must contain at least one LRT line", path)
        return array.objects(path).mapIndexed { index, item ->
            val itemPath = "$path[$index]"
            item.requireOnlyKeys(setOf("id", "code", "names", "color"), itemPath)
            val color = item.requireString("color", "$itemPath.color")
            requireHexColor(color, "$itemPath.color")
            LrtLine(
                id = item.requireString("id", "$itemPath.id"),
                code = item.requireString("code", "$itemPath.code"),
                names = item.requireNames("names", "$itemPath.names"),
                colorHex = color,
            )
        }
    }

    private fun parseLrtStations(array: JSONArray, path: String): List<LrtStation> {
        if (array.length() == 0) fail("Must contain at least one LRT station", path)
        return array.objects(path).mapIndexed { index, item ->
            val itemPath = "$path[$index]"
            item.requireOnlyKeys(setOf("id", "code", "names", "position", "lineIds"), itemPath)
            val position = item.requireObject("position", "$itemPath.position")
            position.requireOnlyKeys(setOf("latitude", "longitude"), "$itemPath.position")
            val latitude = position.requireFiniteDouble("latitude", "$itemPath.position.latitude")
            val longitude = position.requireFiniteDouble("longitude", "$itemPath.position.longitude")
            if (latitude !in -90.0..90.0) {
                fail("Latitude must be within -90..90", "$itemPath.position.latitude")
            }
            if (longitude !in -180.0..180.0) {
                fail("Longitude must be within -180..180", "$itemPath.position.longitude")
            }
            LrtStation(
                id = item.requireString("id", "$itemPath.id"),
                names = item.requireNames("names", "$itemPath.names"),
                latitude = latitude,
                longitude = longitude,
                lineIds = item.requireUniqueStringArray("lineIds", "$itemPath.lineIds"),
                code = item.optionalString("code", "$itemPath.code"),
            )
        }
    }

    private fun parseIsoInstant(value: String, path: String): Instant {
        return try {
            OffsetDateTime.parse(value, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant()
        } catch (error: DateTimeParseException) {
            throw CatalogValidationException(
                "Expected an ISO-8601 timestamp with an explicit UTC offset",
                path,
                error,
            )
        }
    }

    private fun requireHexColor(value: String, path: String) {
        if (!HEX_COLOR.matches(value)) {
            fail("Expected a six-digit hexadecimal color such as #1F6F8B", path)
        }
    }

    private fun requireNonEmpty(items: List<*>, path: String) {
        if (items.isEmpty()) fail("Must contain at least one item", path)
    }

    private fun requireUniqueIds(ids: List<String>, path: String) {
        val seen = HashSet<String>()
        ids.forEachIndexed { index, id ->
            if (!seen.add(id)) fail("Duplicate id '$id'", "$path[$index].id")
        }
    }

    private fun JSONObject.requireOnlyKeys(allowed: Set<String>, path: String) {
        val unknown = keys().asSequence().filterNot(allowed::contains).toList()
        if (unknown.isNotEmpty()) {
            fail("Unknown properties: ${unknown.joinToString()}", path)
        }
    }

    private fun JSONObject.requireString(key: String, path: String): String {
        val value = opt(key)
        if (value !is String || value.isBlank()) {
            fail("Expected a non-empty string", path)
        }
        return value
    }

    private fun JSONObject.optionalString(key: String, path: String): String? {
        if (!has(key)) return null
        return requireString(key, path)
    }

    private fun JSONObject.requireObject(key: String, path: String): JSONObject {
        val value = optJSONObject(key)
        if (value == null) fail("Expected an object", path)
        return value
    }

    private fun JSONObject.requireArray(key: String, path: String): JSONArray {
        val value = optJSONArray(key)
        if (value == null) fail("Expected an array", path)
        return value
    }

    private fun JSONObject.requireFiniteDouble(key: String, path: String): Double {
        val value = opt(key)
        if (value !is Number) fail("Expected a number", path)
        val result = value.toDouble()
        if (!result.isFinite()) fail("Expected a finite number", path)
        return result
    }

    private fun JSONObject.requireNames(key: String, path: String): Map<String, String> {
        val names = requireObject(key, path)
        if (names.length() == 0) fail("Expected at least one localized name", path)
        return buildMap(names.length()) {
            names.keys().forEach { locale ->
                if (locale.isBlank()) fail("Name locale must not be blank", path)
                put(locale, names.requireString(locale, "$path.$locale"))
            }
        }
    }

    private fun JSONObject.requireUniqueStringArray(key: String, path: String): List<String> {
        val array = requireArray(key, path)
        if (array.length() == 0) fail("Expected at least one id", path)
        val result = ArrayList<String>(array.length())
        val seen = HashSet<String>()
        for (index in 0 until array.length()) {
            val value = array.opt(index)
            if (value !is String || value.isBlank()) {
                fail("Expected a non-empty string id", "$path[$index]")
            }
            if (!seen.add(value)) fail("Duplicate id '$value'", "$path[$index]")
            result += value
        }
        return result
    }

    private fun JSONArray.objects(path: String): List<JSONObject> =
        List(length()) { index ->
            optJSONObject(index) ?: fail("Expected an object", "$path[$index]")
        }

    private fun fail(message: String, path: String): Nothing =
        throw CatalogValidationException(message, path)

    private companion object {
        const val SUPPORTED_SCHEMA_VERSION = "1.0"
        val HEX_COLOR = Regex("^#[0-9A-Fa-f]{6}$")
    }
}

