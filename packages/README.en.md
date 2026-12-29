<p align="right"><a href="./README.md">繁體中文</a> · <a href="./README.en.md"><strong>English (UK)</strong></a></p>

# 📦 OneDirect Packages

All npm workspaces live under `packages/`. Folder names describe responsibility directly; numeric ordering prefixes such as `01` or `02` are intentionally avoided because they do not convey ownership or execution order.

## Classification

### Core

| Package | Responsibility | Documentation |
| --- | --- | --- |
| [`bus-eta-engine/`](./core/bus-eta-engine/README.en.md) | ETA parsing, state, arrival estimation, direction matching | [English (UK)](./core/bus-eta-engine/README.en.md) · [繁體中文](./core/bus-eta-engine/README.md) |
| [`data-fetcher-provider-layer/`](./core/data-fetcher-provider-layer/README.en.md) | Shared contracts, providers, cache, retry, fallback | [English (UK)](./core/data-fetcher-provider-layer/README.en.md) · [繁體中文](./core/data-fetcher-provider-layer/README.md) |
| [`smart-transit-search-keyboard/`](./core/smart-transit-search-keyboard/README.en.md) | Query, ranking, completion, keyboard state | [English (UK)](./core/smart-transit-search-keyboard/README.en.md) · [繁體中文](./core/smart-transit-search-keyboard/README.md) |
| [`transit-navigation/`](./core/transit-navigation/README.en.md) | Network, journey, legs, routing maths, geometry | [English (UK)](./core/transit-navigation/README.en.md) · [繁體中文](./core/transit-navigation/README.md) |

### Auxiliary

| Package | Responsibility | Documentation |
| --- | --- | --- |
| [`geofencing-engine/`](./auxiliary/geofencing-engine/README.en.md) | Distance, radius search, nearest stops | [English (UK)](./auxiliary/geofencing-engine/README.en.md) · [繁體中文](./auxiliary/geofencing-engine/README.md) |
| [`map-viewport-ui/`](./auxiliary/map-viewport-ui/README.en.md) | Optional map projection, clustering, theme adapter | [English (UK)](./auxiliary/map-viewport-ui/README.en.md) · [繁體中文](./auxiliary/map-viewport-ui/README.md) |
| [`demo-hub/`](./auxiliary/demo-hub/) | Minimal integration surface | [Overview](./auxiliary/README.en.md) |

## Naming and Dependency Rules

- Use lowercase kebab-case names that describe package responsibility; do not add numeric, ordering, or colour prefixes.
- Inside `packages/core`, every package other than `data-fetcher-provider-layer` may depend only on the provider layer; core packages must not import one another.
- `packages/auxiliary` may provide UI, utilities, and integration demos, but must never become an upstream dependency of a core package.
- A new package must update `package.json`, `package-lock.json`, documentation, tests, and `scripts/verify.mjs`.

See [Module Boundaries](../docs/architecture/MODULE_BOUNDARIES.md) and [Public Source Classification](../docs/architecture/PUBLIC_CLASSIFICATION.md) for the full rules.
