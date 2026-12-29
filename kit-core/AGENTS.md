# AGENTS.md

## Boundaries

- Pure Kotlin/JVM transit logic; no Android framework, Compose, or map-SDK types.
- Owns reusable ETA, map, motion, navigation, schedule, geo, catalog, cluster, and visual models.
- May parse or validate caller-supplied data, but must never perform network I/O.
- Remote loading, authentication, storage policy, and telemetry belong to the host application.
- `kit-compose` may depend on this module; this module must not depend on `kit-compose`.

## Conventions

- Accept untrusted external payloads as raw strings or JSON and return typed values or typed exceptions.
- Accept clocks, time zones, and geometry as explicit parameters.
- Keep ordering deterministic with stable tie-breakers.
- Every behavior change requires focused JUnit tests using fictional coordinates and times.
- Keep comments generic; do not copy product-specific route lists, operator rules, or asset paths.

## Security

- Never add operational URLs, provider names, private hosts, IPs, tokens, cookies, auth headers, signatures, or request metadata.
- Never include real stop coordinates, live payloads, production timetables, user locations, commercial transaction identifiers, or signing configuration.
- Samples and tests must remain fictional.
- Run `npm run sanitize` and `./gradlew :kit-core:test` before finishing.

## Extend

- ETA behavior: `src/main/kotlin/io/onedirect/kit/eta/`.
- Map policy and geometry: `src/main/kotlin/io/onedirect/kit/map/`.
- Vehicle or timetable motion: `src/main/kotlin/io/onedirect/kit/motion/`.
- Routing math and journey timing: `src/main/kotlin/io/onedirect/kit/navigation/`.
- Timetable expansion: `src/main/kotlin/io/onedirect/kit/schedule/`.
