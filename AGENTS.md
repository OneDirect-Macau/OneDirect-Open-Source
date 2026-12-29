# AGENTS.md

## Architecture & Boundaries

```text
packages/core/data-fetcher-provider-layer
    ↑
    ├── packages/core/bus-eta-engine
    ├── packages/core/smart-transit-search-keyboard
    └── packages/core/transit-navigation

packages/auxiliary = auxiliary only

kit-compose
    ↓
kit-core (pure Kotlin/JVM, no Android or network SDK)
```

- `packages/core/data-fetcher-provider-layer` owns shared contracts, providers, mock data, cache, retry, and fallback.
- `bus-eta-engine`, `smart-transit-search-keyboard`, and `transit-navigation` must not import one another directly.
- No module in `packages/auxiliary` may become an upstream dependency of a core module.
- `packages/auxiliary/demo-hub` may depend on the four core packages because it is an integration surface.
- `kit-core` is the pure Kotlin/JVM implementation of reusable transit logic and must not depend on Android, Compose, map SDKs, or network clients.
- `kit-compose` is an optional presentation layer that may depend on `kit-core`; the dependency never runs in reverse.
- Keep UI functional and minimal. Core algorithm changes take priority over presentation work.

## Core Ownership

| Module | Owns | Must not own |
| --- | --- | --- |
| `packages/core/bus-eta-engine` | ETA parsing, state, arrival estimation, direction matching | HTTP, provider implementation, UI |
| `packages/core/data-fetcher-provider-layer` | Contracts, providers, cache, retry, fallback, fixtures | ETA UI, search UI, navigation logic |
| `packages/core/smart-transit-search-keyboard` | Query normalization, ranking, dynamic keyboard state | Real APIs, route geometry, ETA |
| `packages/core/transit-navigation` | Network construction, journey candidates, legs, geometry preparation | Search keyboard UI, provider auth |
| `packages/auxiliary` | Geofencing, optional map UI, integration demo | New mandatory dependencies for core modules |
| `kit-core` | Pure Kotlin catalog, ETA, map, motion, routing math, timetable, clustering, and timing policies | Network I/O, credentials, Android/Compose/map-SDK types |
| `kit-compose` | Optional reusable Compose animation and presentation primitives | Product screens, provider clients, authentication, location tracking |

## Coding Conventions

- TypeScript strict mode is mandatory.
- Accept untrusted external payloads as `unknown` and return typed domain objects.
- Use fixed clocks, fixed data, and deterministic ordering in tests.
- Provider calls must receive a `DataProvider` instance; no singleton network client.
- Remove stale `dist` and `.test-dist` in package scripts before build/test.
- Kotlin logic in `kit-core` must stay JVM-pure with explicit time zones, clocks, and geometry inputs.
- Compose-specific code belongs only in `kit-compose`; reusable geometry and motion belong in `kit-core`.
- Every behavior change requires a focused unit test.

## Security & Privacy Rules

- Never add operational URLs, government endpoints, private domains, IPs, tokens, cookies, auth headers, signatures, scraping selectors, or User-Agent spoofing.
- Never copy production payloads, coordinates, credentials, or request metadata into fixtures.
- All fixtures must be fictional and intentionally authored.
- Real authentication and network access belong to a host-owned `DataProvider`, never the public frontend or core package.
- Never import provider names, endpoint paths, signed request logic, account flows, commercial checkout identifiers, surveys, analytics, user location, production timetables, or proprietary model assets.
- Never commit `.env`, keystores, signing profiles, `local.properties`, service-account files, APK/IPA bundles, or private keys.
- Follow `docs/architecture/PUBLIC_CLASSIFICATION.md` before syncing any private implementation into this repository.

## How to Extend

- Shared contract changed: update `packages/core/data-fetcher-provider-layer/src/contracts`, `MockDataProvider`, fixtures, and affected package tests.
- ETA changed: update `packages/core/bus-eta-engine/src/eta` and `packages/core/bus-eta-engine/test/eta.test.ts`.
- Search changed: update `packages/core/smart-transit-search-keyboard/src/search` or `packages/core/smart-transit-search-keyboard/src/keyboard` and corresponding tests.
- Navigation changed: update `packages/core/transit-navigation/src/network` or `packages/core/transit-navigation/src/routing`; add direct, transfer, unreachable, and geometry cases.
- Auxiliary feature changed: keep it under `packages/auxiliary` and preserve core dependency direction.
- Kotlin ETA/map/motion/navigation/schedule changed: update the owning package under `kit-core/src/main/kotlin/io/onedirect/kit/` and its JUnit tests.
- Compose presentation changed: update `kit-compose` and keep product copy and host state outside it.
- Before finishing, run `npm run verify`, `./gradlew :kit-core:test`, and `./gradlew :kit-compose:testDebugUnitTest`.
