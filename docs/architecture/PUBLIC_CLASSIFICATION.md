# 🗂️ Public Source Classification

<p align="right">
  <a href="../README.md">Docs Index</a> · <a href="./MODULE_BOUNDARIES.md">Module Boundaries</a>
</p>

## 繁體中文

每次由私人產品同步技術至公開 repo，必須先逐項分類。技術只有符合單一擁有者、可獨立測試、無真實運作資料及無宿主憑證，才可進入公開樹。

### 納入分類

| 分類 | 放進哪裡 | 可公開內容 |
| --- | --- | --- |
| 巴士 ETA、方向配對、到站估算 | `packages/core/bus-eta-engine`；Kotlin 放 `kit-core/.../eta` | 解析器、狀態機、估算、測試 |
| 共用契約、模擬、快取、重試、備援 | `packages/core/data-fetcher-provider-layer` | 類型契約、包裝器、虛構 fixtures |
| 搜尋、排序、補全、鍵盤 | `packages/core/smart-transit-search-keyboard` | 正規化、排序、鍵盤模型 |
| 路網、行程、轉乘、導航數學 | `packages/core/transit-navigation`；Kotlin 放 `kit-core/.../navigation` | 純演算法、費用分解、測試 |
| 地理圍欄、可選地圖工具、示範 | `packages/auxiliary` | 距離、聚合、主題、整合示範 |
| Android 可重用純 Kotlin 邏輯 | `kit-core` 的 `catalog`、`cluster`、`eta`、`geo`、`map`、`motion`、`navigation`、`schedule`、`visual` | 無 Android／SDK 依賴、可注入時鐘及資料 |
| Compose 通用呈現 | `kit-compose` | 無產品文案、無網絡、無憑證的元件 |
| 契約與虛構樣本 | `schemas`、`samples` | 虛構資料、結構驗證 |
| 規則、驗證與文件 | `scripts`、`.github`、`docs`、`assets/readme` | 掃描器、CI、雙語文件 |

### 必須排除

以下內容不可用改名、註解、測試 fixture 或文件範例方式帶入公開 repo：

- 真實 API client、request signing、非公開 endpoint、host、IP、signed header、User-Agent 或反機器人邏輯。
- Token、密碼、金鑰、Cookie、Service Role Key、JWT、keystore、`local.properties`、簽名檔或 CI secret。
- 帳戶登入、商業交易、商品目錄、購買憑證驗證、訂閱或結帳狀態。
- 使用者位置、裝置識別、問卷／回饋、分析事件、Crash log 或個人資料。
- 真實站點、路線、車輛、班次 payload、營運商規則、生產坐標、內部資產路徑或 3D 模型二進位檔。
- Android／iOS app shell、畫面截圖、錄影、debug XML、APK／IPA、資料庫 migration 或管理腳本。
- 任何不能由虛構資料重現或不能公開再授權的內容。

### 同步檢查清單

1. 為每項技術選定唯一 module。
2. 將外部資料改為注入型別，移除供應商名稱與運作常數。
3. 以虛構資料重寫 fixtures 及 tests。
4. 同步 `README.md`、`README.en.md`、API 參考及 changelog。
5. 執行 `npm run verify`、Kotlin tests 及 `npm run sanitize`。
6. 檢查 staged diff 沒有真實資料、註解來源路徑或未使用二進位檔。

相關規則見 [AGENTS.md](../../AGENTS.md) 及 [SECURITY.md](../../SECURITY.md)。

## 🇬🇧 English

Every sync from a private product into this public repository must classify each item first. Technology may enter the public tree only when it has one owner, can be tested independently, and contains no live operational data or host credentials.

### Included categories

| Category | Destination | Public content |
| --- | --- | --- |
| Bus ETA, direction matching, arrival estimation | `packages/core/bus-eta-engine`; Kotlin in `kit-core/.../eta` | Parsers, state machines, estimators, tests |
| Shared contracts, mocks, cache, retry, fallback | `packages/core/data-fetcher-provider-layer` | Typed contracts, wrappers, fictional fixtures |
| Search, ranking, completion, keyboard | `packages/core/smart-transit-search-keyboard` | Normalisation, ranking, keyboard model |
| Network, journeys, transfers, routing maths | `packages/core/transit-navigation`; Kotlin in `kit-core/.../navigation` | Pure algorithms, score breakdown, tests |
| Geofencing, optional map helpers, demo | `packages/auxiliary` | Distance, clustering, theme, integration demo |
| Reusable pure Kotlin logic for Android | `kit-core` packages `catalog`, `cluster`, `eta`, `geo`, `map`, `motion`, `navigation`, `schedule`, `visual` | No Android/SDK dependency; injectable clocks and data |
| Generic Compose presentation | `kit-compose` | Components with no product copy, networking or credentials |
| Contracts and fictional samples | `schemas`, `samples` | Fictional data and structural validation |
| Policy, verification and documentation | `scripts`, `.github`, `docs`, `assets/readme` | Scanner, CI, bilingual documentation |

### Excluded categories

Never import the following through renaming, comments, test fixtures, or documentation examples:

- Real API clients, request signing, non-public endpoints, hosts, IPs, signed headers, User-Agent or anti-bot logic.
- Tokens, passwords, keys, cookies, service-role keys, JWTs, keystores, `local.properties`, signing files, or CI secrets.
- Account login, commercial transactions, storefront catalogues, receipt validation, subscriptions, or checkout state.
- User location, device identifiers, surveys/feedback, analytics events, crash logs, or personal data.
- Real stop, route, vehicle, or timetable payloads; operator rules; production coordinates; internal asset paths; or binary 3D models.
- Android/iOS app shells, screenshots, recordings, debug XML, APK/IPA files, database migrations, or admin scripts.
- Anything that cannot be reproduced from fictional data or licensed for public redistribution.

### Sync checklist

1. Assign one destination module.
2. Replace external data with injected types and remove vendor names and operational constants.
3. Rewrite fixtures and tests with fictional data.
4. Update `README.md`, `README.en.md`, API reference, and changelog together.
5. Run `npm run verify`, Kotlin tests, and `npm run sanitize`.
6. Review the staged diff for live data, source paths, or unused binaries.

See [AGENTS.md](../../AGENTS.md) and [SECURITY.md](../../SECURITY.md).
