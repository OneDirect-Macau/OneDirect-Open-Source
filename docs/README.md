# 📖 OneDirect 文件

<p align="right">
  <a href="../README.md">專案首頁</a> · <a href="../README.en.md">English (UK) 首頁</a>
</p>

> 雙語文件索引。相同內容收錄於單一文件，每頁先列繁體中文，再列 English (UK)，並使用穩定本機連結，不依賴外部執行期服務。

## 🇭🇰 繁體中文

### 入門

| 文件 | 說明 |
| --- | --- |
| [安裝](./getting-started/INSTALLATION.md) | Node.js／npm 環境需求、安裝、建置、測試及示範 |
| [快速開始](./getting-started/QUICK_START.md) | 最短流程啟動及執行四個核心 |
| [供應商整合](./getting-started/PROVIDER_INTEGRATION.md) | 安全實作宿主 `DataProvider` |

### 架構

| 文件 | 說明 |
| --- | --- |
| [架構](./architecture/ARCHITECTURE.md) | 系統脈絡、資料流及模組組合 |
| [運作流程](./architecture/OPERATING_FLOW.md) | 四段動畫、請求生命週期、引擎職責及估算參數 |
| [模組邊界](./architecture/MODULE_BOUNDARIES.md) | 核心依賴方向、擁有權及擴充規則 |
| [公開來源分類](./architecture/PUBLIC_CLASSIFICATION.md) | 私人技術可公開範圍、module 去向及排除清單 |
| [Package 分類](../packages/README.md) | Core／Auxiliary npm workspaces 及命名規則 |

### 參考

| 文件 | 說明 |
| --- | --- |
| [API 參考](./reference/API_REFERENCE.md) | 四個核心套件的匯出介面與範例 |
| [設定介面規範](./reference/SETTINGS_UI_GUIDELINES.md) | 通用設定階層、元件節奏、主題、無障礙與公開邊界 |
| [Kotlin Transit Kit Core](../kit-core/README.md) | 純 JVM ETA、地圖、運動、導航、時刻表及目錄邏輯 |
| [Kotlin Compose Kit](../kit-compose/README.md) | 可選 ETA 動畫及訊號弧元件 |
| [環境設定](./reference/ENVIRONMENT.md) | `.env.example` 變數及秘密處理 |
| [相容性](./reference/COMPATIBILITY.md) | 執行環境、瀏覽器、ESM 及版本相容性 |

### 操作

| 文件 | 說明 |
| --- | --- |
| [測試](./operations/TESTING.md) | 測試、去敏掃描器、品質閘門及 CI 步驟 |
| [疑難排解](./operations/TROUBLESHOOTING.md) | 常見建置、工作區、示範及型別錯誤 |
| [示範指南](./operations/DEMO_GUIDE.md) | Demo Hub 功能及操作方式 |
| [發佈檢查清單](./operations/RELEASE_CHECKLIST.md) | 公開前完整檢查 |

### 專案

| 文件 | 說明 |
| --- | --- |
| [發展藍圖](./project/ROADMAP.md) | 已規劃功能及長期方向 |
| [常見問題](./project/FAQ.md) | 架構、安全及使用問題 |
| [變更記錄](./project/CHANGELOG.md) | 版本歷史 |

## 文件規則

- 只使用虛構資料。
- 連結至本機檔案，不指向尚未發布的外部文件。
- 保持中英文段落同步。
- 匯出契約變更時，同步更新 API 範例。
- 文件或程式碼變更後執行 `npm run verify`。
