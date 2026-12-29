# AGENTS.md

## Boundaries

- Optional Android Compose presentation module only.
- May depend on `kit-core`; `kit-core` must never depend on this module.
- Owns reusable animation, drawing, and presentation primitives, not application screens.
- Must not own provider clients, authentication, commercial transactions, analytics, location tracking, or navigation state.

## Conventions

- Keep drawing math and motion frames in `kit-core` when they can be reused off Compose.
- Accept colours, strings, labels, and state from the host instead of embedding product copy.
- Keep components accessible with state descriptions where relevant.
- Add focused Compose unit tests for timing, defaults, and derived values.

## Security

- No endpoints, API keys, tokens, private domains, production assets, or real user data.
- Do not embed map credentials, SDK initialisation, or host configuration.
- Run `npm run sanitize` and `./gradlew :kit-compose:testDebugUnitTest` before finishing.
