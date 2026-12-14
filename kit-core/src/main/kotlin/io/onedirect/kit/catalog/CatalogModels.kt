package io.onedirect.kit.catalog

import java.time.Instant

data class CatalogMeta(
    val updatedAt: String,
    val updatedAtInstant: Instant,
    val generatedAt: String? = null,
    val sourceName: String? = null,
)

data class BusRoute(
    val id: String,
    val code: String,
    val names: Map<String, String>,
    val colorHex: String? = null,
)

data class BusStop(
    val id: String,
    val names: Map<String, String>,
    val latitude: Double,
    val longitude: Double,
    val routeIds: List<String>,
    val code: String? = null,
)

data class LrtLine(
    val id: String,
    val code: String,
    val names: Map<String, String>,
    val colorHex: String,
)

data class LrtStation(
    val id: String,
    val names: Map<String, String>,
    val latitude: Double,
    val longitude: Double,
    val lineIds: List<String>,
    val code: String? = null,
)

/**
 * Validated, immutable view of a Transit Catalog document.
 */
data class TransitCatalog(
    val schemaVersion: String,
    val meta: CatalogMeta,
    val busRoutes: List<BusRoute>,
    val busStops: List<BusStop>,
    val lrtLines: List<LrtLine>,
    val lrtStations: List<LrtStation>,
)

/**
 * A catalog document that has passed structural, semantic, and timestamp checks.
 * [json] retains the validated UTF-8 JSON source for atomic cache persistence.
 */
data class ValidatedCatalog(
    val catalog: TransitCatalog,
    val json: String,
)

class CatalogValidationException(
    message: String,
    val path: String = "$",
    cause: Throwable? = null,
) : IllegalArgumentException("$path: $message", cause)

class AtomicCatalogWriteException(
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

