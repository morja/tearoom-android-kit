# ADR-0009 · The looks from one hue, as an optional module

Status: accepted, 27 November 2026 (user decision, Mathis; Mellowbell ADR-0005).

## Context

Paperboat has five looks (Paper, Contrast, Watercolour, Gradient, Solid colour), coloured by one hue
slider and computed in OKLCH (Paperboat ADR-0023). Mellowbell, a calm timer and alarm, takes the same
looks with a default of its own (Watercolour at hue 50). Shared code comes from the kit and is never
copied; the kit had no theme layer because the apps look different on purpose (ADR-0004, REV-2 11).

## Decision

- The colour calculation moves from Paperboat into the module `:looks` (`one.tearoom:looks`), taken
  over unchanged: `Look`, `Scheme` (every colour of a look as ARGB), `Looks.scheme(look, hue, dark)`,
  the slider's `strip`, `washMatrix`, and the helpers `tone`, `over`, `luminance`, `contrast`.
- The watercolour picture moves with it, as the resource `looks_wash` (`Wash.picture`), together with
  its generator `looks/make-wash` and the bitmap tint `Wash.tinted(context, scheme)` for widgets and
  canvases. Compose paints the picture itself with the colour matrix; that is one line in the app.
- The module is optional: only an app that names it in its build gets it.
- No theme layer. The module has no Compose dependency, no tokens, no `MaterialTheme`. Each app maps
  the `Scheme` to its own tokens and surfaces, decides where the slider sits and which look and hue it
  starts with. The start hues are the app's (AGENTS.md rule 2): Paperboat 205 and Watercolour 235,
  Mellowbell Watercolour at 50.
- `looks/theme-vectors.json` holds the result for 40 cases from an independent version. It is the one
  reference: this module tests against it, and so does Paperboat's Swift side (`PaperboatCore/Theme.swift`),
  which finds the kit the way Gradle does. Paperboat's Swift copies of the picture are tested to be byte
  for byte `looks_wash.png`.
- The module is an Android library, not a pure JVM one: the picture is a resource and the tint draws a
  bitmap. The calculation itself imports nothing from Android.

## Reasons

- One calculation in two Android apps would otherwise be two copies that drift; a fix to a contrast
  rule or a hue would reach only one.
- The tests that make the looks safe (words 4.5 : 1 on every ground, slip, sheet and button at all 360
  hues, light and dark; cards 1.2 : 1 apart over the whole wash) are the expensive part, and they hold
  for every app that uses the scheme as it is.
- A JVM module beside an Android one for the picture would be two modules for some 250 lines; nothing
  outside Android reads the Kotlin side.

## Consequences

- `scripts/check` runs `:looks` (tests, lint, release build). A change to a colour is a change to the
  vector file, and Paperboat's Swift side must follow in the same step.
- The tests check the contrasts of the scheme, not an app's screens; an app that lays a colour where the
  scheme does not mean it checks that itself.
- Re-painting the picture (`looks/make-wash`) breaks Paperboat's Mac test until its copies are replaced.

## Amendment, 28 November 2026

A sixth look, Dusk, and the rule for light grounds: [ADR-0010](0010-dusk-look.md). The vector file now
holds 48 cases.
