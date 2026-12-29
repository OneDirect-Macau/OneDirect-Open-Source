<p align="right"><a href="./README.md">繁體中文</a> · <a href="./README.en.md"><strong>English (UK)</strong></a></p>

# OneDirect Kotlin Transit Kit Core

`kit-core` is a standalone pure Kotlin/JVM transit domain library. It does not depend on Android, Compose, a map SDK, or any network client. Hosts supply their own data, clocks, time zones, and geometry, then reuse deterministic transit algorithms.

> Every example, coordinate, and timestamp is fictional. Live data transport, authentication, signing, and provider configuration remain in the host application.

## Classified Modules

| Package | Responsibility | Main entry points |
| --- | --- | --- |
| `io.onedirect.kit.catalog` | Transit catalog contract, validation, last-known-good sync, atomic cache | `CatalogValidator`, `CatalogSynchronizer` |
| `io.onedirect.kit.cluster` | Screen-space station clustering, collision, focused splitting, zoom thresholds | `StationClusteringEngine`, `ClusterZoomPolicy` |
| `io.onedirect.kit.eta` | ETA freshness, arrival stages, holds, polling and batching | `EtaFreshnessPolicy`, `EtaArrivalPolicy`, `EtaPollingPolicy` |
| `io.onedirect.kit.geo` | WGS84 coordinates and Haversine distance | `GeoCoordinate`, `distanceMeters` |
| `io.onedirect.kit.map` | Stop focus, layers, direction stops, geometry projection/splitting, viewport | `MapStopFocusController`, `RouteMapDisplayPolicy`, `MapViewportGeometry` |
| `io.onedirect.kit.motion` | Route snapping, forward-only vehicle motion, checkpoint policy, timetable train positions | `RoutePolyline`, `ForwardOnlyVehicleMotionEngine`, `timetableTrainsAt` |
| `io.onedirect.kit.navigation` | Haversine/BPR/EWMA/walking/transfer protection, route scoring, journey timing | `NavigationMath`, `journeyTimingAt` |
| `io.onedirect.kit.schedule` | Timetable expansion, after-midnight trips, grace window, deduplication and ordering | `TimetableScheduleCalculator` |
| `io.onedirect.kit.visual` | Pure geometry models for ETA flip and signal arcs | `EtaSignalGeometry`, `EtaFlipMotion` |

## Example

```kotlin
import io.onedirect.kit.eta.EtaFreshnessPolicy
import io.onedirect.kit.geo.GeoCoordinate
import io.onedirect.kit.geo.distanceMeters
import io.onedirect.kit.navigation.NavigationMath

val freshness = EtaFreshnessPolicy.freshness(
    minutes = 4,
    ageSeconds = 12,
    fromCache = false,
    ttlSeconds = 15,
)

val distance = GeoCoordinate(12.0, 20.0)
    .distanceMeters(GeoCoordinate(12.01, 20.0))
val rideMinutes = NavigationMath.lrtRideMinutes(distance, stopCount = 2)
```

## Verification

```powershell
./gradlew :kit-core:test
npm run sanitize
```

JDK 17 or newer is required. `kit-core` is a Gradle source module, not an npm workspace.
