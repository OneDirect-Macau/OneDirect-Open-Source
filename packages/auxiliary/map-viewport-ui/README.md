# 🗺️ Map Viewport UI

<p align="center">
  <img src="../../../assets/readme/map-banner.png" alt="地圖視窗介面橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong> · <a href="./README.en.md">English (UK)</a> ·
  <a href="../README.md">輔助套件</a>
</p>

<p>
  <kbd>輔助功能</kbd>
  <kbd>React 18</kbd>
  <kbd>站點聚合</kbd>
  <kbd>淺色／深色</kbd>
  <kbd>Apache-2.0</kbd>
</p>

## 🧭 目錄

- [功能](#功能)
- [快速開始](#quick-start)
- [React 範例](#react-example)
- [介面細節](#ui-功能細節)
- [Mapbox](#mapbox)
- [無障礙設計](#accessibility)
- [回應式檢查](#responsive-checks)
- [疑難排解](#troubleshooting)
- [常見問題](#faq)
- [授權條款](#license)

> **可選的交通視窗：聚合、主題、平移、縮放與詳情面板。核心功能不依賴此介面。**

<a id="功能"></a>

## ✨ 功能

| 能力 | 說明 |
| --- | --- |
| 站點聚合 | 感知縮放的確定性分組 |
| 指標平移 | 拖曳地圖表面 |
| 縮放控制 | 放大、縮小、重設 |
| 主題 | 淺色／深色權杖 |
| 詳情面板 | 站點代碼、名稱、路線標籤 |
| Mapbox 轉接器 | 宿主注入 SDK 與樣式 |

<a id="quick-start"></a>

## 🚀 快速開始

```powershell
npm run build -w @onedirect/map-viewport-ui
npm run test -w @onedirect/map-viewport-ui
```

<a id="react-example"></a>

## ⚛️ React 範例

```tsx
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";
import { MapViewport } from "@onedirect/map-viewport-ui";
import "@onedirect/map-viewport-ui/styles.css";

export function Screen() {
  return (
    <MapViewport
      provider={new MockDataProvider()}
      initialTheme="light"
    />
  );
}
```

## ⚙️ 純函式

| 匯出 | 用途 |
| --- | --- |
| `calculateBounds` | 擴張地理邊界 |
| `projectCoordinate` | 將座標轉成像素 |
| `clusterMapPoints` | 建立聚合 |
| `getMapThemeTokens` | 回傳主題色彩 |

<a id="mapbox"></a>

## 🔌 Mapbox

`mountMapboxAdapter()` 接受 SDK、容器、權杖、淺色樣式、深色樣式。預設示範完全離線。

## 🔌 自訂 DataProvider

透過宿主供應商覆寫站點與 LRT 載入。套件不可直接讀取環境秘密。

## ✅ 測試

- 視窗內投影。
- 低縮放聚合。
- 高縮放分離。
- 不同淺色／深色權杖。

## 🔒 安全

- 無真實圖磚端點或樣式 URL。
- `VITE_*` 變數內無伺服器秘密。
- 模擬站點資料保持虛構。

## 🤖 AI 協作

請閱讀 [AGENTS.md](./AGENTS.md)。

<a id="ui-功能細節"></a>

## 🎨 UI 功能細節

- 標記使用固定尺寸，避免聚合轉單點時跳動。
- 平移與按鈕點擊分開處理，避免指標擷取吞掉標記點擊。
- 主題由 CSS 變數及權杖物件控制。
- 詳情面板會量測高度，避免與控制項／圖例重疊。
- 行動視窗避免水平溢位。

## 🧩 元件 API

```tsx
<MapViewport
  provider={provider}
  initialTheme="dark"
  onStopSelect={(stop) => console.log(stop)}
/>
```

## 🔌 Mapbox 轉接器契約

```ts
mountMapboxAdapter({
  sdk,
  container,
  accessToken,
  styleLight,
  styleDark,
  center,
});
```

轉接器只接受宿主提供的 SDK 及設定；套件不保存秘密或樣式 URL。

<a id="accessibility"></a>

## ♿ 無障礙設計

- 地圖按鈕有 `aria-label` 及 `title`。
- 標記使用按鈕語意。
- 停用或選取狀態不應只靠顏色。
- 詳情面板的關閉按鈕必須可用鍵盤操作。

<a id="responsive-checks"></a>

## 📱 回應式檢查

| 視窗 | 已驗證 |
| --- | ---: |
| 桌面 1440×900 | 是 |
| 行動裝置 390×844 | 是 |
| 頁面水平溢位 | 0 |
| 標記裁切 | 0 |

<a id="troubleshooting"></a>

## 🧯 疑難排解

### 標記點擊不開啟詳情面板

確認 `pointerdown` 不會擷取按鈕事件。

### 地圖空白

預設模擬視窗不依賴 Mapbox；若使用轉接器，檢查樣式及權杖注入。

### 控制項與面板重疊

使用量測到的面板高度調整控制項底部偏移。

<a id="faq"></a>

## ❓ 常見問題

### 可否不使用 React？

目前套件是 React 元件；投影／聚合純函式仍可獨立使用。

### 是否包含真實圖磚？

不包含。預設示範完全離線。

### 可否換成 MapLibre？

可以，透過轉接器邊界或以相同資料契約實作不同視窗。

<a id="license"></a>

## 📄 授權條款

Apache-2.0，詳見 [LICENSE](../../../LICENSE)。

---

<p align="center"><a href="#">返回頂部</a></p>
