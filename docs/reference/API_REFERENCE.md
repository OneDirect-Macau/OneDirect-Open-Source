# 🔌 API Reference

<p align="right">
  <a href="../README.md">Docs Index</a>
</p>

## 繁體中文

### 01 Bus ETA Engine

```ts
import {
  deriveEtaState,
  estimateSnapshotArrivals,
  matchLiveRoute,
  parseEtaPayload,
} from "@onedirect/bus-eta-engine";
```

主要 output：`EtaSnapshot`、`EtaState`、`DirectionMatch`、`StopArrivalEstimate[]`。

### 02 Data Fetcher & Provider Layer

```ts
import {
  CachedDataProvider,
  FallbackDataProvider,
  MockDataProvider,
  TtlCache,
  withRetry,
} from "@onedirect/data-fetcher-provider-layer";
```

主要 exports：`DataProvider`、mock fixtures、cache、retry、fallback。

### 03 Smart Transit Search Keyboard

```ts
import {
  SmartTransitSearchController,
  buildKeyAvailability,
  createSearchIndex,
  searchTransit,
} from "@onedirect/smart-transit-search-keyboard";
```

主要 output：`SearchCandidate`、`SearchResult[]`、`KeyboardState`。

### 04 Transit Navigation

```ts
import {
  bprSpeedKmh,
  calculateJourneyOptions,
  congestionRatio,
  feasibleTransferWaitMinutes,
  findBestJourney,
  haversineMeters,
  lrtRideMinutes,
  prepareJourneyGeometry,
  routeScore,
  segmentTravelSeconds,
  walkingMinutes,
} from "@onedirect/transit-navigation";
```

主要 output：`TransitService`、`JourneyOption`、`JourneyLeg`。純數學公式獨立 export，方便 backend、benchmark 及單元測試重用。

### Auxiliary Modules

- `@onedirect/geofencing-engine`
- `@onedirect/map-viewport-ui`

### Android Transit Kit（Kotlin）

`kit-core` 與 `kit-compose` 是 Gradle 原始碼套件，不是 npm workspace。它們提供不依賴特定地圖 SDK 的 Kotlin 純邏輯與 Compose 元件：

```kotlin
import io.onedirect.kit.cluster.ClusterZoomPolicy
import io.onedirect.kit.cluster.StationViewportPlanner
import io.onedirect.kit.eta.EtaFreshnessPolicy
import io.onedirect.kit.eta.etaArrivalStage
import io.onedirect.kit.eta.etaRequestBatches
import io.onedirect.kit.geo.distanceMeters
import io.onedirect.kit.map.MapDisplaySelection
import io.onedirect.kit.map.fitBoundsToViewport
import io.onedirect.kit.map.mapLayerVisibility
import io.onedirect.kit.map.matchRouteStopForDirection
import io.onedirect.kit.map.routePreviewStops
import io.onedirect.kit.map.splitRouteGeometryAt
import io.onedirect.kit.motion.ForwardOnlyVehicleMotionEngine
import io.onedirect.kit.motion.RoutePolyline
import io.onedirect.kit.motion.resolveVehicleHeadingDegrees
import io.onedirect.kit.motion.timetableTrainsAt
import io.onedirect.kit.navigation.NavigationMath
import io.onedirect.kit.navigation.journeyTimingAt
import io.onedirect.kit.schedule.TimetableScheduleCalculator
```

- `io.onedirect.kit.cluster`：螢幕空間聚合、本地聚合大小上限、縮放開啟門檻、標記碰撞與焦點拆分。
- `io.onedirect.kit.eta`：ETA 新鮮度、到站階段、hold、輪詢間隔、session key 及有界批次。
- `io.onedirect.kit.geo`：WGS84 坐標及 Haversine 距離。
- `io.onedirect.kit.map`：站點聚焦控制器、方向站點配對、圖層可見性、幾何投影／切分、遮蔽區 `padding`、視口 fit 及 Mercator 螢幕投影。
- `io.onedirect.kit.motion`：連續路線吸附、相鄰去回程分支區分、checkpoint 到期／輪詢政策、速度與轉向平滑、單調前進插值及時刻表列車位置。
- `io.onedirect.kit.navigation`：Haversine／BPR／EWMA／步行／轉乘保護、多目標路線評分及可注入時區嘅行程時間。
- `io.onedirect.kit.schedule`：時刻表展開、跨午夜班次、grace window、去重及排序。
- `kit-compose`：`EtaFlipCounter` 及 `EtaSignalWave`；純運動與幾何模型仍留在 `kit-core`，方便非 Compose 宿主重用。

通用設定頁資訊架構與元件規範見 [設定介面規範](./SETTINGS_UI_GUIDELINES.md)。

## 🇬🇧 English

This page summarizes the public entry points for the four core packages. Detailed behavior, edge cases, and provider integration examples live in each package’s bilingual README.

The ETA engine exports parsing, state, direction matching, and arrival estimation. The provider layer exports the contract, mock data, wrappers, cache, and retry. Search exports index creation, ranking, controller state, and key availability. Navigation exports network construction, journey planning, Haversine/BPR/EWMA/LRT math, missed-transfer protection, multi-objective ranking, and geometry preparation.

### Android Transit Kit (Kotlin)

`kit-core` and `kit-compose` are Gradle source modules rather than npm workspaces. They provide map-SDK-independent Kotlin logic and Compose components:

- `io.onedirect.kit.cluster`: screen-space clustering, local size caps, zoom thresholds, collision handling, and focused-marker splitting.
- `io.onedirect.kit.eta`: ETA freshness, arrival stages, holds, polling intervals, session keys, and bounded request batches.
- `io.onedirect.kit.geo`: WGS84 coordinates and Haversine distance.
- `io.onedirect.kit.map`: stop focus control, direction stop matching, layer visibility, geometry projection/splitting, unobscured viewport padding, viewport fitting, and Mercator screen projection.
- `io.onedirect.kit.motion`: continuity-aware route projection, outbound/return arm separation, checkpoint expiry/polling policy, speed and heading smoothing, forward-only interpolation, and timetable train positions.
- `io.onedirect.kit.navigation`: Haversine/BPR/EWMA/walking/transfer protection, multi-objective route scoring, and zone-aware journey timing.
- `io.onedirect.kit.schedule`: timetable expansion, after-midnight services, grace windows, deduplication, and ordering.
- `kit-compose`: `EtaFlipCounter` and `EtaSignalWave`. Pure motion and geometry remain in `kit-core` for non-Compose hosts.

See [Settings UI Guidelines](./SETTINGS_UI_GUIDELINES.md) for the shared settings information architecture and component rules.
