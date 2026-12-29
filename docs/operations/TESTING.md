# ✅ Testing

<p align="right">
  <a href="../README.md">Docs Index</a>
</p>

## 繁體中文

### Commands

| Command | Scope |
| --- | --- |
| `npm test` | All workspace tests |
| `npm run build` | All builds |
| `npm run sanitize` | Security scan |
| `npm run verify` | Full gate |
| `./gradlew :kit-core:test` | Kotlin core tests |
| `./gradlew :kit-compose:testDebugUnitTest` | Compose module tests |

### Test matrix

| Area | Cases |
| --- | --- |
| ETA | Duplicate arrivals、zero minute、stale、direction、stationary vehicle |
| Provider | TTL、retry、fallback、defensive copy |
| Search | Full-width input、ranking、disabled keys |
| Navigation | Direct、transfer、Haversine／BPR／EWMA、LRT headway、transfer protection、ranking、unreachable、geometry |
| Geofencing | Distance、invalid coordinate、radius |
| Map | Projection、clustering、theme |
| Kotlin ETA kit | Freshness boundaries、arrival stages、holds、polling delay／restart、request batching |
| Kotlin geo／navigation kit | Haversine、urban detour、BPR、EWMA、walking、LRT ride、transfer protection、score breakdown、journey timing |
| Kotlin map kit | Layer visibility、direction stop matching、geometry projection／split、viewport padding／fit、cluster caps |
| Kotlin motion kit | Route projection、forward-only smoothing、outlier rejection、checkpoint expiry／delay、timetable train motion |
| Kotlin schedule kit | Cross-midnight services、grace window、deduplication、invalid rows、bounded output |
| Settings spec | Hierarchy、component rhythm、theme、accessibility、public boundary |

### Fixture rules

- 全部虛構。
- 固定時間及 deterministic ordering。
- 每個 fixture 都要有 test consumer。
- 不加入 production response。

## 🇬🇧 English

Use `npm run verify` as the TypeScript quality gate. It runs sanitization, workspace builds, and all workspace unit tests. Run the Gradle tasks separately for the Kotlin kit (`:kit-core:test` and `:kit-compose:testDebugUnitTest`); JDK 17+ is required, and the Compose module also needs an Android SDK. The Kotlin core suite covers ETA freshness and arrival holds, polling batches, geospatial distance, routing maths, route projection and splitting, vehicle checkpoint policy, timetable motion, and cross-midnight schedule expansion.

TypeScript tests cover ETA boundaries, provider caching and fallback, search normalization, navigation direct and transfer journeys, geofencing, map helpers, direction-aware route display, unimpeded viewport geometry, continuity-aware route projection, and forward-only vehicle motion. Fixtures remain fictional and deterministic.
