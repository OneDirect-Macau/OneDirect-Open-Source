# ⚙️ Settings UI Guidelines

<p align="right">
  <a href="../README.md">Docs Index</a>
</p>

## 繁體中文

### 範圍

本規範整理可重用的交通應用設定頁資訊架構、版面節奏、狀態與無障礙要求。只描述宿主可獨立實作的介面契約，不綁定任何地圖供應商、帳戶服務或後端資料格式。

### 資訊架構

根設定頁使用穩定的功能分組，子頁只處理單一主題：

| 分組 | 建議頁面 | 主要內容 |
| --- | --- | --- |
| 顯示與地圖 | 外觀、地圖樣式、標籤大小 | 主題、對比、站名與路線標籤密度 |
| 導航與偏好 | 交通偏好、路線優先、步行速度 | 路線排序、轉乘及步行假設 |
| 即時資料 | 重新整理間隔、顯示效能 | 更新頻率、動畫與弱網提示 |
| 通知 | 路線與服務提示 | 使用者主動選擇的通知類型 |
| 無障礙 | 文字大小、動態效果 | 可讀性與減少動態效果 |
| 語言 | 介面語言 | 語言選項及即時套用 |
| 個人資料 | 已儲存項目、常用地點、儲存空間、私隱 | 只顯示使用者可管理及清除的本機資料 |
| 關於與協助 | 關於、說明、意見回饋、版本資訊 | 公開資訊與宿主支援入口 |

根頁面可提供搜尋。帳戶與外部服務由宿主按需要接入，不應成為使用核心交通功能的門檻。

### 元件節奏

| 元件 | 規範 |
| --- | --- |
| 分組卡片 | 圓角 `20dp`，全闊，卡片內列高度一致 |
| 根頁面圖示列 | `56dp` 高、左側 `24dp` 單線圖示、`16dp` 圖示與文字間距 |
| 子頁文字列 | `54dp` 高、無左側圖示、可加目前值或單一尾巴操作 |
| 分隔線 | `0.5dp` 高，起點內縮 `16dp` |
| 尾巴箭嘴 | 單一 `22dp` 圓角線條，禁止與 Material 預設箭嘴重複 |
| 開關列 | `54dp` 高，文字與開關垂直置中 |
| 圓形工具按鈕 | `44dp` 命中範圍、`22dp` 圖示 |
| 主要操作 | `50dp` 高、全闊、忙碌時以進度指示取代文字 |
| 區段標題 | 上方 `20dp`、下方 `8dp`，次要文字樣式 |
| 輔助說明 | `12.5sp`、行高 `18sp`，不取代主要狀態文字 |

### 互動與狀態

1. 單一導覽堆疊：返回只退回上一層，不在多個 Back Handler 重複攔截。
2. 選擇頁使用勾選記號，不可只靠背景顏色表示已選項目。
3. 開關即時生效；需要重新連線或重新載入時，以列內次要文字說明。
4. 破壞性操作必須有清楚名稱及復原或確認路徑；滑動操作不可成為唯一入口。
5. 長列表只有一個滾動擁有者。面板位移與列表滾動不得互相搶手勢。
6. 輸入框失去焦點或提交時才驗證；錯誤文字貼近對應欄位。
7. 動態效果尊重系統減少動態效果設定；狀態變化不可只靠動畫傳達。

### 主題 token

宿主應提供一致的淺色／深色 token，不在個別頁面硬編碼：

| Token | 用途 |
| --- | --- |
| `background` | 頁面背景 |
| `card` | 分組卡片 |
| `divider` | 列分隔線 |
| `primaryText` | 主要文字 |
| `secondaryText` | 目前值、說明及區段標題 |
| `iconTint` | 根頁面圖示 |
| `chevron` | 尾巴箭嘴 |
| `accent` | 已選開關、主要操作 |
| `danger` | 破壞性操作 |
| `trackOff` | 關閉狀態開關軌道 |
| `fieldBorder` | 輸入欄位邊框 |

### 字體與數字

- 根頁面標題使用 `16sp Medium`，子頁標題使用 `16sp Regular`，頂欄標題使用 `17sp SemiBold`。
- 路線編號、時間、距離及 ETA 使用等寬數字特性，避免更新時水平跳動。
- 數字與拉丁字可使用窄體，CJK 字保留系統或產品主要中文字體；同一行不可混用多於兩套字體。
- 字體縮放時保留單行截斷與完整無障礙標籤，不可把重要狀態裁切。

### 無障礙

- 所有可操作列至少有 `44dp` 命中範圍。
- 圖示若無可見文字，必須有 `contentDescription`；裝飾圖示則明確設為空。
- 開關、已選頁面、載入及錯誤狀態需有語意狀態，不可只靠色彩或動態效果。
- 文字與背景符合對比要求；深色模式不可只用反轉色代替重新調色。
- 返回、關閉、主要操作及破壞性操作的名稱應具體描述結果。

### 公開邊界

- 文件與範例只使用虛構資料。
- 不在設定規範內保存憑證、私人端點、帳戶 Token 或追蹤識別碼。
- 資料保留、帳戶同步及供應商設定由宿主定義並公開說明，不放入共用核心演算法。

## 🇬🇧 English

### Scope

These guidelines describe reusable settings information architecture, layout rhythm, state handling, and accessibility for transit applications. They are host-implementable contracts and do not bind any map vendor, account service, or backend response shape.

### Information Architecture

The root settings screen uses stable capability groups; each child page owns one topic:

| Group | Suggested pages | Main content |
| --- | --- | --- |
| Appearance & map | Appearance, map style, label size | Theme, contrast, stop and route label density |
| Navigation & preference | Transport preference, route priority, walking speed | Ranking, transfer, and walking assumptions |
| Live data | Refresh interval, display performance | Update cadence, animation, weak-network messaging |
| Notifications | Route and service alerts | User-selected notification categories |
| Accessibility | Text size, motion | Readability and reduced-motion behavior |
| Language | Interface language | Language options applied immediately |
| Personal data | Saved items, frequent places, storage, privacy | User-managed local data and deletion controls |
| About & help | About, help, feedback, version | Public information and host support entry points |

Search may be offered on the root screen. Account and external-service integration belong to the host and must not gate core transit functionality.

### Component Rhythm

| Component | Rule |
| --- | --- |
| Group card | `20dp` radius, full width, consistent row height |
| Root icon row | `56dp` high, `24dp` line icon at start, `16dp` icon-to-text gap |
| Subpage text row | `54dp` high, no leading icon, optional value and one trailing action |
| Divider | `0.5dp` high with a `16dp` start inset |
| Trailing chevron | One `22dp` rounded stroke; never combine with a framework default arrow |
| Switch row | `54dp` high with label and switch vertically centered |
| Circular tool button | `44dp` target with a `22dp` icon |
| Primary action | `50dp` high, full width, progress replaces text while busy |
| Section header | `20dp` top and `8dp` bottom spacing with secondary text |
| Supporting note | `12.5sp` with `18sp` line height; never replaces primary status text |

### Interaction and State

1. Use one navigation stack; Back returns one level and is not intercepted twice.
2. Choice pages use a check mark, not background color alone.
3. Switches apply immediately; if a reconnect or reload is required, explain it inline.
4. Destructive actions require explicit naming plus confirmation or recovery. A swipe is never the only route to the action.
5. Long lists have one scroll owner. Panel translation and list scrolling must not compete for gestures.
6. Validate fields on blur or submit and keep error text next to the field.
7. Motion respects reduced-motion preferences; animation cannot be the only state signal.

### Theme Tokens

The host provides consistent light and dark tokens rather than hard-coding color in individual pages:

| Token | Purpose |
| --- | --- |
| `background` | Page background |
| `card` | Grouped card surface |
| `divider` | Row separator |
| `primaryText` | Primary text |
| `secondaryText` | Current value, notes, section labels |
| `iconTint` | Root row icon |
| `chevron` | Trailing disclosure chevron |
| `accent` | Enabled switch and primary action |
| `danger` | Destructive action |
| `trackOff` | Disabled switch track |
| `fieldBorder` | Text-field border |

### Typography and Numerals

- Root row labels use `16sp Medium`; subpage rows use `16sp Regular`; top-bar titles use `17sp SemiBold`.
- Route numbers, clocks, distances, and ETA values use tabular numerals to avoid horizontal movement during updates.
- Condensed type may be used for Latin letters and digits while CJK text keeps the product's primary text family. A line should use no more than two families.
- At larger font scales, preserve readable truncation and complete accessible labels. Never clip an essential status.

### Accessibility

- Every interactive row offers at least a `44dp` target.
- Icon-only actions require a description; decorative icons use an empty description.
- Switches, selected choices, loading, and errors expose semantic state and do not rely on color or motion alone.
- Text and surfaces meet contrast requirements; dark mode is retuned rather than blindly inverted.
- Back, close, primary, and destructive controls name the outcome they produce.

### Public Boundary

- Documentation and examples use fictional data only.
- Settings guidance must not store credentials, private endpoints, account tokens, or tracking identifiers.
- Data retention, account synchronization, and provider configuration remain host-owned and documented by the host rather than embedded in shared core algorithms.

---

<p align="center">
  <a href="#">返回頂部</a>
</p>
