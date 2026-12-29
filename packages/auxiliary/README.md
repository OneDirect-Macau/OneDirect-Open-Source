# 📚 輔助套件

<p align="center">
  <img src="../../assets/readme/other-banner.png" alt="OneDirect 輔助模組橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong> · <a href="./README.en.md">English (UK)</a> ·
  <a href="../../README.md">專案首頁</a>
</p>

<p>
  <kbd>輔助功能</kbd>
  <kbd>可選介面</kbd>
  <kbd>整合示範</kbd>
  <kbd>Apache-2.0</kbd>
</p>

## 🧭 目錄

- [包含內容](#包含內容)
- [核心在哪裡](#四個核心在哪裡)
- [依賴規則](#依賴規則)
- [Demo Hub](#demo-hub)
- [開發流程](#development-workflow)
- [測試策略](#testing-strategy)
- [常見問題](#faq)
- [安全審查](#security-review)
- [授權條款](#license)

> **所有非四大核心功能嘅輔助套件集中喺 `packages/auxiliary`，核心套件不可反向依賴此資料夾。**

<a id="包含內容"></a>

## 📚 包含內容

<p align="center">
  <img src="../../assets/readme/other-flow.svg" alt="輔助模組依賴邊界" width="100%" />
</p>

| 資料夾 | 功能 | 核心？ | 文件 |
| --- | --- | --- | --- |
| `geofencing-engine/` | Haversine、半徑搜尋、最近站點 | 否 | [中文](./geofencing-engine/README.md) · [English (UK)](./geofencing-engine/README.en.md) |
| `map-viewport-ui/` | 聚合、主題、可選 Mapbox 轉接器 | 否 | [中文](./map-viewport-ui/README.md) · [English (UK)](./map-viewport-ui/README.en.md) |
| `demo-hub/` | 簡潔整合介面，觸發四個核心 | 否 | 此總覽 |

<a id="四個核心在哪裡"></a>

## 🧩 四個核心在哪裡？

| 核心 | 位置 |
| --- | --- |
| Bus ETA Engine | [`../core/bus-eta-engine/`](../core/bus-eta-engine/README.md) |
| Data Fetcher & Provider Layer | [`../core/data-fetcher-provider-layer/`](../core/data-fetcher-provider-layer/README.md) |
| Smart Transit Search Keyboard | [`../core/smart-transit-search-keyboard/`](../core/smart-transit-search-keyboard/README.md) |
| Transit Navigation | [`../core/transit-navigation/`](../core/transit-navigation/README.md) |

<a id="依賴規則"></a>

## 🔒 依賴規則

- `geofencing-engine` 可依賴 `data-fetcher-provider-layer`。
- `map-viewport-ui` 可依賴 `data-fetcher-provider-layer`。
- `demo-hub` 可依賴全部核心套件。
- 核心套件不可匯入 `packages/auxiliary`。
- 介面保持功能優先。

<a id="demo-hub"></a>

## 🎬 Demo Hub

`demo-hub` 顯示：

1. 四段供應商優先系統動畫。
2. 供應商計數及 TTL 快取。
3. 下游 ETA。
4. 搜尋建議及動態鍵盤。
5. 行程路段。

```powershell
npm run dev
```

## ➕ 新增輔助套件

1. 建立獨立套件。
2. 加入工作區。
3. 保持核心依賴方向。
4. 加入 README、AGENTS、測試。
5. 在根目錄驗證腳本加入建置／測試。

## 🔒 安全邊界

- 無真實端點、權杖、Cookie、HTTP 標頭、私人網域。
- 示範只用虛構資料。
- 不加入遠端圖磚或地圖樣式 URL。

## 🤖 AI 協作

請閱讀 [AGENTS.md](./AGENTS.md)。

## 🧭 如何選擇輔助套件

| 需求 | 選擇 |
| --- | --- |
| 只要距離／最近站點 | Geofencing Engine |
| 需要將站點顯示在地圖 | Map Viewport UI |
| 想一次操作四個核心 | Demo Hub |
| 需要新的工具函式 | 在此建立新的獨立套件 |

## 🌐 為何集中到 `packages/auxiliary`？

核心模組的版本與測試節奏應保持一致；輔助功能則可能包括介面、距離工具、示範或其他整合輔助。集中之後，根目錄 README 與 AI 代理都能清楚知道哪些功能不是核心契約。

## 📊 模組成熟度

| 模組 | 測試 | 預設網絡 | 可獨立使用 |
| --- | --- | --- | --- |
| 地理圍欄 | 有 | 無 | 是 |
| 地圖介面 | 有 | 無 | 是 |
| Demo Hub | 已驗證建置 | 無 | 僅整合 |

<a id="development-workflow"></a>

## 🔁 開發流程

1. 建立資料夾及套件。
2. 加入根目錄 `workspaces`。
3. 只在需要時依賴 `data-fetcher-provider-layer`。
4. 加入測試、README、AGENTS。
5. 更新 `scripts/verify.mjs`。
6. 執行 `npm run verify`。

<a id="testing-strategy"></a>

## ✅ 測試策略

- 純工具使用單元測試。
- 介面邏輯將投影、聚合、主題拆成純函式。
- Demo Hub 以 Vite 建置驗證整合。
- 所有測試使用虛構資料。

<a id="security-review"></a>

## 🔒 安全審查

- 不接受真實地圖圖磚 URL。
- 不接受正式環境 API 資料。
- 不把權杖放入原始碼。
- 不建立擷取輔助工具。
- 不引入遠端遙測。

<a id="faq"></a>

## ❓ 常見問題

### 輔助套件可否被核心引用？

不可以。若功能成為核心依賴，應升級為正式基礎模組，而不是留在 `packages/auxiliary`。

### Demo Hub 是否為正式介面？

不是，只用作基本驗證及功能展示。

### 地圖介面是否必要？

不是。所有核心功能均可在沒有 Mapbox 或地圖介面下運作。

<a id="license"></a>

## 📄 授權條款

Apache-2.0，詳見 [LICENSE](../../LICENSE)。

---

<p align="center"><a href="#">返回頂部</a></p>
