# 📋 Changelog

<p align="right">
  <a href="../README.md">Docs Index</a>
</p>

## Unreleased

### Added

- Haversine-based Macau urban distance and walking-time model.
- BPR congestion, signal delay, turn penalty, and EWMA speed smoothing.
- Live bus wait fallback, scheduled LRT headway, and missed-transfer protection.
- Explainable walk／wait／ride／transfer-buffer metrics and multi-objective ranking.
- Full mathematical model documentation in Chinese and English.
- Kotlin route-map display policy for direction-specific stops, geometry precedence, layer visibility, and focused-map clustering.
- Local cluster size caps and a reusable zoom threshold policy for station markers.
- Unobscured viewport padding, bounds fitting, pitch-aware screen projection, and eased focus padding helpers.
- Continuity-aware `RoutePolyline` projection and a forward-only vehicle motion engine with progress-hint loop disambiguation, look-ahead heading, smoothing, outlier rejection, and missing-checkpoint retention.
- Shared settings information architecture and UI component guidelines in Chinese and English.
- Kotlin ETA freshness, arrival-stage, hold, polling, session-key, and bounded request-batch policies.
- Direction-aware route stop matching, route geometry projection/splitting, and Haversine distance helpers.
- Vehicle checkpoint expiry/heading/speed policy, look-ahead route tangent, and deterministic timetable train motion.
- Kotlin navigation maths (Haversine, urban detour, BPR, EWMA, walking, LRT ride, transfer protection, route scoring) and zone-aware journey timing.
- Timetable expansion with after-midnight services, grace windows, deduplication, and bounded ordering.
- Public source classification map separating safe reusable modules from private transports, data, credentials, commercial flows, and app shells.
- Reorganized npm workspaces into `packages/core` and `packages/auxiliary`, removing numeric directory prefixes and updating workspace metadata, CI paths, documentation, and assets.

### Security

- Sanitizer now scans Kotlin source and Gradle script files.
- Added checks for local absolute paths and reserved commercial checkout identifiers.
- Ignored local Gradle build outputs so generated test reports cannot enter the scan or commit.
- Added detection for hard-coded credential literals, private key blocks, credential transport headers, and expanded secret assignments.
- Added secret-bearing filename detection for environment files, keystores, signing profiles, service-account files, and mobile app bundles.
- Expanded text scanning to configuration, properties, XML, shell, PowerShell, Python, Java, and Swift files.

## 0.1.0 — 2026-11-21

### Added

- Four focused transit packages.
- Provider cache、retry and fallback.
- Bus ETA estimation and direction matching.
- Route／stop search keyboard.
- Direct and one-transfer navigation.
- Bilingual Chinese／English documentation.
- Apache-2.0 license and Git repository metadata.

### Security

- Fictional fixtures only.
- Sanitizer for URLs、tokens、headers and anti-bot logic.
- No real endpoints or credentials.

## 🇬🇧 English

Version `0.1.0` introduces the four core packages, offline provider layer, bilingual documentation, Apache-2.0 metadata, and sanitized public fixture set.
