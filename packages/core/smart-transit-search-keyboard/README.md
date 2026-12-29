# ⌨️ Smart Transit Search Keyboard

<p align="center">
  <img src="../../../assets/readme/search-banner.png" alt="Smart Transit Search Keyboard 橫幅" width="100%" />
</p>

<p align="right">
  <strong>繁體中文</strong> · <a href="./README.en.md">English (UK)</a> ·
  <a href="../../../README.md">專案首頁</a>
</p>

<p>
  <kbd>路線搜尋</kbd>
  <kbd>站點搜尋</kbd>
  <kbd>前綴排序</kbd>
  <kbd>動態鍵盤</kbd>
  <kbd>Apache-2.0</kbd>
</p>

## 🧭 目錄

- [問題背景](#這個模組解決什麼問題)
- [功能](#功能)
- [快速開始](#quick-start)
- [主要 API](#主要-api)
- [排序](#ranking)
- [動態鍵盤](#dynamic-keyboard)
- [完整範例](#完整使用範例)
- [自訂 DataProvider](#custom-dataprovider)
- [無障礙設計](#accessibility)
- [疑難排解](#troubleshooting)
- [常見問題](#faq)
- [發展藍圖](#roadmap)
- [授權條款](#license)

> **輸入路線、站點、站碼或全形字符，即時搜尋並只啟用能繼續形成有效結果的按鍵。**

<a id="這個模組解決什麼問題"></a>

## 🧩 這個模組解決什麼問題？

交通搜尋介面通常同時處理正規化、排序、補全與鍵盤停用狀態，導致同一套規則散落在元件中。此套件把搜尋核心與介面分開。

| 問題 | 處理方式 |
| --- | --- |
| 全形 `ＡＰ１` | NFKC 正規化 |
| `B1` 應先出 `B12` | 完全／前綴排序 |
| 站點名稱含路線 ID | 候選別名 |
| 無效按鍵仍可點 | 動態可用性 |
| 輸入與建議不同步 | 控制器狀態 |
| 介面直接查 API | `DataProvider` 搜尋索引 |

<a id="功能"></a>

## ✨ 功能

<p align="center">
  <img src="../../../assets/readme/search-flow.svg" alt="搜尋正規化、排序與鍵盤狀態流程" width="100%" />
</p>

| 功能 | 說明 |
| --- | --- |
| 查詢正規化 | NFKC、小寫、空白／斜線正規化 |
| 統一索引 | 巴士路線、巴士站點、LRT 路線、LRT 車站 |
| 排序 | 完全 ID → 前綴 ID → 包含 ID → 名稱 |
| 補全 | 回傳完整可選前綴 |
| 動態按鍵 | 只啟用能延續有效路線前綴的字元 |
| 控制器 | `setQuery`、`append`、`backspace`、`select` |

## 📊 概覽

| 指標 | 數值 |
| --- | ---: |
| 候選種類 | 4 |
| 套件內單元測試 | 5 |
| 執行期介面相依 | 0 |
| 預設資料來源 | `DataProvider` |

<a id="quick-start"></a>

## 🚀 快速開始

```powershell
npm run build -w @onedirect/smart-transit-search-keyboard
npm run test -w @onedirect/smart-transit-search-keyboard
```

<a id="主要-api"></a>

## 🔌 主要 API

### `normalizeSearchQuery(value)`

```ts
normalizeSearchQuery("  ＡＰ １ ");
// "ap1"
```

### `createSearchIndex(provider)`

由供應商載入路線、站點、LRT 路線與車站，建立統一候選。

### `searchTransit(provider, query, options?)`

```ts
const results = await searchTransit(provider, "B1", {
  limit: 10,
  kinds: ["route", "stop"],
});
```

### `SearchResult`

```ts
type SearchResult = {
  candidate: SearchCandidate;
  score: number;
  matchType:
    | "exact-id"
    | "prefix-id"
    | "contains-id"
    | "exact-name"
    | "contains-name";
};
```

### `SmartTransitSearchController`

```ts
const controller = new SmartTransitSearchController(candidates);

controller.setQuery("B");
controller.append("1");
controller.backspace();
controller.select("B12");
controller.getState();
```

<a id="ranking"></a>

## 🏆 排序

| 配對方式 | 分數 |
| --- | ---: |
| 完全路線 ID | `1000` |
| 完全名稱 | `900` |
| 路線前綴 | `820` |
| 路線 ID 包含查詢 | `560` |
| 名稱包含查詢 | `420` |

決勝規則使用數字感知的路線 ID 排序，確保結果穩定。

<a id="dynamic-keyboard"></a>

## ⌨️ 動態鍵盤

```ts
const keys = buildKeyAvailability("B1", candidates, [
  "1", "2", "3",
]);
```

對 `B1`：

- `1` 停用，因 `B11` 不存在。
- `2` 啟用，因 `B12` 存在。
- `3` 停用。

## ✨ 補全

`completionSuggestions("B", candidates)` 會回傳例如 `b12`、`b27` 的完整前綴，讓介面可以直接顯示建議標籤。

<a id="完整使用範例"></a>

## 🧵 完整使用範例

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";
import {
  SmartTransitSearchController,
  createSearchIndex,
  searchTransit,
} from "@onedirect/smart-transit-search-keyboard";

const provider = new MockDataProvider();
const index = await createSearchIndex(provider);
const controller = new SmartTransitSearchController(index);

console.log(await searchTransit(provider, "Harbor"));
console.log(controller.append("B").suggestions);
```

<a id="custom-dataprovider"></a>

## 🔌 自訂 DataProvider

```ts
import { MockDataProvider } from "@onedirect/data-fetcher-provider-layer";

class HostSearchProvider extends MockDataProvider {
  readonly id = "host-search";

  override getRoutes() {
    return this.hostClient.routes();
  }

  override getStops() {
    return this.hostClient.stops();
  }
}
```

搜尋模組不保存端點、憑證、快取或廠商回應。

## ✅ 測試

- 全形正規化。
- 完全路線排序。
- 路線／站點供應商搜尋。
- 停用按鍵。
- 附加、補全、退格。

## 🔒 安全邊界

- 不加入遠端自動補全端點。
- 不記錄查詢與位置／使用者身分。
- 搜尋索引必須由注入的供應商建立。

## 🤖 AI 協作

修改排序或鍵盤狀態前先閱讀 [AGENTS.md](./AGENTS.md)。

## ✅ 適合使用場景

- 路線號碼有字母前綴或後綴，例如 `AP1`、`25AX`。
- 使用者會輸入全形字符或不同大小寫。
- 你需要在沒有鍵盤彈出的情況下提供虛擬鍵盤。
- 你想同時搜尋路線及站點。
- 你需要穩定的排序及補全。

## 🚫 不適合使用場景

- 需要伺服器端全文搜尋引擎。
- 需要地址地理編碼。
- 需要保存使用者搜尋歷史。
- 需要直接呼叫第三方自動補全 API。

## 🧩 搜尋候選模型

```ts
type SearchCandidate = {
  id: string;
  kind: "route" | "stop" | "lrt-line" | "lrt-station";
  title: string;
  subtitle: string;
  aliases: string[];
  routeIds: string[];
};
```

`aliases` 用於路線代碼、車站代碼、路線成員關係及描述變體。

## 🏆 排序範例

| 查詢 | 預期首位 |
| --- | --- |
| `AP1` | 完全符合的路線 AP1 |
| `AP` | AP 前綴路線 |
| `B1` | B12 排在僅符合描述之前 |
| `Harbor` | 名為 Harbor North 的站點 |
| `l1` | LRT 車站代碼 L101 |

## ⌨️ 鍵盤設計

虛擬鍵盤不是單純顯示所有字母，而是根據候選前綴動態啟用／停用。

```text
查詢 = B
有效下一個數字 = 1, 2

查詢 = B1
有效下一個數字 = 2
```

此設計可減少無效輸入，但使用者仍可退格。

## 🔁 控制器生命週期

1. `createSearchIndex(provider)`
2. `new SmartTransitSearchController(index)`
3. 由輸入事件呼叫 `setQuery()`
4. 由鍵盤呼叫 `append()`
5. 由刪除鍵呼叫 `backspace()`
6. 由建議結果呼叫 `select()`
7. 呼叫 `getState()` 以渲染建議及按鍵

## 🧩 介面整合

React、Vue、Svelte 或原生介面都可以使用控制器。套件不包含 React 元件，避免介面框架成為核心相依。

<a id="accessibility"></a>

## ♿ 無障礙設計

- 輸入應有標籤。
- 停用按鍵要使用真正的 `disabled` 屬性。
- 建議應為可用鍵盤操作的按鈕。
- 即時結果數量可用 `aria-live`。
- 不要只靠顏色表示啟用／停用。

<a id="troubleshooting"></a>

## 🧯 疑難排解

### 搜尋 `ＡＰ１` 沒有結果

確認查詢經過 `normalizeSearchQuery`；測試使用 NFKC。

### 鍵盤全部停用

檢查候選索引是否成功載入，以及前綴是否真的存在。

### 路線與站點排序不合理

檢查別名及分數；不要用介面再私自重排。

### 選取後輸入沒有更新

`select()` 會回傳選取結果；介面仍需將控制器狀態寫回輸入。

<a id="faq"></a>

## ❓ 常見問題

### 為何站點 ID 使用代碼？

顯示及搜尋通常以車站代碼操作；`id` 可保留在副標題或宿主映射。

### 是否可以搜尋 LRT 路線？

可以，候選種類為 `lrt-line`。

### 排序是否支援模糊錯字？

目前是正規化的完全／前綴／包含配對，不包含編輯距離。

### 是否會保存查詢？

套件不提供持久化。

<a id="roadmap"></a>

## 🗺️ 發展藍圖

- [ ] 可選的模糊配對。
- [ ] 拼音／葡萄牙語別名。
- [ ] 排序權重設定。
- [ ] 結果類別分組。

<a id="license"></a>

## 📄 授權條款

Apache-2.0，詳見 [LICENSE](../../../LICENSE)。

---

<p align="center"><a href="#">返回頂部</a></p>
