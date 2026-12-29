<p align="right"><a href="./README.md">繁體中文</a> · <a href="./README.en.md"><strong>English (UK)</strong></a></p>

# OneDirect Kotlin Compose Kit

`kit-compose` is an optional Android Compose presentation module. It builds on pure models in `kit-core` and provides reusable ETA animation and signal-arc components.

## Classified Components

| Component | Purpose |
| --- | --- |
| `EtaFlipCounter` | Clipped ETA digit flip with an accessible state description |
| `EtaSignalWave` | Inner and outer signal arcs derived from freshness |
| `EtaSignalGeometry` / `EtaFlipMotion` (from `kit-core`) | Geometry and timing models reusable outside Compose |

## Boundaries

- Accepts host-provided text, colours, styles, and state.
- Contains no networking, authentication, commercial transactions, advertising, location tracking, or product copy.
- Map SDK initialisation and credentials remain host responsibilities.

## Verification

```powershell
./gradlew :kit-compose:testDebugUnitTest
npm run sanitize
```

JDK 17 or newer and an Android SDK are required.
