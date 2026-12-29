<p align="right"><a href="./README.md"><strong>繁體中文</strong></a> · <a href="./README.en.md">English (UK)</a></p>

# OneDirect Kotlin Compose Kit

`kit-compose` 係可選嘅 Android Compose 呈現模組，依賴 `kit-core` 嘅純模型，提供可重用嘅 ETA 動畫及訊號弧元件。

## 元件分類

| 元件 | 用途 |
| --- | --- |
| `EtaFlipCounter` | 具 clip 邊界、翻頁動畫同無障礙狀態描述嘅 ETA 數字 |
| `EtaSignalWave` | 依新鮮度顯示內外同心訊號弧 |
| `EtaSignalGeometry` / `EtaFlipMotion`（來自 `kit-core`） | 可供非 Compose 宿主重用嘅幾何及時間模型 |

## 邊界

- 只接受宿主傳入嘅文字、顏色、樣式及狀態。
- 唔包含網絡、認證、商業交易、廣告、位置追蹤或產品文案。
- 真實地圖 SDK 初始化及憑證屬宿主責任。

## 驗證

```powershell
./gradlew :kit-compose:testDebugUnitTest
npm run sanitize
```

需要 JDK 17 或以上及 Android SDK。
