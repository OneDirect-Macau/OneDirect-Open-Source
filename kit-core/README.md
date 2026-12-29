<p align="right"><a href="./README.md"><strong>繁體中文</strong></a> · <a href="./README.en.md">English (UK)</a></p>

# OneDirect Kotlin Transit Kit Core

`kit-core` 是可獨立編譯嘅純 Kotlin/JVM 交通領域邏輯，唔依賴 Android、Compose、地圖 SDK 或任何網絡客戶端。宿主可以傳入自己嘅資料、時鐘、時區同幾何，再重用具確定性嘅交通演算法。

> 所有範例、坐標同時間只供測試用；真實資料接入、認證、簽章同供應商設定必須留在宿主應用程式。

## 分類模組

| Package | 職責 | 主要入口 |
| --- | --- | --- |
| `io.onedirect.kit.catalog` | 交通目錄契約、驗證、last-known-good 同步、原子快取 | `CatalogValidator`、`CatalogSynchronizer` |
| `io.onedirect.kit.cluster` | 螢幕空間站點聚合、碰撞、焦點拆分、縮放門檻 | `StationClusteringEngine`、`ClusterZoomPolicy` |
| `io.onedirect.kit.eta` | ETA 新鮮度、到站階段、hold、輪詢與批次 | `EtaFreshnessPolicy`、`EtaArrivalPolicy`、`EtaPollingPolicy` |
| `io.onedirect.kit.geo` | WGS84 坐標及 Haversine 距離 | `GeoCoordinate`、`distanceMeters` |
| `io.onedirect.kit.map` | 站點聚焦、圖層、方向站點、幾何投影／切分、視口 | `MapStopFocusController`、`RouteMapDisplayPolicy`、`MapViewportGeometry` |
| `io.onedirect.kit.motion` | 路線吸附、前向車輛運動、checkpoint 政策、時刻表列車位置 | `RoutePolyline`、`ForwardOnlyVehicleMotionEngine`、`timetableTrainsAt` |
| `io.onedirect.kit.navigation` | Haversine／BPR／EWMA／步行／轉乘保護、路線評分、行程時間 | `NavigationMath`、`journeyTimingAt` |
| `io.onedirect.kit.schedule` | 時刻表展開、跨午夜班次、grace window、去重排序 | `TimetableScheduleCalculator` |
| `io.onedirect.kit.visual` | ETA 翻頁及訊號弧嘅純幾何模型 | `EtaSignalGeometry`、`EtaFlipMotion` |

## 使用範例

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

## 驗證

```powershell
./gradlew :kit-core:test
npm run sanitize
```

需要 JDK 17 或以上。`kit-core` 係 Gradle 原始碼模組，唔係 npm workspace。
