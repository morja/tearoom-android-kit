# ADR-0011 · The widget look, sizes, painting and sheet rules, as an optional module

Status: accepted, 28 November 2026 (user decision, Mathis: "Ja, bauen"; first asked on Mellowbell's widgets, after Weatherfold's model: "eine schöne
Lösung finden, die halt jetzt auch in Zukunft wir dann wiederverwenden können")

## Context

Three apps draw home-screen widgets, each its own way:

- **Weatherfold** (ADR 0008, 0013, 0014, 0015) found the model: a widget look apart from the app's, the
  background in three steps (Opaque, Half, None), the text colour from the wallpaper's main colour where the
  wallpaper shows through, sizes as ratios of the widget's size, and the widget sheet that checks layout rules
  and compares pictures with approved references. Its widgets are one picture drawn by its own painter, its
  colours are its sky palettes and gradients in a Kotlin Multiplatform core shared with iOS.
- **Paperboat** (ADR 0025) draws two widgets with RemoteViews in the app's look (`one.tearoom:looks`), with an
  opacity of its own and the text from the look. Its widget sheet checks the laid-out views.
- **Mellowbell** (ADR-0014) took Weatherfold's model onto RemoteViews and the kit's looks: `WidgetLook`
  (follow the app or one of the kit's looks with hue and light or dark, background step, text colour),
  `WidgetPalette` (every colour a widget draws with, the wallpaper rule of Lazy Moves' WidgetInk included),
  `WidgetMetrics`, `WidgetPaint` and Paperboat's sheet rules with the app's ids passed in. Its ADR-0014 notes
  that these hold nothing of Mellowbell but the start look and the type roles.

The same logic in three apps would drift: a fix to the wallpaper rule or a sheet rule would reach one of them.
The tests that make it safe (4.5 : 1 for every look at every 30°, light and dark, half ground on a dark and a
light wallpaper) are the expensive part, as for the looks (ADR-0009).

## Decision

- A new optional Android library `:widgets` (`one.tearoom:widgets`, 1.0.0, package `one.tearoom.widgets`),
  next to `:looks`, which it names as `api`. No Compose, no theme layer, no text, no resources of its own.
  Only an app that names it gets it.

- **What goes in**, taken from Mellowbell as built:

  - `WidgetLook` with `WidgetBackground` (Opaque, Half, None), `WidgetText` (Auto, Light, Dark) and
    `WidgetShade` (System, Light, Dark): what the user chose, which controls apply (`colourApplies`,
    `ownColourApplies`, `textApplies`), light or dark (`dark(phoneDark, appDark)`) and the stored line
    (`encode`, `decode`). The start look is the app's: `WidgetLook.start(look, hue)` and
    `decode(line, start)`; the kit has no start look and no start hue (AGENTS.md rule 2).
  - `WidgetPalette.of(look, appLook, appHue, dark, wallpaper)`: every colour as ARGB from the kit's `Scheme`
    and the wallpaper's main colour. Opaque: the look's own inks. Half: the first ink that reads 4.5 : 1 on
    the mix of half the ground over the wallpaper (look ink, then the Paper inks, then black or white). None:
    no ground and no card, the text setting decides, Auto from the wallpaper. Pure Kotlin.
  - `wallpaperColour(context)` (Android reports it without a permission), `groundPicture(context, palette)`
    (the watercolour from `Wash.tinted` or the gradient as a small bitmap), `WidgetSkin` (the palette for the
    phone's light and dark, the one for now, its picture and the debug mark) and `WidgetPaint` (RemoteViews,
    Android 12 and later): ground with its alpha, card or the contrast look's outline, text, icon and
    background tints as day and night pairs, round buttons, text size in sp, squares and paddings in dp. The
    app passes its view and shape ids once (`WidgetFrame`: root, picture, mark, card, card outline), so the
    module needs no resources.
  - `WidgetScale` and `WidgetType`, the mechanism of the sizes: k = widget size ÷ a reference size, held
    between a low and a high bound; the measured references (Nova 2×2 160 × 168, 5×2 327 × 168, 5×4
    327 × 364, Cockpit `docs/android-widget-sheet.md`); text measured with the real font at the phone's text
    size (`line`, `tightLine`, `width` with tabular digits, `fits`, three faces). The numbers stay the app's:
    each app keeps its `WidgetMetrics` with its type roles, frame and buttons and picks its reference and
    bounds, because those are its design.
  - `SheetRules` and `SheetFinding`, the layout rules of the widget sheet: `cut`, `cut-lines`, `clipped`,
    `edge`, `overlap`, `tiny`, `uneven-v`, `uneven-h` and the warning `shortened`. The rules run on leaves
    (texts and icons) and blocks (anything with a ground) as rectangles; `SheetViews.check(view, density,
    sentences, ornaments, edge)` collects them from a laid-out widget, the way Paperboat and Mellowbell check
    theirs, and a painter that records its leaves (Weatherfold) hands them to `SheetRules.check` directly. The app passes which texts may
    end in an ellipsis and which ornaments sit at the edge on purpose, and the edge (8 dp, 0 for a widget
    without a frame).

- **What stays in the apps**: what a widget shows (layouts, content, taps, the size steps), the refresh entry
  point and its compare keys, the shapes and their radii (`widget_card`, `widget_pill`, the launcher radius),
  the type roles and frame of `WidgetMetrics`, the start look, the widget page in the settings with its
  preview (kit ADR-0004: no shared Compose layer), the sheet activity with its boxes and fixtures, all strings.

- **Tests** in the module: `WidgetLookTest` from Mellowbell (every control rule, the stored line, 4.5 : 1 for
  every look at every 30° light and dark, Half on a dark and a light wallpaper, None with Auto), `WidgetScaleTest`
  (references and bounds), `SheetRulesTest` (each rule on a small set of rectangles), and at the Android boundary
  with Robolectric `WidgetTypeTest` (measured text grows with the phone's text size, tabular digits) and
  `SheetViewsTest` (leaves and blocks from a laid-out view). `scripts/check` runs the module (tests, lint,
  release build).

- **Mellowbell moves in the same step**: it names `one.tearoom:widgets`, keeps `StartLook`, its roles in
  `WidgetMetrics` (now on top of `WidgetScale` and `WidgetType`) and its sheet's ids, and drops its copies.
  Its widget sheet stays the same picture for picture against the approved references, and its findings stay
  the same.

## Migration of the other apps (each a follow-up of its own, not part of this step)

- **Paperboat**: its private `WidgetPaint`, `groundPicture` and the debug `SheetRules` become the kit's
  (`edge = 0` for the bare 1×1). Its opacity slider (0 to 100) becomes the three background steps with the
  wallpaper-aware text, as Weatherfold and Mellowbell have it; that is a visible change and needs Mathis'
  decision and a Paperboat ADR. The sheet must then be approved again.
- **Weatherfold**: keeps its painter and its colours (sky palettes, gradients, brightness, the KMP core shared
  with iOS). It can take `SheetRules` for its leaves, and its extra warnings (`touching`, `loose`,
  `unbalanced`, `hole-v`, `hole-h`, `sparse`) can move into the kit then, as warnings for every app. If it ever
  offers the kit's looks, `WidgetLook` and `WidgetPalette` serve it as they are. Low gain until then.
- **New apps** get the widget look, its settings model, the palette, the painting and the sheet rules from one
  dependency and write only their layouts, roles, shapes and page.

## Reasons

- The look model, the wallpaper rule and the sheet rules are the same by intent in every app; the same
  code makes them the same by construction (ADR-0004), and the contrast tests hold for every app that uses the
  palette as it is.
- Mechanism in the kit, numbers in the apps: Weatherfold's and Mellowbell's metrics share the method (k from a
  reference, measured text) but not the roles or bounds, which are each app's design. Moving the roles would
  make one app's design the default of the others.
- Ids passed in instead of resources in the kit: the shapes carry each app's radii, and a kit resource an app
  must override by name is a rule nobody sees.
- One module with the sheet rules inside rather than a second debug module: the rules are some 150 lines, R8
  drops them from release builds, and a second module would double the build files for no gain.

## Consequences

- New module, approved with this ADR (AGENTS.md rule 5); no new external dependency (`:looks` and Robolectric
  for the tests are there already). AGENTS.md and the README list it.
- A change to the palette rule or a sheet rule reaches every app that names the module; each of them runs its
  widget sheet against its references after such a change (rule 7).
- Mellowbell's ADR-0014 gets an amendment pointing here.

## Rejected

- Leave the code in Mellowbell until a second app needs it: Paperboat and Weatherfold already have their own
  versions, so the next copy would be the fourth.
- Put the metrics' roles in the kit as defaults: one app's design would become every app's.
- Put the sheet rules into `:testing`: they need Android views, and `:testing` is a pure JVM library (ADR-0003).
- Ship the widget shapes as kit resources that apps override by name.
