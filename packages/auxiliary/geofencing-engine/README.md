# 📍 Geofencing Engine

<p align="center">
  <img src="../../../assets/readme/geofencing-banner.png" alt="Geofencing Engine 橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong> · <a href="./README.en.md">English (UK)</a> ·
  <a href="../README.md">輔助套件</a>
</p>

<p>
  <kbd>輔助功能</kbd>
  <kbd>Haversine</kbd>
  <kbd>鄰近站點</kbd>
  <kbd>Apache-2.0</kbd>
</p>

## 🧭 目錄

- [功能](#功能)
- [快速開始](#quick-start)
- [範例](#example)
- [使用場景](#使用場景)
- [API 細節](#api-details)
- [效能](#效能)
- [測試](#tests)
- [疑難排解](#troubleshooting)
- [常見問題](#faq)
- [授權條款](#license)

> **計算 WGS84 距離、半徑內站點及每條路線最近的一站。**

<a id="功能"></a>

## ✨ 功能

| 函式 | 說明 |
| --- | --- |
| `distanceInMeters` | Haversine 球面距離 |
| `isCoordinate` | WGS84 型別守衛 |
| `assertCoordinate` | 驗證並回傳領域錯誤 |
| `findNearbyStops` | 半徑篩選及距離排序 |
| `findNearestStopPerRoute` | 每條路線一個最近站點 |

<a id="quick-start"></a>

## 🚀 快速開始

```powershell
npm run build -w @onedirect/geofencing-engine
npm run test -w @onedirect/geofencing-engine
```

<a id="example"></a>

## 🧵 範例

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";
import { findNearbyStops } from "@onedirect/geofencing-engine";

const provider = new MockDataProvider();
const nearby = await findNearbyStops(
  provider,
  { lat: 22.1512, lng: 113.5488 },
  { radiusMeters: 750, limit: 20 },
);
```

## 📦 輸入與輸出

| 輸入 | 驗證 |
| --- | --- |
| `lat` | `-90..90` |
| `lng` | `-180..180` |
| `radiusMeters` | `> 0` |
| `limit` | 正整數 |

輸出：

```ts
type NearbyStop = {
  stop: TransitStop;
  distanceMeters: number;
};
```

## 🔌 自訂 DataProvider

只需要 `getStops()`。宿主供應商可從任何後端映射 `TransitStop[]`，但不可把端點或 HTTP 標頭放入本套件。

<a id="tests"></a>

## ✅ 測試

- 相同座標回傳零。
- 已知緯度距離。
- 無效座標。
- 半徑邊界。
- 每條路線最近站點。

## 🔒 安全

模擬座標必須保持虛構。不要記錄使用者位置。

## 🤖 AI 協作

請閱讀 [AGENTS.md](./AGENTS.md)。

<a id="使用場景"></a>

## 🌐 使用場景

- 以 GPS 找附近 1km 內站點。
- 每條路線只顯示最近站點。
- 在導航前進行接駁站點篩選。
- 為地圖視窗進行距離排序。

## 📐 Haversine 公式

```text
a = sin²(Δφ/2) + cos φ1 · cos φ2 · sin²(Δλ/2)
c = 2 · atan2(√a, √(1−a))
d = R · c
```

此套件使用 `asin` 版本並將 Haversine 值限制於 `0..1`。

<a id="api-details"></a>

## 🔌 API 細節

### `distanceInMeters(from, to, radius?)`

- 預設地球半徑 `6_371_000`。
- 回傳公尺。
- 無效座標會拋出 `CoordinateValidationError`。

### `findNearbyStops`

- 路線篩選可選。
- `limit` 預設 `50`。
- 排序先距離、再站點 ID。

### `findNearestStopPerRoute`

- 會為每個路線 ID 保留最近候選。
- 同一站服務多條路線時可被多條路線選中。

<a id="效能"></a>

## ⚡ 效能

時間複雜度為 `O(stops × routesPerStop)`，對一般數百至數千站點足夠。若需要更大資料集，宿主可加入地理空間索引，再以相同輸出契約回傳。

<a id="troubleshooting"></a>

## 🧯 疑難排解

### 所有距離都是 `Infinity`

檢查座標是否為有限 WGS84 值。

### 最近站點不在預期路線

檢查 `routeIds` 是否完整；本模組依賴供應商資料。

### 半徑邊界不穩定

距離計算是浮點運算；測試應使用容差或明確邊界測試資料。

<a id="faq"></a>

## ❓ 常見問題

### 是否支援多邊形？

目前只支援半徑搜尋。

### 是否計算步行路線？

不計算；只計算直線地理距離。

### 是否會快取供應商？

不會；快取由供應商層負責。

<a id="license"></a>

## 📄 授權條款

Apache-2.0，詳見 [LICENSE](../../../LICENSE)。

---

<p align="center"><a href="#">返回頂部</a></p>
