package io.onedirect.kit.cluster

/**
 * Zoom-aware local clustering defaults for transit stop markers.
 *
 * Clusters remain small and local by default. Once [openAtZoom] is reached,
 * callers can render every stop individually.
 */
data class ClusterZoomPolicy(
    val radiusPx: Double = 42.0,
    val openAtZoom: Double = 15.0,
    val maxClusterSize: Int = 3,
) {
    init {
        require(radiusPx.isFinite() && radiusPx > 0.0) {
            "radiusPx must be positive and finite"
        }
        require(openAtZoom.isFinite()) { "openAtZoom must be finite" }
        require(maxClusterSize >= 1) { "maxClusterSize must be at least 1" }
    }

    /** Returns the screen-space clustering radius, or 0 when markers should open. */
    fun radiusAt(zoom: Double): Double =
        if (!zoom.isFinite() || zoom >= openAtZoom) 0.0 else radiusPx
}
