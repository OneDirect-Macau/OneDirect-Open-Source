package io.onedirect.kit.cluster

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationClusteringEngineTest {
    private val busCover = MarkerCoverSpec(
        widthPx = 84.0,
        heightPx = 82.0,
        anchorYFraction = 53.0 / 82.0,
    )

    @Test
    fun `overlapping marker boxes merge while touching edges stay separate`() {
        val overlapping = listOf(
            ProjectedStation("a", ScreenPoint(0.0, 0.0)),
            ProjectedStation("b", ScreenPoint(30.0, 0.0)),
            ProjectedStation("c", ScreenPoint(220.0, 0.0)),
        )
        val clusters = StationClusteringEngine.clusterByMarkerOverlap(overlapping, busCover)
            .sortedByDescending { it.items.size }

        assertEquals(listOf(2, 1), clusters.map { it.items.size })
        assertEquals(listOf("a", "b"), clusters.first().items)
        assertEquals("a", clusters.first().representativeItem)
        assertEquals(ScreenPoint(15.0, 0.0), clusters.first().screenCenter)

        val touching = listOf(
            ProjectedStation("a", ScreenPoint(0.0, 0.0)),
            ProjectedStation("b", ScreenPoint(84.0, 0.0)),
        )
        val touchingClusters =
            StationClusteringEngine.clusterByMarkerOverlap(touching, busCover)
        assertEquals(listOf(1, 1), touchingClusters.map { it.items.size })
    }

    @Test
    fun `overlap chains form connected components without blind spots`() {
        val stations = (0 until 200).map { index ->
            ProjectedStation(
                item = index,
                point = ScreenPoint(
                    x = (index % 20) * 10.0,
                    y = (index / 20) * 10.0,
                ),
            )
        }

        val clusters = StationClusteringEngine.clusterByMarkerOverlap(stations, busCover)

        assertEquals(1, clusters.size)
        assertEquals(stations.map { it.item }.sorted(), clusters.single().items.sorted())
    }

    @Test
    fun `dense fully covered stations remain exactly once in one cluster`() {
        val stations = (0 until 600).map { index ->
            ProjectedStation(index, ScreenPoint(100.0, 100.0))
        }

        val clusters = StationClusteringEngine.clusterByMarkerOverlap(stations, busCover)

        assertEquals(1, clusters.size)
        assertEquals(600, clusters.single().items.size)
        assertEquals(stations.map { it.item }.sorted(), clusters.single().items.sorted())
    }

    @Test
    fun `rendered cluster boxes can merge neighbouring local clusters`() {
        val stations = listOf(
            ProjectedStation("a", ScreenPoint(0.0, 0.0)),
            ProjectedStation("b", ScreenPoint(20.0, 0.0)),
            ProjectedStation("c", ScreenPoint(160.0, 0.0)),
            ProjectedStation("d", ScreenPoint(180.0, 0.0)),
        )
        val stationCover = MarkerCoverSpec(50.0, 40.0, 0.5)
        val clusterCover = MarkerCoverSpec(180.0, 80.0, 0.5)

        val clusters = StationClusteringEngine.clusterByMarkerOverlap(
            stations = stations,
            markerCover = stationCover,
            clusterCover = clusterCover,
        )

        assertEquals(1, clusters.size)
        assertEquals(listOf("a", "b", "c", "d"), clusters.single().items.sorted())
    }

    @Test
    fun `screen distance clustering uses a strict threshold`() {
        val stations = listOf(
            ProjectedStation("a", ScreenPoint(0.0, 0.0)),
            ProjectedStation("b", ScreenPoint(9.0, 0.0)),
        )

        assertTrue(StationClusteringEngine.hasOverlappingStations(stations, 10.0))
        assertFalse(StationClusteringEngine.hasOverlappingStations(stations, 9.0))
    }

    @Test
    fun `planner splits markers at the exact continuous zoom boundary`() {
        data class Stop(val id: String, val coordinate: GeoCoordinate)

        val center = GeoCoordinate(22.15, 113.55)
        val stops = listOf(
            Stop("west", center.copy(longitude = center.longitude - 0.000255)),
            Stop("east", center.copy(longitude = center.longitude + 0.000255)),
        )
        val planner = StationViewportPlanner(stops, Stop::coordinate)
        val viewport = ScreenViewport(1080.0, 2400.0)
        val cover = MarkerCoverSpec(96.0, 62.0, 20.0 / 62.0)

        val overlapping = planner.planByMarkerOverlap(
            camera = MarkerCameraSnapshot(center, zoom = 17.0),
            viewport = viewport,
            markerCover = cover,
        )
        val separated = planner.planByMarkerOverlap(
            camera = MarkerCameraSnapshot(center, zoom = 17.05),
            viewport = viewport,
            markerCover = cover,
        )

        assertEquals(listOf(2), overlapping.clusters.map { it.items.size })
        assertEquals(listOf(1, 1), separated.clusters.map { it.items.size })
        assertEquals(
            listOf("east", "west"),
            separated.individualStations.map(Stop::id).sorted(),
        )
    }

    @Test
    fun `marker cover visible at the viewport edge is not filtered out`() {
        data class Stop(val id: String, val coordinate: GeoCoordinate)

        val center = GeoCoordinate(22.15, 113.55)
        val zoom = 18.0
        val worldSize = 512.0 * Math.pow(2.0, zoom)
        val stop = Stop(
            id = "edge",
            coordinate = center.copy(
                longitude = center.longitude + (540.0 / worldSize) * 360.0,
            ),
        )
        val plan = StationViewportPlanner(listOf(stop), Stop::coordinate)
            .planByMarkerOverlap(
                camera = MarkerCameraSnapshot(center, zoom),
                viewport = ScreenViewport(1000.0, 800.0),
                markerCover = MarkerCoverSpec(96.0, 62.0, 20.0 / 62.0),
            )

        assertEquals(listOf("edge"), plan.visibleStations.map { it.item.id })
        assertEquals(listOf("edge"), plan.individualStations.map(Stop::id))
    }

    @Test
    fun `focused station splits out without dropping other members`() {
        val plan = StationViewportPlan(
            visibleStations = listOf(
                ProjectedStation("a", ScreenPoint(0.0, 0.0)),
                ProjectedStation("b", ScreenPoint(20.0, 0.0)),
                ProjectedStation("c", ScreenPoint(40.0, 0.0)),
            ),
            clusters = listOf(
                StationCluster(
                    items = listOf("a", "b", "c"),
                    representativeItem = "a",
                    screenCenter = ScreenPoint(20.0, 0.0),
                ),
            ),
            individualStations = emptyList(),
            hasOverlap = true,
        )

        val focused = plan.renderWithFocusedStation("a", idOf = { it })

        assertEquals(listOf("a"), focused.individualStations)
        assertEquals(listOf(listOf("b", "c")), focused.clusters.map { it.items })
        assertEquals(
            listOf("a", "b", "c"),
            (focused.individualStations + focused.clusters.flatMap { it.items }).sorted(),
        )
    }

    @Test
    fun `bus cluster presents count label and can switch to transit icon`() {
        val busCluster = StationCluster(
            items = listOf("a", "b", "c"),
            representativeItem = "a",
            screenCenter = ScreenPoint(10.0, 10.0),
        )
        val defaultPresenter = ClusterMarkerPresenter()
        val label = defaultPresenter.present(busCluster) { TransitKind.BUS }
        assertEquals(
            ClusterMarkerPresentation.BusStopCount(
                count = 3,
                label = "3個巴士站牌",
            ),
            label,
        )
        assertEquals("99+", busClusterBadgeText(120))

        val iconPresenter = ClusterMarkerPresenter(
            ClusterPresentationConfig(showBusStopCountLabel = false),
        )
        assertEquals(
            ClusterMarkerPresentation.TransitIcon(TransitKind.BUS, 3),
            iconPresenter.present(busCluster) { TransitKind.BUS },
        )
    }

    @Test
    fun `rail and mixed clusters use LRT icon while singles keep their own icon`() {
        val presenter = ClusterMarkerPresenter()
        val lrtCluster = StationCluster(
            items = listOf("rail-1", "rail-2"),
            representativeItem = "rail-1",
            screenCenter = ScreenPoint(0.0, 0.0),
        )
        assertEquals(
            ClusterMarkerPresentation.TransitIcon(TransitKind.LRT, 2),
            presenter.present(lrtCluster) { TransitKind.LRT },
        )

        val mixed = StationCluster(
            items = listOf("bus-1", "rail-1"),
            representativeItem = "bus-1",
            screenCenter = ScreenPoint(0.0, 0.0),
        )
        assertEquals(
            ClusterMarkerPresentation.TransitIcon(TransitKind.LRT, 2),
            presenter.present(mixed) { id ->
                if (id.startsWith("rail")) TransitKind.LRT else TransitKind.BUS
            },
        )

        val single = StationCluster(
            items = listOf("bus-1"),
            representativeItem = "bus-1",
            screenCenter = ScreenPoint(0.0, 0.0),
        )
        assertEquals(
            ClusterMarkerPresentation.Single(TransitKind.BUS),
            presenter.present(single) { TransitKind.BUS },
        )
    }

    @Test
    fun `LRT marker colliding with a bus obstacle is hidden`() {
        val cover = MarkerCoverSpec(100.0, 80.0, 0.5)
        val covered = StationClusteringEngine.placeNonOverlappingMarkers(
            candidates = listOf(
                ProjectedStation("covered", ScreenPoint(0.0, 0.0)),
                ProjectedStation("clear", ScreenPoint(180.0, 0.0)),
            ),
            coverOf = { cover },
            obstacles = listOf(cover.boundsAt(ScreenPoint(10.0, 0.0))),
        )

        assertEquals(listOf("clear"), covered.map { it.item })
    }

    @Test
    fun `screen distance clusters cap each local group without transitive growth`() {
        val stations = (0 until 9).map { index ->
            ProjectedStation(index, ScreenPoint(index * 8.0, 0.0))
        }

        val clusters = StationClusteringEngine.clusterByScreenDistance(
            stations = stations,
            thresholdPx = 40.0,
            maxClusterSize = 3,
        )

        assertEquals(listOf(3, 3, 3), clusters.map { it.items.size })
        assertEquals(
            (0 until 9).toList(),
            clusters.flatMap { it.items }.sorted(),
        )
        assertTrue(clusters.all { it.items.size <= 3 })
    }

    @Test
    fun `viewport planner forwards cluster cap and opens markers at zoom threshold`() {
        data class Stop(val id: String, val coordinate: GeoCoordinate)

        val center = GeoCoordinate(12.0, 20.0)
        val stops = (0 until 6).map { index ->
            Stop(
                id = "s$index",
                coordinate = center.copy(
                    longitude = center.longitude + index * 0.00003,
                ),
            )
        }
        val planner = StationViewportPlanner(stops, Stop::coordinate)
        val viewport = ScreenViewport(1000.0, 800.0)
        val policy = ClusterZoomPolicy()

        val clustered = planner.plan(
            camera = MarkerCameraSnapshot(center, zoom = 14.0),
            viewport = viewport,
            clusterThresholdPx = policy.radiusAt(14.0),
            maxClusterSize = policy.maxClusterSize,
        )
        assertEquals(listOf(3, 3), clustered.clusters.map { it.items.size })

        val opened = planner.plan(
            camera = MarkerCameraSnapshot(center, zoom = 15.0),
            viewport = viewport,
            clusterThresholdPx = policy.radiusAt(15.0),
            maxClusterSize = policy.maxClusterSize,
        )
        assertEquals(List(6) { 1 }, opened.clusters.map { it.items.size })
    }

    @Test
    fun `default zoom policy opens markers at fifteen and caps clusters at three`() {
        val policy = ClusterZoomPolicy()

        assertEquals(42.0, policy.radiusAt(13.6), 0.0)
        assertEquals(42.0, policy.radiusAt(14.99), 0.0)
        assertEquals(0.0, policy.radiusAt(15.0), 0.0)
        assertEquals(0.0, policy.radiusAt(Double.NaN), 0.0)
        assertEquals(3, policy.maxClusterSize)
    }
}
