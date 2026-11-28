# ADR-0010 · Dusk, a sixth look that stays dark and dim

Status: accepted, 28 November 2026 (user decision, Mathis: "a: in the kit"; Mellowbell ADR-0005)

## Context

Mellowbell shows the looks of ADR-0009 as small pictures in its settings and had room for a sixth.
Mathis chose a look for practice in a dark room or early in the morning, where even a dark look
glares. Such a look could live in the app or in the kit; the kit keeps every look's colours in one
place with the same tests.

## Decision

- `Look.DUSK` joins the five looks. It is the same in light and dark: a very dark ground in the hue,
  slips a step lighter, words in a soft light (OKLCH lightness 0.76), quiet words and the accent at 0.64.
  Every pair the tests check still reads 4.5 : 1 (the chosen tab 3 : 1) at all 360 hues.
- `Scheme.lightGround` compares the ground's words with the ground instead of a fixed line at half the
  light: Dusk's dim words are below that line on a dark ground. For the five first looks nothing changes
  (tested).
- An app lists the looks it offers; `Look.entries` is everything the kit can draw. Paperboat keeps its
  five and does not offer Dusk; Mellowbell offers all six.
- `looks/theme-vectors.json` gets eight Dusk cases (hues 0, 100, 205, 300, light and dark) from an
  independent version, 48 in all. Paperboat's Swift side follows in the same step.

## Rejected

- Dusk only in Mellowbell: faster and Paperboat untouched, but a second colour calculation beside the
  kit, against ADR-0009.
- Dusk as a dimmer over the dark variant of another look: one more rule an app would have to apply
  itself, and the tests would not cover the result.
