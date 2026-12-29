# 🔌 Data Fetcher & Provider Layer

<p align="center">
  <img src="../../../assets/readme/provider-banner.png" alt="資料擷取與供應商層橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong> · <a href="./README.en.md">English (UK)</a> ·
  <a href="../../../README.md">專案首頁</a>
</p>

<p>
  <kbd>DataProvider</kbd>
  <kbd>模擬資料</kbd>
  <kbd>TTL 快取</kbd>
  <kbd>重試</kbd>
  <kbd>備援</kbd>
  <kbd>Apache-2.0</kbd>
</p>

## 🧭 目錄

- [為何需要供應商層](#為什麼要有供應商層)
- [DataProvider 契約](#dataprovider-contract)
- [模擬與供應商堆疊](#mockedataprovider)
- [快取與重試](#cache)
- [備援](#fallback)
- [快速開始](#quick-start)
- [自訂 DataProvider](#custom-dataprovider)
- [整合模式](#integration-patterns)
- [疑難排解](#troubleshooting)
- [常見問題](#faq)
- [發展藍圖](#roadmap)
- [授權條款](#license)

> **所有核心模組共用的資料邊界：統一契約、模擬資料、快取、重試、備援與容錯。**

<a id="為什麼要有供應商層"></a>

## 🧩 為什麼要有供應商層？

如果 ETA、搜尋與導航各自處理 HTTP、快取、身分驗證與廠商資料，它們會變得難以測試、替換及獨立開源。供應商層把資料來源隔離在單一介面後面。

| 沒有供應商層 | 有供應商層 |
| --- | --- |
| 每個模組各自呼叫 API | 一個 `DataProvider` 契約 |
| 測試依賴網絡 | 預設使用 `MockDataProvider` |
| 權杖／端點容易分散 | 秘密留在宿主應用程式 |
| 重試邏輯重複 | `withRetry` 可重用 |
| 快取行為不一致 | `TtlCache` + `CachedDataProvider` |
| 主要來源故障即中斷 | `FallbackDataProvider` |

## ✨ 功能

<p align="center">
  <img src="../../../assets/readme/provider-flow.svg" alt="供應商備援、快取與取用端流程" width="100%" />
</p>

| 功能 | 實作 |
| --- | --- |
| 共用契約 | `Transit`、`ETA`、`LRT`、`WalkingPath`、`RouteGeometry` |
| 模擬資料 | 虛構路線、站點、即時快照、班次表 |
| 快取 | 泛型 `TtlCache` 與 `CachedDataProvider` |
| 重試 | 指數延遲的 `withRetry` |
| 容錯 | 主要 → 備援供應商 |
| 防禦性輸出 | 模擬／快取回傳 `structuredClone` |

## 📊 概覽

| 指標 | 數值 |
| --- | ---: |
| 供應商方法 | 10 |
| 模擬 JSON 檔案 | 8 |
| 套件內單元測試 | 8 |
| 預設網絡呼叫 | 0 |
| 相依套件 | 0 個執行期套件 |

<a id="quick-start"></a>

## 🚀 快速開始

```powershell
npm run build -w @onedirect/data-fetcher-provider-layer
npm run test -w @onedirect/data-fetcher-provider-layer
```

<a id="dataprovider-contract"></a>

## 📦 DataProvider 契約

| 方法 | 回傳 |
| --- | --- |
| `getRoutes()` | `TransitRoute[]` |
| `getRoute(routeId)` | `TransitRoute \| null` |
| `getStops()` | `TransitStop[]` |
| `getLrtLines()` | `LrtLine[]` |
| `getLrtStations()` | `TransitStop[]` |
| `getRouteGeometries()` | `RouteGeometryMap` |
| `getLiveRoute(routeId, direction?)` | `LiveRouteSnapshot \| null` |
| `getLrtScheduleProfile(lineId)` | `LrtScheduleProfile \| null` |
| `getWalkingPath(from, to)` | `WalkingPath \| null` |
| `reload()` | `void` |

所有取用端只應依賴這個介面，而不是 `fetch()`、資料庫 SDK 或廠商回應型別。

<a id="mockedataprovider"></a>

## 🧪 MockDataProvider

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";

const provider = new MockDataProvider(150);
const routes = await provider.getRoutes();
```

建構子接受可選的 `latencyMs`：

- `0`：直接回傳。
- `> 0`：模擬載入狀態。

回傳會先經過 `structuredClone`，取用端的可變更操作不會污染模擬來源。

## 🧱 完整供應商堆疊

```ts
import {
  CachedDataProvider,
  FallbackDataProvider,
  MockDataProvider,
} from "@onedirect/data-fetcher-provider-layer";

const primary = new MockDataProvider();
const fallback = new MockDataProvider(5);

const provider = new CachedDataProvider(
  new FallbackDataProvider(primary, fallback),
  30_000,
);

const [routes, stops, geometry] = await Promise.all([
  provider.getRoutes(),
  provider.getStops(),
  provider.getRouteGeometries(),
]);
```

<a id="cache"></a>

## 🗃️ 快取

```ts
import { TtlCache } from "@onedirect/data-fetcher-provider-layer";

let now = Date.now();
const cache = new TtlCache<string, number>(
  30_000,
  100,
  () => now,
);
```

`TtlCache` 支援：

- `ttlMs` 驗證。
- 最大項目數與 FIFO 淘汰。
- 可注入時鐘，方便具確定性測試。
- `get(key, { allowStale })`。

`CachedDataProvider` 會快取路線、站點、LRT、幾何、即時資料、班次表與步行路徑；`reload()` 會先清空快取。

## 🔁 重試

```ts
import { withRetry } from "@onedirect/data-fetcher-provider-layer";

const data = await withRetry(
  () => loadSomething(),
  {
    maxAttempts: 3,
    baseDelayMs: 100,
    maxDelayMs: 2_000,
  },
);
```

測試可注入睡眠函式，避免真正等待。

<a id="fallback"></a>

## 🛡️ 備援

`FallbackDataProvider(primary, fallback)` 會在每個方法獨立備援。`activeSources()` 會記錄哪一個供應商／方法實際成功，方便宿主觀察。

## 🧪 模擬測試資料

| 檔案 | 用途 |
| --- | --- |
| `routes.json` | 巴士路線及方向 |
| `stops.json` | 巴士站點 |
| `lrt-lines.json` | LRT 幾何、車站順序 |
| `lrt-stations.json` | LRT 站點 |
| `live-route.json` | 車輛觀測 |
| `lrt-schedule-profiles.json` | 班距區間 |
| `route-geometries.json` | 巴士路線折線 |
| `walking-path.json` | 虛構步行幾何 |

<a id="custom-dataprovider"></a>

## 🔌 自訂 DataProvider

```ts
import type { DataProvider } from "@onedirect/data-fetcher-provider-layer";

export class BackendProvider implements DataProvider {
  readonly id = "backend";

  constructor(private readonly client: BackendClient) {}

  getRoutes() {
    return this.client.routes();
  }

  getRoute(routeId: string) {
    return this.client.route(routeId);
  }

  // 實作其餘方法，並把廠商資料轉成共用契約。
}
```

宿主供應商負責：

- 身分驗證。
- 逾時／`AbortSignal`。
- 後端專屬重試。
- 錯誤映射。
- 快取失效。
- 秘密管理。

## 🧱 錯誤與邊界

- 不要在供應商外洩漏廠商回應。
- 不要把暫時性錯誤當成空資料。
- 快取不應回傳可變更的參考。
- 備援失敗時應保留原始錯誤脈絡。
- 重試不應無限重試。

## ✅ 測試

```powershell
npm run test -w @onedirect/data-fetcher-provider-layer
```

覆蓋防禦性複本、幾何、TTL 到期、重試延遲、備援、快取重新載入。

## 🔒 安全邊界

- 測試資料必須虛構。
- 不可加入真實端點、權杖、Cookie、HTTP 標頭、簽章或正式環境資料。
- 供應商日誌不應包含憑證或完整上游回應內容。

## 🤖 AI 協作

修改契約或包裝器前先閱讀 [AGENTS.md](./AGENTS.md)。

## ✅ 適合使用場景

- 多個前端／後端模組需要共用同一套交通契約。
- 你希望在沒有正式環境憑證時仍可完整開發。
- 你需要一致快取、重試與備援行為。
- 你想把廠商 SDK 隔離在宿主應用程式。
- 你要把共用型別發佈成獨立 npm 套件。

## 🚫 不適合使用場景

- 直接包含營運商專屬網頁擷取。
- 在前端套件內保存服務角色憑證。
- 把原始上游回應當成公開契約。
- 無限制重試或永久快取。

## 🧭 契約設計規則

1. ID 一律以字串對外。
2. 座標使用 `{ lat, lng }`。
3. 所有陣列保持確定性順序。
4. 可選不代表未知；不使用廠商專屬直接傳透。
5. 供應商不應回傳可變更的內部參考。
6. 錯誤應保持可觀察，不可靜默變成空資料。
7. 快取鍵必須包含所有影響結果的參數。

## 🔌 供應商方法參考

### 路線

`getRoutes()` 回傳巴士路線目錄；`getRoute(routeId)` 回傳單一路線，找不到時為 `null`。

### 站點

`getStops()` 回傳巴士站點；`getLrtStations()` 回傳 LRT 站點。兩者都使用 `TransitStop`。

### LRT

`getLrtLines()` 提供車站順序及路線幾何；`getLrtScheduleProfile()` 提供班距區間。

### 幾何

`getRouteGeometries()` 回傳路線方向的地理線；`getWalkingPath()` 回傳步行幾何。

### 即時資料

`getLiveRoute(routeId, direction)` 回傳觀測站序、車輛位置與速度。

### 重新載入

`reload()` 用於使快取失效及重新載入目錄。

<a id="integration-patterns"></a>

## 🧩 整合模式

### REST 轉接器

宿主供應商以 `fetch` 或 SDK 取得資料，於內部完成身分驗證，之後映射成共用契約。

### 資料庫轉接器

SQL 查詢結果應先正規化，再傳出具型別陣列；不要將資料庫資料列直接當成公開型別。

### 組合供應商

可以組合：

```ts
const provider = new CachedDataProvider(
  new FallbackDataProvider(primary, backup),
  30_000,
);
```

### 測試供應商

測試可使用 `MockDataProvider(latency)` 模擬慢速回應；失敗／備援則以本地子類別注入錯誤。

## 🗃️ 快取語意

- 快取到期以毫秒為單位。
- 回傳複製後的輸出。
- `reload()` 清空整個快取。
- 鍵必須包含路線、站點、方向或座標。
- 過期讀取需要呼叫端明確要求。

## 🔁 重試語意

- 重試只應包裝暫時性操作。
- `maxAttempts` 包含第一次嘗試。
- 延遲使用指數退避。
- 測試注入睡眠函式。
- 永久性驗證錯誤不應重試。

<a id="troubleshooting"></a>

## 🧯 疑難排解

### 快取一直是舊資料

確認 TTL；需要即時刷新時呼叫 `reload()` 或使用更短 TTL。

### 備援沒有生效

檢查主要供應商是否真的拋出錯誤；若它回傳空陣列，備援包裝器不會判斷為失敗。

### 回傳資料被外部修改

模擬與快取已複製；自訂供應商亦應遵守防禦性複本規則。

### 測試很慢

不要使用正式環境延遲；`latencyMs` 只用於少數載入狀態測試。

<a id="faq"></a>

## ❓ 常見問題

### 供應商可以快取多久？

依後端更新頻率；示範預設 30 秒。

### 可否直接回傳廠商回應？

不可以。必須先映射成共用契約。

### 備援應否靜默？

不應完全靜默；`activeSources()` 及宿主日誌應可觀察。

### `MockDataProvider` 是否可供正式環境使用？

它是具確定性的測試／示範供應商，不是正式環境後端。

<a id="roadmap"></a>

## 🗺️ 發展藍圖

- [ ] 加入非同步請求合併供應商包裝器。
- [ ] 加入結構化供應商錯誤類別。
- [ ] 加入可選的回應結構描述驗證。
- [ ] 加入大型目錄的分頁契約。

<a id="license"></a>

## 📄 授權條款

Apache-2.0，詳見 [LICENSE](../../../LICENSE)。

---

<p align="center"><a href="#">返回頂部</a></p>
