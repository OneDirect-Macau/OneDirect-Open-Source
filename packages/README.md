<p align="right"><a href="./README.md"><strong>繁體中文</strong></a> · <a href="./README.en.md">English (UK)</a></p>

# 📦 OneDirect Packages

所有 npm workspaces 都集中喺 `packages/`。資料夾名稱直接描述責任，唔使用 `01`、`02` 呢類排列數字，避免目錄名同時充當版本、優先次序或執行順序。

## 分類

### Core

| Package | Responsibility | Documentation |
| --- | --- | --- |
| [`bus-eta-engine/`](./core/bus-eta-engine/README.md) | ETA parsing、state、arrival estimation、direction matching | [中文](./core/bus-eta-engine/README.md) · [English (UK)](./core/bus-eta-engine/README.en.md) |
| [`data-fetcher-provider-layer/`](./core/data-fetcher-provider-layer/README.md) | Shared contracts、providers、cache、retry、fallback | [中文](./core/data-fetcher-provider-layer/README.md) · [English (UK)](./core/data-fetcher-provider-layer/README.en.md) |
| [`smart-transit-search-keyboard/`](./core/smart-transit-search-keyboard/README.md) | Query、ranking、completion、keyboard state | [中文](./core/smart-transit-search-keyboard/README.md) · [English (UK)](./core/smart-transit-search-keyboard/README.en.md) |
| [`transit-navigation/`](./core/transit-navigation/README.md) | Network、journey、legs、routing maths、geometry | [中文](./core/transit-navigation/README.md) · [English (UK)](./core/transit-navigation/README.en.md) |

### Auxiliary

| Package | Responsibility | Documentation |
| --- | --- | --- |
| [`geofencing-engine/`](./auxiliary/geofencing-engine/README.md) | Distance、radius search、nearest stops | [中文](./auxiliary/geofencing-engine/README.md) · [English (UK)](./auxiliary/geofencing-engine/README.en.md) |
| [`map-viewport-ui/`](./auxiliary/map-viewport-ui/README.md) | Optional map projection、clustering、theme adapter | [中文](./auxiliary/map-viewport-ui/README.md) · [English (UK)](./auxiliary/map-viewport-ui/README.en.md) |
| [`demo-hub/`](./auxiliary/demo-hub/) | Minimal integration surface | [Overview](./auxiliary/README.md) |

## 命名與依賴規則

- 使用小寫 kebab-case 描述套件職責；唔加入數字、排序或顏色前綴。
- `packages/core` 入面，除 `data-fetcher-provider-layer` 外，各核心套件只可依賴 provider layer；核心套件之間不可互相匯入。
- `packages/auxiliary` 可以提供 UI、工具及整合示範，但不可成為核心套件嘅上游依賴。
- 新套件要同步更新 `package.json`、`package-lock.json`、文件、測試及 `scripts/verify.mjs`。

完整邊界見 [模組邊界](../docs/architecture/MODULE_BOUNDARIES.md) 及 [公開來源分類](../docs/architecture/PUBLIC_CLASSIFICATION.md)。
