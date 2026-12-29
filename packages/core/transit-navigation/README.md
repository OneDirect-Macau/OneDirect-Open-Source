# 🧭 Transit Navigation

<p align="center">
  <img src="../../../assets/readme/navigation-banner.png" alt="Transit Navigation 橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong> · <a href="./README.en.md">English (UK)</a> ·
  <a href="../../../README.md">專案首頁</a>
</p>

<p>
  <kbd>起點 → 目的地</kbd>
  <kbd>直達路線</kbd>
  <kbd>轉乘</kbd>
  <kbd>行程路段</kbd>
  <kbd>Apache-2.0</kbd>
</p>

## 🧭 目錄

- [問題背景](#這個模組解決什麼問題)
- [功能](#功能)
- [快速開始](#quick-start)
- [主要 API](#主要-api)
- [行程類型](#journey-types)
- [路徑規則](#routing-rules)
- [數學模型](#數學模型)
- [完整範例](#完整使用範例)
- [自訂 DataProvider](#custom-dataprovider)
- [疑難排解](#troubleshooting)
- [常見問題](#faq)
- [發展藍圖](#roadmap)
- [授權條款](#license)

> **把起點、目的地及巴士／LRT 網絡轉成已排序的行程方案，並輸出步行、乘車與轉乘路段。**

<a id="這個模組解決什麼問題"></a>

## 🧩 這個模組解決什麼問題？

導航不只是畫一條線。模組需要處理接駁步行、上車／下車站、轉乘距離、路線方向、等待時間與行程排序。

| 輸入 | 處理 | 輸出 |
| --- | --- | --- |
| 起點／目的地座標 | 附近接駁站點 | 上車／下車候選站 |
| 巴士／LRT 路線 | 網絡建構 | 交通服務 |
| 轉乘距離 | ≤ 設定閾值 | 轉乘候選 |
| 行程指標 | 依時間、轉乘次數、ID 排序 | `JourneyOption[]` |
| 步行路徑 | 供應商幾何備援 | `JourneyLeg.coordinates` |

<a id="功能"></a>

## ✨ 功能

<p align="center">
  <img src="../../../assets/readme/navigation-flow.svg" alt="交通網絡、候選行程與排序流程" width="100%" />
</p>

| 能力 | 說明 |
| --- | --- |
| 網絡建構器 | 巴士／LRT 方向轉成 `TransitService[]` |
| 直達路線 | 同一服務的上車 → 下車 |
| 轉乘路線 | 兩個服務加步行轉乘 |
| 交通感知 ETA | BPR 壅塞、號誌延誤、轉向罰時 |
| 行程排序 | 總時間、步行、轉乘與 ETA 變異數的加權分數 |
| 路段產生 | 步行、巴士、LRT 路段 |
| 幾何 | 步行路徑與交通站點幾何 |
| 可解釋輸出 | 步行／等待／乘車分鐘數、分數、壅塞及轉乘緩衝 |

## 📊 概覽

| 指標 | 數值 |
| --- | ---: |
| 交通模式 | 巴士 + LRT |
| 轉乘次數 | 1 |
| 套件內單元測試 | 18 |
| 外部路徑服務 | 0 |

<a id="quick-start"></a>

## 🚀 快速開始

```powershell
npm run build -w @onedirect/transit-navigation
npm run test -w @onedirect/transit-navigation
```

<a id="主要-api"></a>

## 🔌 主要 API

### `buildTransitNetwork(input)`

由路線、LRT 路線／車站與路線幾何建立方向性服務。

### `loadTransitNetwork(provider)`

非同步從 `DataProvider` 載入網絡。

### `calculateJourneyOptions(provider, origin, destination, options?)`

```ts
const journeys = await calculateJourneyOptions(
  provider,
  { lat: 22.1513, lng: 113.5489 },
  { lat: 22.1569, lng: 113.5663 },
  { limit: 4 },
);
```

### `prepareJourneyGeometry(provider, journey)`

為步行路段補上供應商回傳的幾何；若沒有，使用直線備援。

### `findBestJourney(journeys)`

回傳排序清單第一項或 `null`。

### 數學工具 API

所有公式由純函式組成，可直接匯入、測試或在宿主後端重用：

```ts
import {
  haversineMeters,
  urbanDistanceMeters,
  bprSpeedKmh,
  segmentTravelSeconds,
  ewmaSpeed,
  walkingMinutes,
  lrtRideMinutes,
  feasibleTransferWaitMinutes,
  congestionRatio,
  routeScore,
} from "@onedirect/transit-navigation";
```

`calculateJourneyOptions` 與 `buildJourneyOptionsFromServices` 新增可選選項：

```ts
type JourneySearchOptions = {
  limit?: number;
  referenceTime?: Date;
  congestionRatio?: number;       // 0..1.5
  urbanDetourFactor?: number;    // 1.22..1.38
  walkingSlopeFactor?: number;   // >= 1
  transferSafetyBufferMinutes?: number;
  routeScoreWeights?: Partial<RouteScoreWeights>;
  liveWaitMinutes?: (serviceId: string, stopId: string) => number | null;
};
```

<a id="journey-types"></a>

## 📦 行程類型

```ts
type JourneyOption = {
  id: string;
  kind: "direct" | "transfer";
  totalMinutes: number;
  waitMinutes: number;
  walkMinutes: number;
  ridingMinutes: number;
  transferCount: number;
  transferBufferMinutes: number;
  congestionRatio: number;
  etaVarianceMinutes: number;
  score: number;
  badges: string[];
  legs: JourneyLeg[];
};
```

每個 `JourneyLeg` 包含：

- `type`: `walk`、`bus`、`lrt`
- `label`
- `minutes`
- `distanceMeters`
- `from`／`to`
- 選填 `coordinates`
- 選填 `waitMinutes`
- 選填 `waitConfidence`：`realtime` 或 `scheduled`
- 選填 `trafficSaturationRatio`

<a id="routing-rules"></a>

## 🧭 路徑規則

1. 起點接駁步行上限 `1400m`。
2. 目的地接駁步行上限 `1600m`。
3. 轉乘步行上限 `350m`。
4. 下車站必須在上車站之後。
5. 巴士自由流速度預設 `18.6km/h`，再套用 BPR 壅塞模型。
6. LRT 巡航速度 `35km/h`，每站加 `20s` 停留時間。
7. 巴士即時 ETA 由呼叫端提供；沒有即時 ETA 時使用班距／2。
8. LRT 依 `LrtScheduleProfile` 的平日／週末班距區間計算。
9. 轉乘會加入 `2min` 安全緩衝；趕不上時自動等待下一班。

<a id="數學模型"></a>

## 📐 數學模型

公式集中於 [`src/routing/navigation-math.ts`](./src/routing/navigation-math.ts)，路徑規劃只負責把網絡資料套入模型。以下角度均以弧度計算。

### 1. WGS84 球面距離

$$d_{\mathrm{hav}} = 2R \arcsin\!\left(\sqrt{\sin^2\!\left(\frac{\Delta\phi}{2}\right) + \cos(\phi_1)\cos(\phi_2)\sin^2\!\left(\frac{\Delta\lambda}{2}\right)}\right)$$

其中 `R = 6,371,000m`。無效座標回傳 `Infinity`，避免建立虛假行程。

### 2. 澳門街道繞行與步行時間

$$d_{\mathrm{urban}} = \alpha_{\mathrm{urban}} d_{\mathrm{hav}}, \qquad 1.22 \le \alpha_{\mathrm{urban}} \le 1.38$$

$$T_{\mathrm{walk}} = \frac{d_{\mathrm{urban}}\eta_{\mathrm{slope}}}{v_{\mathrm{walk}} \cdot 60}, \qquad v_{\mathrm{walk}} = 1.25\mathrm{m/s}$$

預設 `αurban = 1.28`、`ηslope = 1.08`。兩者均可由搜尋選項覆寫並受範圍驗證。

### 3. BPR 道路壅塞模型

$$v_i(t) = \frac{v_{0,i}}{1 + \alpha \left(\frac{q_i(t)}{C_i}\right)^\beta}$$

$$T_{\mathrm{segment},i} = \frac{L_i}{v_i(t)} + N_{\mathrm{signal},i}\bar{w}_{\mathrm{signal}}(t) + P_{\mathrm{turn},i}$$

$$\bar{w}_{\mathrm{signal}}(t) = 15 + 30 \cdot \min\!\left(1.5, \frac{q_i(t)}{C_i}\right)$$

預設 `α = 0.15`、`β = 4`。巴士路徑規劃每 `450m` 估算一個號誌，路段超過 `800m` 加 `10s` 轉向罰時。

### 4. EWMA 即時速度平滑

$$\hat{v}_i(t) = \gamma v_{\mathrm{obs},i}(t) + (1-\gamma)v_{\mathrm{hist},i}(t), \qquad 0.35 \le \gamma \le 0.65$$

預設 `γ = 0.5`，避免單次交通樣本令 ETA 大幅跳動。

### 5. 巴士／LRT 等待時間

$$W_{\mathrm{scheduled}} = \frac{H(t)}{2}$$

巴士若呼叫端提供有效即時 ETA，使用 `Wbus = ETAlive` 並標記 `realtime`；否則使用班距／2 並標記 `scheduled`。

$$T_{\mathrm{ride,LRT}} = \sum_s \frac{L_s}{v_{\mathrm{LRT}}} + N_{\mathrm{stops}}t_{\mathrm{dwell}}$$

預設 `vLRT = 35km/h`、`tdwell = 20s`。LRT 班距由平日／週末班次表區間決定。

### 6. 轉乘保護

$$R_{\mathrm{transfer}} = T_{\mathrm{walk,transfer}} + \delta_{\mathrm{safety}}$$

若下一班 ETA 早於 `Rtransfer`，等待時間推進至之後第一個可行班次：

$$W_{\mathrm{next}} = ETA_{\mathrm{next}} + \left\lceil\frac{R_{\mathrm{transfer}} - ETA_{\mathrm{next}}}{H}\right\rceil H$$

預設安全緩衝 `δsafety = 2min`。`JourneyOption.transferBufferMinutes` 會保留緩衝時間。

### 7. 門到門行程時間

$$T_{\mathrm{total}} = T_{\mathrm{walk,origin}} + \sum_{k=1}^{M}\left(W_{\mathrm{wait},k} + T_{\mathrm{ride},k} + B_{\mathrm{transfer},k}\right) + T_{\mathrm{walk,destination}}$$

`JourneyOption` 會分別輸出 `walkMinutes`、`waitMinutes`、`ridingMinutes` 及 `transferBufferMinutes`。顯示分鐘向上取整，排序分數使用未取整的原始時間。

### 8. 多目標排序

$$J_{\mathrm{route}} = w_1T_{\mathrm{total}} + w_2T_{\mathrm{walk}} + w_3N_{\mathrm{transfers}} + w_4\sigma_{\mathrm{ETA}}$$

預設 `w1 = 1`、`w2 = 0.25`、`w3 = 2`、`w4 = 0.5`。`score` 越小越優先；分數相同時再以總分鐘數、轉乘次數及穩定 ID 排序。

### 澳門時段壅塞模型

| 時段 | 平日 | 週末 |
| --- | ---: | ---: |
| 07:30–09:30、17:30–19:30 | 0.95 | 0.78 |
| 10:00–17:00 | 0.55 | 0.55 |
| 19:30–23:00 | 0.38 | 0.38 |
| 其他 | 0.24 | 0.24 |

<a id="完整使用範例"></a>

## 🧵 完整使用範例

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";
import {
  calculateJourneyOptions,
  findBestJourney,
  prepareJourneyGeometry,
} from "@onedirect/transit-navigation";

const provider = new MockDataProvider();
const journeys = await calculateJourneyOptions(
  provider,
  { lat: 22.1513, lng: 113.5489 },
  { lat: 22.1569, lng: 113.5663 },
);

const best = findBestJourney(journeys);
if (best) {
  const prepared = await prepareJourneyGeometry(provider, best);
  console.log(prepared.legs);
}
```

<a id="custom-dataprovider"></a>

## 🔌 自訂 DataProvider

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";

class HostNavigationProvider extends MockDataProvider {
  readonly id = "host-navigation";

  override getRouteGeometries() {
    return this.hostGeometry.routes();
  }

  override getWalkingPath(from: Coordinate, to: Coordinate) {
    return this.hostWalking.route(from, to);
  }
}
```

導航套件不應包含路徑服務 URL、Mapbox 權杖或廠商專屬請求。

## ✅ 測試

- 模擬資料直達巴士行程。
- 合成雙服務轉乘。
- Haversine、街道繞行、BPR、號誌延誤、EWMA 及步行公式。
- 即時巴士可用性、LRT 班距區間及轉乘保護。
- 路線分數、壅塞模型、壅塞敏感度及不可達座標。
- 幾何準備。

## 🔒 安全邊界

- 不提交起點／目的地使用者資料。
- 不加入真實路徑端點或 API 憑證。
- 測試資料必須虛構。
- 不記錄精確座標與使用者身分。

## 🤖 AI 協作

修改網絡或路徑規劃前先閱讀 [AGENTS.md](./AGENTS.md)。

## ✅ 適合使用場景

- 由使用者位置尋找巴士或 LRT 行程。
- 需要直達與單次轉乘替代方案。
- 需要在沒有外部路徑服務時套用可解釋的交通感知 ETA。
- 需要把步行、等待、乘車、轉乘緩充分開顯示。
- 想在介面先顯示輕量路段，再為選定行程載入幾何。
- 想把路線排序從前端元件抽離。
- 需要以具確定性的模擬網絡測試路徑規劃。

## 🚫 不適合使用場景

- 需要街道級逐轉向導航。
- 需要超過一程轉乘的最佳化。
- 需要直接呼叫私人路徑後端。
- 需要真實車輛 GPS 資訊源；本套件只接受呼叫端提供的即時巴士等待時間，不會自行連接廠商。

## 🔁 行程生命週期

1. 載入路線、LRT 路線／車站及幾何。
2. 建立方向性服務。
3. 找出起點接駁上車站。
4. 找出目的地下車站。
5. 選擇澳門時段壅塞模型或套用呼叫端覆寫。
6. 產生直達候選。
7. 產生轉乘候選，並套用轉乘保護。
8. 計算步行、等待、乘車時間及 ETA 變異數。
9. 以多目標分數排序並限制結果數量。
10. 只為選定行程準備幾何。

## 🧩 服務模型

```ts
type TransitService = {
  id: string;
  mode: "bus" | "lrt";
  routeId: string | null;
  lineId: string | null;
  label: string;
  color: string;
  directionIndex: number;
  stops: NetworkStop[];
  geometry: Coordinate[];
  headwayMinutes?: number;
  scheduleProfile?: LrtScheduleProfile;
};
```

## 📊 行程比較

| 類型 | 上車 | 下車 | 轉乘 |
| --- | --- | --- | --- |
| 直達 | 同一服務 | 較後站點 | 0 |
| 轉乘 | 第一個服務 | 第二個服務 | 1 次步行轉乘 |

## ⏱️ 時間模型

```text
totalMinutes =
  walkToBoarding
  + waitForFirstService
  + rideFirstService
  + transferWalk
  + waitForSecondService
  + rideSecondService
  + walkToDestination
```

每項時間都保留在輸出中，方便介面顯示或除錯。

## 🗺️ 幾何策略

- 巴士：供應商路線幾何，缺資料時使用站點座標。
- LRT：路線幾何，反向時反轉。
- 步行：供應商步行路徑，失敗時使用直線備援。
- 幾何只在選定行程載入，避免一次計算所有替代方案。

## 🏆 排序

先以多目標分數排序：

1. `score` 升序。
2. 總分鐘數升序。
3. 轉乘次數升序。
4. 穩定行程 ID。

`score` 使用原始、未向上取整的分鐘與呼叫端可覆寫的權重。宿主仍可在回傳結果後加入價格、無障礙或個人偏好作二次排序。

## 🧱 錯誤與限制

- 起點或目的地太遠時回傳空陣列。
- 找不到上車後可下車的站點時不建立候選。
- 轉乘超過 350m 時不建立轉乘候選。
- 幾何供應商失敗時降級為本地座標。
- 目前最多一程轉乘。

<a id="troubleshooting"></a>

## 🧯 疑難排解

### 完全沒有行程

檢查起點／目的地是否在接駁半徑內，以及路線方向是否有順序。

### 只有直達，沒有轉乘

可能轉乘步行超過閾值、兩個服務沒有重疊鄰近範圍，或目的地不在第二個服務的下游。

### 路段次序錯誤

確認 `transferWalk` 插入位置在第一段交通路段與第二段交通路段之間。

### 幾何是直線

供應商沒有回傳幾何，或步行路徑不可用；這是預期備援。

<a id="faq"></a>

## ❓ 常見問題

### 可以加入第二次轉乘嗎？

需要擴充候選模型與排序測試；不要直接把轉乘邏輯塞入介面。

### 為何只準備最佳行程幾何？

減少資料量與計算，替代方案可等選取時再準備。

### 可以改用即時交通嗎？

可以由宿主提供不同速度模型或行程裝飾器，但核心應保持確定性基準。

### 是否包含逐轉向指示？

不包含。此模組只處理交通行程與路段序列。

<a id="roadmap"></a>

## 🗺️ 發展藍圖

- [ ] 多次轉乘候選。
- [x] 隨時間變化的澳門壅塞模型。
- [x] 即時巴士等待與預定 LRT 班距整合。
- [x] 可解釋的多目標行程排序。
- [ ] 票價中繼資料掛鉤。
- [ ] 無障礙感知排序。

<a id="license"></a>

## 📄 授權條款

Apache-2.0，詳見 [LICENSE](../../../LICENSE)。

---

<p align="center"><a href="#">返回頂部</a></p>
