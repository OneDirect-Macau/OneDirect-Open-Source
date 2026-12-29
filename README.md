<p align="right"><a href="./README.md"><strong>繁體中文</strong></a> · <a href="./README.en.md">English (UK)</a></p>

<p align="center">
  <img src="./assets/readme/open-source-banner.png" alt="OneDirect 開源四大核心交通引擎橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong>
</p>

<p><kbd>TypeScript</kbd> <kbd>供應商優先</kbd> <kbd>模擬資料</kbd> <kbd>功能優先</kbd> <kbd>Apache-2.0</kbd></p>

> **核心交通引擎集中到 `packages/core`，輔助功能集中到 `packages/auxiliary`；目錄名稱直接表達職責，唔再使用數字前綴。**
>
> 本專案是去敏化的開源交通運算工具包。預設只使用虛構模擬資料，不需要真實端點、權杖或第三方後端，即可完成建置、測試與功能展示。

## 📊 專案狀態

| 項目 | 狀態 |
| --- | --- |
| 版本 | `0.1.0` |
| 授權條款 | Apache License 2.0 |
| 執行環境 | Node.js 20+ |
| 語言 | TypeScript 嚴格模式 |
| 預設資料來源 | 離線虛構測試資料 |
| 工作區 | 7 |
| 單元測試 | 55 項 workspace + 131 項 Kotlin kit 通過 |
| 安全掃描 | 217 個檔案通過 |
| 上次驗證 | 2026-12-29 |

## 🧭 目錄

- [專案總覽](#overview)
- [核心模組](#core-modules)
- [功能示範](#demo)
- [快速開始](#quick-start)
- [架構與依賴](#architecture)
- [DataProvider](#provider)
- [API 展示](#api-showcase)
- [輸出契約](#output-contracts)
- [設定](#configuration)
- [功能狀態](#feature-status)
- [安全與去敏化](#security)
- [社群與協助](#community)
- [相容性與支援](#compatibility)
- [威脅模型](#threat-model)
- [測試矩陣](#testing-matrix)
- [測試與品質](#quality)
- [端到端範例](#end-to-end)
- [目錄結構](#structure)
- [文件索引](#documentation)
- [疑難排解](#troubleshooting)
- [常見問題](#faq)
- [發展藍圖](#roadmap)
- [治理](#governance)
- [發佈檢查清單](#release-checklist)
- [貢獻方式](#contributing)
- [授權條款](#license)

<a id="overview"></a>

## 🌐 專案總覽

<p align="center">
  <img src="./assets/readme/architecture-overview.svg" alt="OneDirect 供應商優先架構總覽" width="100%" />
</p>

交通應用常見問題是把 ETA、搜尋、導航及資料接入邏輯混在介面或特定營運商程式碼中。OneDirect 把最有重用價值的業務能力抽成獨立、具型別、可測試的套件。

| 設計目標 | 實作方式 |
| --- | --- |
| 模組化 | 四個核心功能各自是 npm 工作區 |
| 可替換 | 所有資料經 `DataProvider` 注入 |
| 確定性 | 固定時鐘、測試資料與排序 |
| 可安全公開 | 無真實端點、密鑰、Cookie 或網頁擷取邏輯 |
| 可獨立使用 | 每個核心可獨立成一個儲存庫 |
| 功能示範 | `demo-hub` 可直接觸發全部核心 |

<a id="core-modules"></a>

## 🧩 核心模組

| 模組 | 解決問題 | 主要輸出 | 文件 |
| --- | --- | --- | --- |
| **Bus ETA Engine** | 到站時間、倒數狀態、路段估算、方向配對 | `EtaState`、`StopArrivalEstimate[]` | [中文](./packages/core/bus-eta-engine/README.md) · [English (UK)](./packages/core/bus-eta-engine/README.en.md) |
| **Data Fetcher & Provider Layer** | 契約、模擬、快取、重試、備援 | `DataProvider` | [中文](./packages/core/data-fetcher-provider-layer/README.md) · [English (UK)](./packages/core/data-fetcher-provider-layer/README.en.md) |
| **Smart Transit Search Keyboard** | 路線／站點搜尋、排序、補全、鍵盤狀態 | `SearchResult[]`、`KeyboardState` | [中文](./packages/core/smart-transit-search-keyboard/README.md) · [English (UK)](./packages/core/smart-transit-search-keyboard/README.en.md) |
| **Transit Navigation** | 起終點、直達／轉乘、行程路段、幾何 | `JourneyOption[]` | [中文](./packages/core/transit-navigation/README.md) · [English (UK)](./packages/core/transit-navigation/README.en.md) |

### 輔助套件

- [Geofencing Engine](./packages/auxiliary/geofencing-engine/README.md)：距離、半徑搜尋與最近站點。
- [Map Viewport UI](./packages/auxiliary/map-viewport-ui/README.md)：可選的站點聚合、主題與 Mapbox 轉接器。
- [Demo Hub](./packages/auxiliary/demo-hub/)：功能優先的整合介面。

<a id="demo"></a>

## 🎬 功能示範

示範不追求正式產品介面，只用最少介面證明四個核心可以一起運作：

1. 以四段動畫展示宿主請求、供應商邊界、三個引擎及具型別輸出。
2. 顯示供應商、快取、路線、站點與幾何數量。
3. 由即時快照計算下游 ETA。
4. 即時搜尋路線／站點並更新虛擬鍵盤。
5. 計算 Harbor North 到 Tech Park 的行程路段。

<p align="center">
  <img src="./assets/readme/system-flow-preview.png" alt="OneDirect 供應商優先系統動畫導覽" width="100%" />
</p>

<table>
  <tr>
    <td width="64%">
      <img src="./assets/readme/demo-desktop.png" alt="OneDirect 桌面版核心功能示範" width="100%" />
    </td>
    <td width="36%">
      <img src="./assets/readme/demo-mobile.png" alt="OneDirect 流動版核心功能示範" width="100%" />
    </td>
  </tr>
</table>

<a id="quick-start"></a>

## 🚀 快速開始

### 需求

| 工具 | 版本 |
| --- | --- |
| Node.js | 20+ |
| npm | 10+ |

### 1. 安裝

```powershell
npm install
```

### 2. 驗證

```powershell
npm run verify
```

### 3. 執行

```powershell
npm run dev
```

示範位於 `localhost:4173`，不需要 `.env` 或外部服務。

<a id="architecture"></a>

## 🏗️ 架構與依賴

```mermaid
flowchart LR
    A["宿主後端或模擬 JSON"] --> B["Data Provider Layer"]
    B --> C["Bus ETA Engine"]
    B --> D["Smart Search"]
    B --> E["Transit Navigation"]
    C --> F["具型別輸出"]
    D --> F
    E --> F
    F --> G["demo-hub"]
```

互動式四段動畫位於 [Demo Hub](./packages/auxiliary/demo-hub/#how-it-works)；完整請求生命週期、ETA 及導航參數見 [運作流程](./docs/architecture/OPERATING_FLOW.md)。

| 邊界 | 規則 |
| --- | --- |
| 共用契約 | 只由 `data-fetcher-provider-layer` 提供 |
| 核心隔離 | `bus-eta-engine`、`smart-transit-search-keyboard`、`transit-navigation` 不互相匯入 |
| 輔助隔離 | `packages/auxiliary` 不得成為核心上游 |
| 網路 | 只在宿主管理的 `DataProvider` 實作 |
| 介面 | 只負責輸入及呈現具型別輸出 |

<a id="provider"></a>

## 🔌 DataProvider

```ts
import {
  MockDataProvider,
  type DataProvider,
} from "@onedirect/data-fetcher-provider-layer";

const provider: DataProvider = new MockDataProvider();

const [routes, stops, geometry] = await Promise.all([
  provider.getRoutes(),
  provider.getStops(),
  provider.getRouteGeometries(),
]);
```

真實 HTTP、資料庫、身分驗證、快取、重試與密鑰管理應留在宿主應用程式或供應商包裝器。

<a id="api-showcase"></a>

## 🧪 API 展示

### 巴士 ETA

```ts
import {
  deriveEtaState,
  estimateSnapshotArrivals,
  matchLiveRoute,
} from "@onedirect/bus-eta-engine";
```

```text
即時快照
  → 方向配對
  → 站點到站估算
  → 倒數狀態
```

### 智慧搜尋

```ts
import {
  SmartTransitSearchController,
  createSearchIndex,
} from "@onedirect/smart-transit-search-keyboard";

const index = await createSearchIndex(provider);
const search = new SmartTransitSearchController(index);
```

### 導航

```ts
import { calculateJourneyOptions } from "@onedirect/transit-navigation";

const journeys = await calculateJourneyOptions(
  provider,
  origin,
  destination,
);
```

### 導航數學模型

導航套件現已提供可獨立測試的 Haversine、澳門街道繞行、BPR 壅塞、EWMA 平滑、步行、LRT、轉乘保護及多目標排序：

$$d_{\mathrm{hav}} = 2R\arcsin\!\left(\sqrt{\sin^2\!\left(\frac{\Delta\phi}{2}\right)+\cos\phi_1\cos\phi_2\sin^2\!\left(\frac{\Delta\lambda}{2}\right)}\right)$$

$$T_{\mathrm{segment}} = \frac{L}{v_0 / \left[1+\alpha(q/C)^\beta\right]} + N_{\mathrm{signal}}\bar{w}_{\mathrm{signal}} + P_{\mathrm{turn}}$$

$$J_{\mathrm{route}} = w_1T_{\mathrm{total}} + w_2T_{\mathrm{walk}} + w_3N_{\mathrm{transfers}} + w_4\sigma_{\mathrm{ETA}}$$

完整參數、時間分解與澳門繁忙時段設定見 [Transit Navigation 說明文件](./packages/core/transit-navigation/README.md#-數學模型)。

### 供應商包裝器

```ts
import {
  CachedDataProvider,
  FallbackDataProvider,
} from "@onedirect/data-fetcher-provider-layer";
```

<a id="output-contracts"></a>

## 📦 輸出契約

| 套件 | 主要輸出 | 穩定性 |
| --- | --- | --- |
| Bus ETA | `EtaSnapshot`、`EtaState`、`StopArrivalEstimate[]` | 具型別公開 API |
| Provider | `DataProvider`、供應商包裝器 | 核心契約 |
| Search | `SearchResult[]`、`KeyboardState` | 具型別公開 API |
| Navigation | `JourneyOption[]`、`JourneyLeg[]` | 具型別公開 API |
| Geofencing | `NearbyStop[]` | 輔助具型別 API |
| Map UI | React 元件與主題輔助函式 | 輔助介面 API |

<a id="configuration"></a>

## ⚙️ 設定

| 變數 | 預設值 | 範圍 |
| --- | --- | --- |
| `DATA_PROVIDER` | `mock` | 宿主資料選擇 |
| `PROVIDER_CACHE_TTL_MS` | `30000` | 供應商快取 |
| `PROVIDER_RETRY_MAX_ATTEMPTS` | `3` | 重試策略 |
| `PROVIDER_RETRY_BASE_DELAY_MS` | `100` | 重試退避 |
| `VITE_MAPBOX_ACCESS_TOKEN` | 空白 | 可選宿主地圖 |
| `VITE_MAPBOX_STYLE_LIGHT` | 空白 | 可選宿主地圖 |
| `VITE_MAPBOX_STYLE_DARK` | 空白 | 可選宿主地圖 |

> 所有預設值都不需要外部服務；空白值必須保持空白，不可提交密鑰。

<a id="feature-status"></a>

## ✅ 功能狀態

| 能力 | 狀態 |
| --- | ---: |
| 離線 ETA 示範 | 完成 |
| 供應商快取與重試 | 完成 |
| 搜尋與動態鍵盤 | 完成 |
| 直達與單次轉乘導航 | 完成 |
| 交通感知 ETA 與多目標導航排序 | 完成 |
| 可選地圖視窗 | 完成 |
| Kotlin ETA 新鮮度、到站 hold 與輪詢政策 | 完成 |
| Kotlin 導航數學、時刻表列車運動與交通目錄 | 完成 |
| 雙語模組文件 | 完成 |
| 獨立套件 CI | 已規劃 |
| 多次轉乘路徑規劃 | 已規劃 |
| 模糊錯字搜尋 | 已規劃 |

<a id="security"></a>

## 🔒 安全與去敏化

> **禁止提交真實端點、政府資料目標、網頁擷取選擇器、HTTP 標頭、簽章邏輯、IP、權杖、Cookie 或私人網域。**

```powershell
npm run sanitize
```

目前保證：

- `.env`、`.env.local` 已在 `.gitignore`。
- `.env.example` 只包含空白變數名稱。
- 測試資料全部虛構。
- `node_modules/`、`dist/`、`.test-dist/`、`artifacts/` 不進 Git。
- `npm audit` 回報 0 個漏洞。

完整政策見 [SECURITY.md](./SECURITY.md)。

<a id="quality"></a>

## 📈 測試與品質

| 指令 | 用途 |
| --- | --- |
| `npm run build` | 建置 7 個工作區 |
| `npm test` | 只執行單元測試 |
| `npm run sanitize` | 敏感資料掃描 |
| `npm run verify` | 敏感資料掃描 + 建置 + 測試 |
| `./gradlew :kit-core:test :kit-compose:testDebugUnitTest` | Kotlin transit kit 測試 |

目前基準：

- 6 個測試套件。
- 55 個單元測試。
- 131 個 Kotlin kit 測試。
- 0 個建置警告。
- 0 個已知相依套件漏洞。

<a id="structure"></a>

## 🏗️ 目錄結構

```text
open-source/
├── packages/
│   ├── core/
│   │   ├── bus-eta-engine/
│   │   ├── data-fetcher-provider-layer/
│   │   ├── smart-transit-search-keyboard/
│   │   └── transit-navigation/
│   └── auxiliary/
│       ├── geofencing-engine/
│       ├── map-viewport-ui/
│       └── demo-hub/
├── kit-core/
│   └── src/main/kotlin/io/onedirect/kit/
│       ├── catalog/
│       ├── cluster/
│       ├── eta/
│       ├── geo/
│       ├── map/
│       ├── motion/
│       ├── navigation/
│       ├── schedule/
│       └── visual/
├── kit-compose/
├── docs/
├── schemas/
├── samples/
├── assets/readme/
├── scripts/
├── AGENTS.md
├── LICENSE
├── SECURITY.md
├── build.gradle.kts
├── settings.gradle.kts
└── package.json
```

<a id="documentation"></a>

## 📚 文件索引

完整文件：[docs/README.md](./docs/README.md)

### 入門

| 文件 | 說明 |
| --- | --- |
| [安裝](./docs/getting-started/INSTALLATION.md) | Node／npm、安裝、建置、測試及示範 |
| [快速開始](./docs/getting-started/QUICK_START.md) | 最短啟動流程 |
| [供應商整合](./docs/getting-started/PROVIDER_INTEGRATION.md) | 宿主 `DataProvider` 整合 |

### 架構與參考

| 文件 | 說明 |
| --- | --- |
| [架構](./docs/architecture/ARCHITECTURE.md) | 系統、資料流及元件互動 |
| [運作流程](./docs/architecture/OPERATING_FLOW.md) | 動畫導覽、引擎職責及確定性估算 |
| [模組邊界](./docs/architecture/MODULE_BOUNDARIES.md) | 擁有權與相依規則 |
| [公開來源分類](./docs/architecture/PUBLIC_CLASSIFICATION.md) | 可公開技術分流、排除資料及同步檢查清單 |
| [Package 分類](./packages/README.md) | Core／Auxiliary npm workspaces 及命名規則 |
| [API 參考](./docs/reference/API_REFERENCE.md) | 公開套件 API |
| [設定介面規範](./docs/reference/SETTINGS_UI_GUIDELINES.md) | 通用設定階層、元件規範、無障礙及公開邊界 |
| [Kotlin Transit Kit Core](./kit-core/README.md) | 純 JVM ETA、地圖、運動、導航、時刻表與目錄邏輯 |
| [Kotlin Compose Kit](./kit-compose/README.md) | 可選 Compose 動畫及訊號元件 |
| [環境](./docs/reference/ENVIRONMENT.md) | 環境變數 |
| [相容性](./docs/reference/COMPATIBILITY.md) | 執行環境與版本支援 |

### 操作與專案

| 文件 | 說明 |
| --- | --- |
| [測試](./docs/operations/TESTING.md) | 測試矩陣與品質閘門 |
| [疑難排解](./docs/operations/TROUBLESHOOTING.md) | 常見錯誤與修正 |
| [示範指南](./docs/operations/DEMO_GUIDE.md) | Demo Hub 操作 |
| [發佈檢查清單](./docs/operations/RELEASE_CHECKLIST.md) | 上傳前檢查 |
| [發展藍圖](./docs/project/ROADMAP.md) | 規劃中的能力 |
| [常見問題](./docs/project/FAQ.md) | 常見問題 |
| [變更記錄](./docs/project/CHANGELOG.md) | 版本歷史 |

### 專案政策

| 文件 | 說明 |
| --- | --- |
| [AGENTS.md](./AGENTS.md) | AI 架構與安全規則 |
| [CONTRIBUTING.md](./CONTRIBUTING.md) | 貢獻流程 |
| [CODE_OF_CONDUCT.md](./CODE_OF_CONDUCT.md) | 社群行為準則 |
| [SECURITY.md](./SECURITY.md) | 安全政策 |
| [LICENSE](./LICENSE) | Apache-2.0 |

<a id="contributing"></a>

## 🤝 貢獻方式

1. 閱讀根目錄與目標模組的 `AGENTS.md`。
2. 建立功能分支。
3. 為每個行為變更加入測試。
4. 執行 `npm run verify`。
5. 在 Pull Request 中說明契約、測試資料與介面影響。

不接受正式環境資料、真實交通目標或私人憑證作為測試資料。

<a id="compatibility"></a>

## 🧱 相容性與支援

| 範圍 | 目前政策 |
| --- | --- |
| Node.js | 20 以上 |
| npm | 10 以上 |
| TypeScript | 嚴格模式 |
| 模組格式 | ESM |
| 介面執行環境 | 可選地圖模組使用 React 18 |
| 建置系統 | TypeScript 編譯器 + Vite |
| 資料傳輸 | 由宿主提供 |
| 瀏覽器 | 介面示範支援現行常青瀏覽器 |
| Deno / Bun | 尚未列入已驗證契約 |

核心演算法在瀏覽器環境中保持安全，並相容 Node；介面套件則獨立，令後端消費者不需要 React。

## ⚡ 效能設計

- 擷取、解析與顯示分離。
- 搜尋排序對候選數量呈線性。
- 導航候選先限制再排序。
- TTL 快取減少重複供應商讀取。
- 只為選定行程準備幾何。
- 站點聚合為確定性純函式。

如資料量很大，宿主應用程式可加入以資料庫為後端的供應商、分頁搜尋索引或更強空間索引，而不改變公開契約。

<a id="threat-model"></a>

## 🛡️ 威脅模型

| 風險 | 防線 |
| --- | --- |
| 密鑰意外提交 | 去敏掃描器、`.gitignore`、虛構測試資料 |
| 供應商端點被複製 | 供應商邊界與掃描器 |
| 即時資料含私人資料 | 白名單解析器與虛構測試資料 |
| 介面取得伺服器憑證 | 注入式供應商邊界 |
| 重試過度請求後端 | 有界嘗試次數 + 延遲 |
| 過期快取扮作即時 | TTL 及明確的過期狀態 |
| 錯誤方向顯示 ETA | 覆蓋率配對，不足時回傳 `null` |
| 使用者位置被記錄 | 核心套件不記錄位置 |

<a id="testing-matrix"></a>

## 🧪 測試矩陣

| 層級 | 驗證內容 |
| --- | --- |
| 供應商 | 防禦性複本、TTL、重試、備援、重新載入 |
| ETA | 解析、狀態、車輛移動、方向 |
| 搜尋 | 正規化、排序、補全、按鍵狀態 |
| 導航 | 直達、轉乘、Haversine／BPR／EWMA、LRT 班距、轉乘保護、排序、不可達、幾何 |
| 地理圍欄 | 距離、驗證、半徑、最近路線 |
| 地圖介面 | 投影、聚合、主題權杖 |
| 儲存庫 | 去敏掃描、TypeScript、Vite 建置 |

<a id="end-to-end"></a>

## 🧵 端到端範例

```ts
import {
  CachedDataProvider,
  MockDataProvider,
} from "@onedirect/data-fetcher-provider-layer";
import {
  estimateSnapshotArrivals,
  matchLiveRoute,
} from "@onedirect/bus-eta-engine";
import { searchTransit } from "@onedirect/smart-transit-search-keyboard";
import { calculateJourneyOptions } from "@onedirect/transit-navigation";

const provider = new CachedDataProvider(new MockDataProvider(), 30_000);
const searchResults = await searchTransit(provider, "B1");
const route = await provider.getRoute("B12");
const live = await provider.getLiveRoute("B12", 0);

if (route && live) {
  const match = matchLiveRoute(route, live);
  if (match) {
    const direction = route.directions[match.directionIndex]!;
    console.log({
      searchResults,
      estimates: estimateSnapshotArrivals(direction, live),
    });
  }
}

console.log(await calculateJourneyOptions(
  provider,
  { lat: 22.1513, lng: 113.5489 },
  { lat: 22.1569, lng: 113.5663 },
));
```

## 🔁 模組生命週期

1. 確認負責模組。
2. 判斷共用契約是否需要更新。
3. 更新供應商層及模擬測試資料。
4. 在負責模組實作。
5. 加入單元測試及邊界情況。
6. 同步更新中英文 README。
7. 執行 `npm run verify`。
8. 提交前檢查相依方向。

<a id="troubleshooting"></a>

## 🧯 疑難排解

### `npm run dev` 失敗

先執行 `npm run build`；Demo Hub 使用已編譯的工作區套件。

### 無法解析 `@onedirect` 套件

在根目錄重新執行 `npm install`，以重建工作區符號連結。

### CI 與本機結果不同

檢查時區、語系、目前時鐘及行尾格式。時間測試必須使用固定的 `now`。

### TypeScript 找不到 JSON 測試資料

確認 `resolveJsonModule` 與套件 tsconfig 的 `include` 設定。

### Mapbox UI 不顯示

預設示範不需要 Mapbox。真實底圖需要宿主注入 SDK、權杖與樣式。

<a id="faq"></a>

## ❓ 常見問題

### 這是正式環境的交通 API 用戶端嗎？

不是。它是參考架構與可重用演算法程式庫；真實整合放在宿主管理的供應商。

### 可以只用其中一個模組嗎？

可以。每個編號模組都有套件、測試、測試資料與中英文文件。

### 為何測試資料必須虛構？

令儲存庫可安全公開，亦令測試具確定性、無需憑證。

### 為何 Provider Layer 也是核心？

它定義所有模組共用的契約；獨立成套件可清楚表達邊界。

### 支援即時更新嗎？

契約支援觀測快照；輪詢、串流及排程由宿主供應商負責。

### 如何加入新的交通模式？

先更新契約及模擬覆蓋範圍，再修改需要理解該模式的模組。

### 測試會否發出網絡請求？

不會。全部使用本機測試資料及模擬供應商。

<a id="roadmap"></a>

## 🗺️ 發展藍圖

### 近期

- [ ] 獨立套件基本驗證測試。
- [ ] GitHub Actions 驗證工作流程。
- [ ] 由匯出介面自動產生 API 文件。
- [ ] 擴充虛構的 ETA／轉乘案例。

### 後續

- [ ] 以語意化版本控制發佈各核心套件。
- [ ] 多城市供應商範例。
- [ ] 路線網絡基準測試。
- [ ] 機器可讀的契約文件。

<a id="governance"></a>

## ⚖️ 治理

- 安全與私隱優先於功能速度。
- 核心套件邊界需要明確審查。
- 正式環境整合不屬於公開核心。
- 測試與雙語文件屬於完成定義。
- 破壞共用契約的變更必須有版本規劃。

<a id="release-checklist"></a>

## 🚢 發佈檢查清單

- [ ] `npm ci`
- [ ] `npm run verify`
- [ ] `npm audit`
- [ ] `git diff --cached --check`
- [ ] 確認 `.env` 未被追蹤。
- [ ] 確認中英文 README 連結。
- [ ] 確認 Apache-2.0 中繼資料。
- [ ] 提交前檢視 `git status`。

## 🙏 致謝

OneDirect Open Source 建基於一個原則：交通邏輯應該可測試、可替換及可安全分享。感謝每位尊重模組邊界的開發者及 AI 編碼代理。

<a id="community"></a>

## 📧 社群與協助

> 所有資源集中一處：加入公開頻道、參與貢獻或回報問題。

| 頻道 | 位置／方式 |
| --- | --- |
| 💬 **WhatsApp 頻道** | [加入 OneDirect WhatsApp 頻道](https://whatsapp.com/channel/0029VbE05XjDp2QCXyMP3Y04) |
| ✈️ **Telegram 群組** | [加入 OneDirect Telegram 群組](https://t.me/+HCNCdc0Kfzg2ZDc1) |
| 🤝 **參與貢獻** | [CONTRIBUTING.md](./CONTRIBUTING.md) |
| 📄 **社群指南** | [COMMUNITY.md](./COMMUNITY.md) |
| 🛡️ **安全回報** | 依循 [SECURITY.md](./SECURITY.md)，切勿公開張貼秘密 |
| 💚 **支持專案** | 為儲存庫加星、改善文件或貢獻已測試的測試資料 |

> 社群頻道屬公開場合。切勿張貼憑證、正式環境資料、私人位置或未去敏資料。

<a id="license"></a>

## 📄 授權條款

Apache License 2.0，詳見 [LICENSE](./LICENSE)。

版權所有 © 2026 OneDirect 貢獻者。

---

<p align="center">
  <a href="#">返回頂部</a>
</p>
