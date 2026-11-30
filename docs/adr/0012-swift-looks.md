# ADR-0012 · The looks in Swift, as a package next to the vectors

Status: accepted, 30 November 2026 (user decision, Mathis: "Alle wie empfohlen" on Mellowbell IOS-1, F3 a)

## Context

Mellowbell gets an iPhone app (Mellowbell ADR-0015) with the same looks as on Android. The Swift side of the
calculation already exists in Paperboat (`mac/Sources/PaperboatCore/Theme.swift`, held equal to this module by
`looks/theme-vectors.json`). A second copy in Mellowbell would be a third place for the same numbers.

## Decision

- A Swift package `apple/TearoomLooks` in this repository, with two libraries:
  - `TearoomLooks`: `Look`, `Scheme` (ARGB, with `lightGround`) and `Looks` (`scheme`, `strip`, `washRows`,
    `tone`, `over`, `luminance`, `contrast`), pure Foundation, the same numbers as `:looks`;
  - `TearoomWash`: the untinted picture (`looks_wash.png`, the same bytes as the Android resource) and
    `Wash.tinted(scheme)`, a `CGImage` drawn with Core Image. No UIKit or SwiftUI.
- Moved from Paperboat's `Theme.swift` without its start hues (rule 2); `Themes` is called `Looks` as on Android.
- Its tests read `looks/theme-vectors.json` and the Android picture directly: the colours of the vectors within
  one step, every pair readable at all six looks, all 360 hues, light and dark, cards apart over the whole wash,
  and the picture byte for byte.
- Apps include it as a local package (`path:` in their XcodeGen project), found next to the app's repository like
  the Gradle build. No external package.

## Consequences

- A change to the colours lands in `:looks`, the vectors and the Swift package in one change; `scripts/check`
  runs `swift test` for the package too.
- After `looks/make-wash`, the new picture is copied to `apple/TearoomLooks/Sources/TearoomWash/`; a test fails
  until then.
- Paperboat keeps its own `Theme.swift` for now and may switch to the package later (its own decision).
