# 🚌 Bus ETA Engine

<p align="center">
  <img src="../../../assets/readme/bus-eta-banner.png" alt="Bus ETA Engine 橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong> · <a href="./README.en.md">English (UK)</a> ·
  <a href="../../../README.md">專案首頁</a>
</p>

<p>
  <kbd>TypeScript</kbd>
  <kbd>ETA</kbd>
  <kbd>即時快照</kbd>
  <kbd>方向配對</kbd>
  <kbd>邊界測試</kbd>
  <kbd>Apache-2.0</kbd>
</p>

## 🧭 目錄

- [問題背景](#這個模組解決什麼問題)
- [功能與 API](#主要-api)
- [ETA 流程](#eta-pipeline)
- [快速開始](#quick-start)
- [完整範例](#完整使用範例)
- [自訂 DataProvider](#custom-dataprovider)
- [邊界情況](#edge-cases)
- [整合範例](#integration-recipes)
- [測試](#測試)
- [疑難排解](#troubleshooting)
- [常見問題](#faq)
- [發展藍圖](#roadmap)
- [安全邊界](#安全邊界)
- [授權條款](#license)

> **把車輛位置、速度及站序轉成可顯示的到站時間、倒數狀態與下游 ETA。**

<a id="這個模組解決什麼問題"></a>

## 🧩 這個模組解決什麼問題？

Bus ETA 資料通常有四類風險：

1. 到站資料包含重複、負數、非數字或過大的分鐘數。
2. 即時資料的站序與本地路線方向不完全一致。
3. 車輛可能靜止、速度為零，或資料已經過期。
4. 介面同時處理解析、配對、倒數與顯示，令邊界情況難以測試。

此套件將上述工作拆成純函式與明確的領域錯誤，不直接連線任何交通 API。

## ✨ 功能一覽

| 能力 | 匯出 | 結果 |
| --- | --- | --- |
| 清理 ETA 資料 | `parseEtaPayload` | `EtaSnapshot` |
| 正規化即時資料 | `parseLiveRouteSnapshot` | `LiveRouteSnapshot` |
| 倒數狀態 | `deriveEtaState` | `EtaState` |
| 車輛至站點估算 | `estimateStopArrivals` | `StopArrivalEstimate[]` |
| 方向配對 | `matchRouteDirection` | `DirectionMatch \| null` |
| 站點正規化 | `normalizeStopCode` | 標準站點代碼 |
| LRT 班距輔助函式 | `calculateLrtSchedule` | `LrtArrivalSchedule \| null` |

## 📊 概覽

| 指標 | 數值 |
| --- | ---: |
| 測試檔案 | 2 |
| 套件內單元測試 | 16 |
| 外部網絡呼叫 | 0 |
| 支援狀態 | 5 |
| 預設相依 | 供應商層 |

<a id="eta-pipeline"></a>

## 🔄 ETA 流程

<p align="center">
  <img src="../../../assets/readme/bus-eta-flow.svg" alt="Bus ETA 解析、配對及到站估算流程" width="100%" />
</p>

```mermaid
flowchart LR
    A["LiveRouteSnapshot"] --> B["方向配對器"]
    B --> C["車輛路段＋速度"]
    C --> D["到站估算器"]
    D --> E["EtaState + 站點估算"]
```

<a id="quick-start"></a>

## 🚀 快速開始

```powershell
npm run build -w @onedirect/bus-eta-engine
npm run test -w @onedirect/bus-eta-engine
```

套件使用 `MockDataProvider` 進行測試，不需要憑證。

<a id="主要-api"></a>

## 🔌 主要 API

### `parseEtaPayload(payload: unknown)`

| 輸入 | 行為 | 錯誤 |
| --- | --- | --- |
| ETA 物件 | 修剪 ID、驗證日期、排序及去重到站資料 | `EtaParseError` |
| 方向 0／1 | 保留方向 | 無效路線／日期會失敗 |
| 到站清單 | 移除負數、NaN 與過大值 | 空清單可接受 |

### `deriveEtaState(snapshot, options?)`

| 狀態 | 條件 |
| --- | --- |
| `arriving` | 調整後分鐘數 = `0` |
| `approaching` | `1–2` 分鐘 |
| `scheduled` | `> 2` 分鐘 |
| `stale` | 資料年齡超過閾值 |
| `unavailable` | 沒有到站資料 |

`options`：

- `now?: Date`
- `staleAfterSeconds?: number`，預設 `120`

### `estimateStopArrivals(direction, liveStops, options?)`

計算方式：

1. 正規化即時站點代碼。
2. 將即時站點對應到本地路線索引。
3. 計算站與站之間的 Haversine 距離。
4. 依車輛路段、半速偏移及速度計算剩餘分鐘數。
5. 過濾速度 `<= 0` 的車輛。
6. 每個站最多保留 `maxArrivalsPerStop` 筆到站資料。

```ts
type StopArrivalEstimate = {
  routeStopIndex: number;
  stopId: string;
  stopCode: string;
  name: string;
  estimateMinutes: number | null;
  arrivals: Array<{
    minutes: number;
    vehicleId: string;
    speedKmh: number;
  }>;
};
```

### `matchRouteDirection(route, liveStops, options?)`

方向配對器會同時考慮：

- 完全站碼配對。
- 名稱配對。
- 站序索引偏移。
- 覆蓋率閾值。

預設 `minCoverage = 0.5`、`maxIndexOffset = 3`。配對覆蓋不足時回傳 `null`，不會強制選取第一個方向。

<a id="完整使用範例"></a>

## 🧵 完整使用範例

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";
import {
  estimateSnapshotArrivals,
  matchLiveRoute,
  parseEtaPayload,
  deriveEtaState,
} from "@onedirect/bus-eta-engine";

const provider = new MockDataProvider();
const route = await provider.getRoute("B12");
const live = await provider.getLiveRoute("B12", 0);

if (route && live) {
  const match = matchLiveRoute(route, live);
  if (match) {
    const direction = route.directions[match.directionIndex]!;
    const estimates = estimateSnapshotArrivals(direction, live);
    const target = estimates.find((item) => item.stopId === "BUS-04")!;

    const snapshot = parseEtaPayload({
      routeId: route.id,
      stopId: target.stopId,
      direction: match.directionIndex,
      generatedAt: live.observedAt,
      arrivals: target.arrivals,
      source: "mock",
    });

    console.log(deriveEtaState(snapshot, {
      now: new Date(live.observedAt),
    }));
  }
}
```

<a id="custom-dataprovider"></a>

## 🔌 自訂 DataProvider

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";

class HostEtaProvider extends MockDataProvider {
  readonly id = "host-eta";

  override getLiveRoute(routeId: string, direction: number | null = null) {
    return this.hostClient.readLiveRoute(routeId, direction);
  }
}
```

宿主供應商負責身分驗證、逾時、重試及外部廠商資料映射。Bus ETA Engine 只接收正規化契約。

<a id="edge-cases"></a>

## 🧱 邊界情況

- 同一到站分鐘數只保留第一個合法值。
- 到站分鐘數上限為 `360`。
- `speedKmh = 0` 不產生估算。
- 車輛路段必須早於目標站點。
- 無效座標會被視為無限距離，不會產生虛假 ETA。
- 舊資料會由 `stale` 狀態明確表示。

<a id="測試"></a>

## ✅ 測試

```powershell
npm run test -w @onedirect/bus-eta-engine
```

覆蓋：

- 零分鐘邊界。
- 過期與不可用狀態。
- 重複／無效到站資料。
- 順向／反向方向。
- 車道後綴與代碼中的連字號。
- 靜止車輛。
- 下游到站估算。

<a id="安全邊界"></a>

## 🔒 安全邊界

- 不加入真實端點、HTTP 標頭、Cookie 或網頁擷取器。
- 不接受正式環境即時資料作為測試資料。
- 不記錄車輛或使用者的私人位置。

## 🤖 AI 協作

修改前先閱讀 [AGENTS.md](./AGENTS.md)。

## ✅ 何時適合使用

- 你的應用程式已有路線方向，但需要把即時車輛觀測轉成到站時間。
- 你需要在介面顯示 `arriving`／`approaching`／`scheduled`／`stale`。
- 你需要把方向配對失敗明確變成錯誤，而不是顯示錯誤 ETA。
- 你想用固定時鐘為時間邏輯建立具確定性的測試。

## 🚫 何時不應使用

- 需要直接擷取動態網頁。
- 需要管理供應商身分驗證或上游重試。
- 需要計算完整 A 到 B 行程。
- 需要渲染地圖或底部面板。

## 📦 資料契約

| 契約 | 重要欄位 |
| --- | --- |
| `TransitRoute` | `directions[]`、路線中繼資料 |
| `RouteDirection` | `stops[]`、索引、名稱 |
| `LiveRouteSnapshot` | 路線、方向、`observedAt`、站點 |
| `LiveStopObservation` | 站點代碼、車輛 |
| `EtaSnapshot` | `generatedAt`、到站資料、來源 |
| `StopArrivalEstimate` | 站點、分鐘數、車輛到站資料 |

以上契約全部由 `packages/core/data-fetcher-provider-layer` 提供。

<a id="integration-recipes"></a>

## 🍳 整合範例

### React 顯示 ETA

```tsx
const state = deriveEtaState(snapshot, { now: new Date() });

return (
  <span data-state={state.state}>
    {state.minutes ?? "—"} 分鐘
  </span>
);
```

### 路線詳情

1. 以路線 ID 取得本地路線。
2. 以選定方向取得即時快照。
3. 執行方向配對。
4. 產生全部站點估算。
5. 介面只渲染具型別輸出。

### 附近路線卡片

只需要所選站點估算，不需預先計算整條路線的呈現。

## 🎯 確定性

- `distanceInMeters` 使用固定地球半徑。
- 到站分鐘數使用 `Math.ceil`。
- 車輛依分鐘數、車輛 ID 排序。
- 方向候選使用分數及方向索引決勝。
- 班次表明確傳入 UTC 偏移。

## ⚡ 效能

此套件的計算量與路線站點數及車輛數成正比。一般市區路線不會構成壓力。

建議：

- 不要為每次渲染重新擷取即時快照。
- 供應商快取應在 `data-fetcher-provider-layer` 或宿主實作。
- 只在需要時計算所選路線。
- 若路線網絡很大，先過濾路線／方向。

<a id="troubleshooting"></a>

## 🧯 疑難排解

### 所有到站資料都變成不可用

確認 `generatedAt` 合法、到站資料不是負數或超過上限，並確認供應商回傳的是預期結構。

### 方向永遠配對不到

檢查站點代碼後綴、路線資料順序及 `minCoverage`。若覆蓋率真的不足，不應降低閾值來強行顯示。

### ETA 一直是 `null`

檢查車輛速度是否大於零，以及目標站點是否在車輛路段之後。

### 過期狀態太早出現

調整 `staleAfterSeconds`，但不要用極長時間隱藏資料過期。

<a id="faq"></a>

## ❓ 常見問題

### 可以只用 `deriveEtaState` 嗎？

可以，但你需要提供符合 `EtaSnapshot` 的具型別輸入。

### 可以改用平均速度嗎？

可以，但應保留速度來源與備援原因，避免 ETA 看似即時資料。

### 為何不用直線距離作唯一估算？

此模組以站到站地理距離作確定性基準；更高準確度幾何應由宿主提供。

### 是否支援循環路線？

目前以方向性站序處理；循環路線行為應由供應商正確建立方向。

<a id="roadmap"></a>

## 🗺️ 發展藍圖

- [ ] 加入可設定的速度模型。
- [ ] 加入更豐富的到站信心程度中繼資料。
- [ ] 加入循環路線測試資料。
- [ ] 加入長路線的基準測試案例。

## 📚 延伸閱讀

- [供應商層](../data-fetcher-provider-layer/README.md)
- [English (UK) 版本](./README.en.md)
- [安全政策](../../../SECURITY.md)

<a id="license"></a>

## 📄 授權條款

Apache-2.0，詳見 [LICENSE](../../../LICENSE)。

---

<p align="center"><a href="#">返回頂部</a></p>
