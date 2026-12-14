package io.onedirect.kit.geo

/**
 * A map-engine-independent WGS84 latitude/longitude pair.
 */
data class GeoCoordinate(
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "Latitude must be finite and within -90..90 degrees"
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "Longitude must be finite and within -180..180 degrees"
        }
    }
}

