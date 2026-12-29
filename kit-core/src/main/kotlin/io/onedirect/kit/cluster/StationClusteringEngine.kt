package io.onedirect.kit.cluster

import io.onedirect.kit.geo.GeoCoordinate

/**
 * Pure screen-space marker clustering. It has no dependency on a map SDK.
 */
object StationClusteringEngine {
    fun <T> clusterByScreenDistance(
        stations: List<ProjectedStation<T>>,
        thresholdPx: Double,
        maxClusterSize: Int = Int.MAX_VALUE,
    ): List<StationCluster<T>> {
        if (stations.isEmpty()) return emptyList()
        if (thresholdPx <= 0.0) {
            return stations.map { station ->
                StationCluster(
                    items = listOf(station.item),
                    representativeItem = station.item,
                    screenCenter = station.point,
                )
            }
        }

        val thresholdSquared = thresholdPx * thresholdPx
        val clusterLimit = maxClusterSize.coerceAtLeast(1)
        val unassigned = stations.indices.toMutableSet()
        val result = mutableListOf<StationCluster<T>>()
        while (unassigned.isNotEmpty()) {
            var seed = -1
            var bestNeighborCount = -1
            unassigned.forEach { candidate ->
                val neighborCount = unassigned.count { other ->
                    stations[candidate].point.distanceSquaredTo(stations[other].point) <
                        thresholdSquared
                }
                if (neighborCount > bestNeighborCount) {
                    bestNeighborCount = neighborCount
                    seed = candidate
                }
            }
            // Group a seed with its nearest direct neighbours only. Capping
            // local cluster size prevents dense stop networks from chaining
            // into one unreadably large cluster.
            val selectedMembers = unassigned
                .filter { candidate ->
                    stations[seed].point.distanceSquaredTo(stations[candidate].point) <
                        thresholdSquared
                }
                .sortedWith(
                    compareBy<Int> { candidate ->
                        stations[seed].point.distanceSquaredTo(stations[candidate].point)
                    }.thenBy { it },
                )
                .take(clusterLimit)
            val members = selectedMembers.sorted()
            unassigned.removeAll(members.toSet())
            val representative = stations[seed]
            result += StationCluster(
                items = members.map { stations[it].item },
                representativeItem = representative.item,
                screenCenter = members.map { stations[it].point }.averagePoint(),
            )
        }
        return result
    }

    /**
     * Merges overlap-connected marker boxes, then repeats using rendered
     * cluster boxes until no additional cluster-level collisions remain.
     */
    fun <T> clusterByMarkerOverlap(
        stations: List<ProjectedStation<T>>,
        markerCover: MarkerCoverSpec,
        clusterCover: MarkerCoverSpec = markerCover,
    ): List<StationCluster<T>> {
        if (stations.isEmpty()) return emptyList()
        val points = stations.map { it.point }
        val coverBounds = points.map(markerCover::boundsAt)
        var components = overlapComponents(
            points = points,
            bounds = coverBounds,
        )
        while (components.size > 1) {
            val centers = components.map { members ->
                members.map { points[it] }.averagePoint()
            }
            val clusterBounds = centers.map(clusterCover::boundsAt)
            val merged = overlapComponents(centers, clusterBounds)
            if (merged.size == components.size) break
            components = merged
                .map { component -> component.flatMap(components::get).sorted() }
                .sortedBy { it.first() }
        }
        return components.map { members ->
            StationCluster(
                items = members.map { stations[it].item },
                representativeItem = stations[members.first()].item,
                screenCenter = members.map { points[it] }.averagePoint(),
            )
        }
    }

    fun <T> hasOverlappingStations(
        stations: List<ProjectedStation<T>>,
        thresholdPx: Double,
    ): Boolean = clusterByScreenDistance(stations, thresholdPx).any { it.items.size >= 2 }

    /**
     * Greedily accepts non-overlapping LRT markers while respecting higher
     * priority bus obstacles and previously accepted LRT markers.
     */
    fun <T> placeNonOverlappingMarkers(
        candidates: List<ProjectedStation<T>>,
        coverOf: (T) -> MarkerCoverSpec,
        obstacles: List<ScreenRect>,
    ): List<ProjectedStation<T>> {
        val acceptedBounds = ArrayList<ScreenRect>(candidates.size)
        acceptedBounds += obstacles
        return buildList {
            candidates.forEach { candidate ->
                val bounds = coverOf(candidate.item).boundsAt(candidate.point)
                if (acceptedBounds.none(bounds::intersects)) {
                    acceptedBounds += bounds
                    add(candidate)
                }
            }
        }
    }

    fun <T> markerObstacles(
        individualItems: List<T>,
        clusters: List<StationCluster<T>>,
        projectedById: Map<String, ProjectedStation<T>>,
        idOf: (T) -> String,
        individualCover: MarkerCoverSpec,
        clusterCover: MarkerCoverSpec,
    ): List<ScreenRect> = buildList {
        individualItems.forEach { item ->
            projectedById[idOf(item)]?.point?.let { point ->
                add(individualCover.boundsAt(point))
            }
        }
        clusters.forEach { cluster ->
            add(clusterCover.boundsAt(cluster.screenCenter))
        }
    }
}

/**
 * Caches viewport plans while recalculating from continuous zoom and camera
 * values. No quantized zoom buckets are used, so marker collisions split at the
 * exact pixel boundary.
 */
class StationViewportPlanner<T>(
    items: List<T>,
    private val coordinateOf: (T) -> GeoCoordinate,
    private val maxCachedPlans: Int = 24,
) {
    private data class IndexedStation<T>(
        val item: T,
        val worldX: Double,
        val worldY: Double,
    )

    private data class PlanKey(
        val camera: MarkerCameraSnapshot,
        val viewport: ScreenViewport,
        val rule: ClusterRule,
    )

    private sealed interface ClusterRule {
        data class ScreenDistance(
            val thresholdPx: Double,
            val maxClusterSize: Int,
        ) : ClusterRule

        data class MarkerCover(
            val stationSpec: MarkerCoverSpec,
            val clusterSpec: MarkerCoverSpec,
        ) : ClusterRule
    }

    init {
        require(maxCachedPlans >= 0) { "maxCachedPlans must not be negative" }
    }

    private val indexedStations = items.map { item ->
        val coordinate = coordinateOf(item)
        IndexedStation(
            item = item,
            worldX = coordinate.worldX(),
            worldY = coordinate.worldY(),
        )
    }

    private val planCache = object : LinkedHashMap<PlanKey, StationViewportPlan<T>>(
        maxCachedPlans.coerceAtLeast(1),
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<PlanKey, StationViewportPlan<T>>,
        ): Boolean = size > maxCachedPlans
    }

    fun plan(
        camera: MarkerCameraSnapshot,
        viewport: ScreenViewport,
        clusterThresholdPx: Double,
        maxClusterSize: Int = Int.MAX_VALUE,
    ): StationViewportPlan<T> = plan(
        camera = camera,
        viewport = viewport,
        rule = ClusterRule.ScreenDistance(
            thresholdPx = clusterThresholdPx,
            maxClusterSize = maxClusterSize.coerceAtLeast(1),
        ),
    )

    fun planByMarkerOverlap(
        camera: MarkerCameraSnapshot,
        viewport: ScreenViewport,
        markerCover: MarkerCoverSpec,
        clusterCover: MarkerCoverSpec = markerCover,
    ): StationViewportPlan<T> = plan(
        camera = camera,
        viewport = viewport,
        rule = ClusterRule.MarkerCover(
            stationSpec = markerCover,
            clusterSpec = clusterCover,
        ),
    )

    private fun plan(
        camera: MarkerCameraSnapshot,
        viewport: ScreenViewport,
        rule: ClusterRule,
    ): StationViewportPlan<T> {
        if (viewport.widthPx <= 0.0 || viewport.heightPx <= 0.0) {
            return StationViewportPlan.empty()
        }
        val key = PlanKey(camera, viewport, rule)
        synchronized(planCache) {
            planCache[key]?.let { return it }
        }

        val visible = indexedStations
            .map { station ->
                ProjectedStation(
                    item = station.item,
                    point = station.toScreenPoint(camera, viewport),
                )
            }
            .filter { station ->
                when (rule) {
                    is ClusterRule.ScreenDistance -> viewport.contains(station.point)
                    is ClusterRule.MarkerCover ->
                        rule.stationSpec.boundsAt(station.point).intersects(viewport.bounds)
                }
            }
        val clusters = when (rule) {
            is ClusterRule.ScreenDistance ->
                StationClusteringEngine.clusterByScreenDistance(
                    stations = visible,
                    thresholdPx = rule.thresholdPx,
                    maxClusterSize = rule.maxClusterSize,
                )

            is ClusterRule.MarkerCover ->
                StationClusteringEngine.clusterByMarkerOverlap(
                    stations = visible,
                    markerCover = rule.stationSpec,
                    clusterCover = rule.clusterSpec,
                )
        }
        val result = StationViewportPlan(
            visibleStations = visible,
            clusters = clusters,
            individualStations = clusters
                .filter { it.items.size == 1 }
                .flatMap { it.items },
            hasOverlap = clusters.any { it.items.size >= 2 },
        )
        synchronized(planCache) {
            planCache[key] = result
        }
        return result
    }

    private fun IndexedStation<T>.toScreenPoint(
        camera: MarkerCameraSnapshot,
        viewport: ScreenViewport,
    ): ScreenPoint {
        val worldSize = worldSize(camera.zoom)
        var deltaX = worldX - camera.center.worldX()
        if (deltaX > 0.5) deltaX -= 1.0
        if (deltaX < -0.5) deltaX += 1.0
        val deltaY = worldY - camera.center.worldY()
        return ScreenPoint(
            x = viewport.widthPx / 2.0 + deltaX * worldSize,
            y = viewport.heightPx / 2.0 + deltaY * worldSize,
        )
    }
}

private fun ScreenPoint.distanceSquaredTo(other: ScreenPoint): Double {
    val deltaX = x - other.x
    val deltaY = y - other.y
    return deltaX * deltaX + deltaY * deltaY
}

private fun overlapComponents(
    points: List<ScreenPoint>,
    bounds: List<ScreenRect>,
): List<List<Int>> {
    if (points.isEmpty()) return emptyList()
    val parent = IntArray(points.size) { it }

    fun find(index: Int): Int {
        var root = index
        while (parent[root] != root) root = parent[root]
        var current = index
        while (parent[current] != current) {
            val next = parent[current]
            parent[current] = root
            current = next
        }
        return root
    }

    fun union(first: Int, second: Int) {
        val firstRoot = find(first)
        val secondRoot = find(second)
        if (firstRoot != secondRoot) parent[secondRoot] = firstRoot
    }

    for (first in points.indices) {
        for (second in first + 1 until points.size) {
            if (bounds[first].intersects(bounds[second])) {
                union(first, second)
            }
        }
    }

    return points.indices
        .groupBy(::find)
        .values
        .map { members -> members.sorted() }
        .sortedBy { it.first() }
}

private fun worldSize(zoom: Double): Double = 512.0 * Math.pow(2.0, zoom)

private fun GeoCoordinate.worldX(): Double = (longitude + 180.0) / 360.0

private fun GeoCoordinate.worldY(): Double {
    val latitudeRadians =
        latitude.coerceIn(-85.05112878, 85.05112878) * Math.PI / 180.0
    return 0.5 - kotlin.math.ln(
        (1.0 + kotlin.math.sin(latitudeRadians)) /
            (1.0 - kotlin.math.sin(latitudeRadians)),
    ) / (4.0 * Math.PI)
}

