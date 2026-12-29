# 🧩 Module Boundaries

<p align="right">
  <a href="../README.md">Docs Index</a> · <a href="./ARCHITECTURE.md">Architecture</a>
</p>

## 繁體中文

| Module | Owns | Forbidden |
| --- | --- | --- |
| `packages/core/bus-eta-engine` | Parsing、state、arrival estimation、direction | HTTP、UI、search、navigation |
| `packages/core/data-fetcher-provider-layer` | Contracts、mock、cache、retry、fallback | ETA algorithms、map UI |
| `packages/core/smart-transit-search-keyboard` | Query、ranking、completion、keypad state | Network、ETA、journey routing |
| `packages/core/transit-navigation` | Network、journey、legs、geometry preparation | Provider auth、search UI |
| `packages/auxiliary` | Auxiliary utilities、UI、demo | Core upstream dependency |
| kit-core | Pure Kotlin/JVM ETA、map、motion、navigation、schedule、catalog logic | Network I/O、credentials、Android／Compose／map-SDK types |
| kit-compose | Optional reusable Compose presentation | Product screens、provider clients、authentication、location tracking |

### Allowed imports

```text
bus-eta-engine → data-fetcher-provider-layer
smart-transit-search-keyboard → data-fetcher-provider-layer
transit-navigation → data-fetcher-provider-layer
auxiliary utilities → data-fetcher-provider-layer
demo-hub → all four core packages
kit-compose → kit-core
```

### Forbidden imports

```text
bus-eta-engine → search / navigation
data-fetcher-provider-layer → bus-eta-engine / search / navigation
auxiliary utilities → core reverse dependency from core
kit-core → kit-compose
kit-compose → network / provider / Android app shell
```

### Adding a module

1. Define its single responsibility.
2. Choose whether it needs `DataProvider`.
3. Add typed public contracts.
4. Add deterministic fixtures.
5. Add tests and bilingual README.
6. Register build and tests in root verification.

## 🇬🇧 English

Each module has one responsibility and one public boundary. Core TypeScript modules depend only on the provider layer, while the demo may compose all four cores. `kit-core` remains pure Kotlin/JVM, and `kit-compose` is an optional downstream presentation layer. Private app shells, transports, credentials, operational data, and commercial flows remain outside both public trees.

Before adding a module, define its responsibility, decide whether it needs the provider contract, add deterministic tests and fixtures, provide bilingual documentation, and register it in the root verification flow.
