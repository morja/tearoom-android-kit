# tearoom-android-kit

Shared Android code for the tearoom.one apps. Modules: `unlock`, a hardened one-time Pro/Plus unlock
through Google Play Billing (taken over from Lazy Moves, billing hardening of 16 October 2026) with
`AppUnlock` as the one holder every app declares; `unlock-ui`, the default purchase surface in Compose
and Material 3; `permissions`, one flow for asking, losing and recovering a runtime permission or a
special app access (notification access, exact alarms), with `permissions-ui` as its default surface; `review`, the one rule for asking for a Google Play rating
and the Play listing behind each app's "Rate the app" row; `looks`, the colours of six looks computed from one hue
(optional, no theme layer); `widgets`, the home-screen widget look after Weatherfold's model with its
palette, painting, sizes and sheet rules (optional); and `testing`, the rules behind the apps' guardrail tests as
a pure JVM library. The rule behind the flows: flows in the kit, surfaces in the apps (ADR-0004).

## Using it in an app

Clone this repository next to the app repository (same parent folder):

```sh
git clone https://github.com/morja/tearoom-android-kit.git
```

The app includes it as a Gradle composite build (ADR-0001). In the app's `settings.gradle.kts`:

```kotlin
// tearoom-android-kit (https://github.com/morja/tearoom-android-kit): the Gradle property
// tearoomKitPath, else a checkout next to this repository, else ~/Work/Projects/apps/tearoom-android-kit.
val tearoomKit = providers.gradleProperty("tearoomKitPath").orNull
    ?: listOf(
        rootDir.resolve("../tearoom-android-kit"),
        rootDir.resolve("../../tearoom-android-kit"),
        file("${System.getProperty("user.home")}/Work/Projects/apps/tearoom-android-kit"),
    ).firstOrNull { it.resolve("settings.gradle.kts").isFile }?.canonicalPath
    ?: error("tearoom-android-kit not found: clone https://github.com/morja/tearoom-android-kit next to this repository or set tearoomKitPath")
includeBuild(tearoomKit)
```

and in the app module:

```kotlin
implementation("one.tearoom:unlock:1.1.1")
implementation("one.tearoom:unlock-ui:1.1.1") // the default purchase sheet; apps with their own surface skip it
implementation("one.tearoom:permissions:1.3.0")
implementation("one.tearoom:permissions-ui:1.0.0") // the default permission sheet and hint; the same rule
implementation("one.tearoom:review:1.0.0") // the rating prompt and the listing for the settings row
implementation("one.tearoom:looks:1.1.0") // optional: the six looks from one hue, for apps with a look setting
implementation("one.tearoom:widgets:1.0.0") // optional: the widget look, palette, painting, sizes and sheet rules
testImplementation("one.tearoom:testing:1.0.0")
```

`unlock-ui` and `permissions-ui` compile against the Compose BOM 2026.09.00 (compileSdk 37); an app on
them uses the same BOM.

To use another checkout, set the property once in `~/.gradle/gradle.properties`:

```properties
tearoomKitPath=/path/to/tearoom-android-kit
```

or per call: `./gradlew -PtearoomKitPath=/path/to/kit assembleDebug`.

## unlock in short

```kotlin
// One top-level value per app; every screen, widget and worker asks it.
val Pro = AppUnlock(
    UnlockConfig(
        productId = "pro",
        prefsName = "pro",
        prefsKey = "unlocked",
        publicKeyBase64 = null, // Play Console licence key to check signatures locally; null = off
        debugUnlocked = { it.resources.getBoolean(R.bool.pro_for_testing) }, // the app's own mechanism
    ),
    UnlockTexts(
        unlocked = R.string.pro_thanks, pending = R.string.pro_pending, activeHere = R.string.pro_active_here,
        notFound = R.string.pro_not_found, playUnreachable = R.string.pro_play_unreachable,
        priceRefreshing = R.string.pro_price_refreshing, purchaseNotStarted = R.string.pro_purchase_not_started,
        purchaseIncomplete = R.string.pro_purchase_incomplete, billingUnavailable = R.string.pro_billing_unavailable,
        productUnavailable = R.string.pro_product_unavailable, playUnavailable = R.string.pro_play_unavailable,
        buy = R.string.pro_buy, buyWithoutPrice = R.string.pro_buy_no_price, loadingPrice = R.string.pro_loading_price,
        retry = R.string.pro_retry, restore = R.string.pro_restore,
    ),
)
```

- `AppUnlock` binds to the application context on the first call, so any context will do. Screens
  collect `Pro.state(context)` (`UnlockState`: `unlocked`, `purchased`, `price`, `loadingPrice`,
  `pending`, `busy`, `priceProblem`, `message`, `canBuy`); background work calls
  `Pro.isUnlocked(context)`, which only reads the cache.
- Call `Pro.refresh(context)` on every resume, `Pro.buy(activity)` from the buy button,
  `Pro.restore(context)` from a restore action, `Pro.clearMessage(context)` once a message was shown
  (the kit's sheet does that itself). `Pro.messages(context)` gives each piece of feedback once, for
  an app that shows it outside the purchase surface.
- Texts: `UnlockTexts` carries the app's string ids in every language the app ships; `textRes(texts)`
  on `UnlockMessage` and `PriceProblem` maps the codes. `notFound` must say that the purchase may
  belong to another Google account. `buy` takes the price as `%s`.

Behaviour: 15 s timeout per Play request, two retries (2 s, 4 s) for transient errors, late answers
ignored, the shown price kept while a refresh runs, the cached unlock kept when Play cannot be
reached, removed after a successful answer without the purchase (refund), pending payments never
unlock, acknowledgement retried, rental and preorder offers never sold as the permanent unlock.

Versions (tags `unlock-x.y.z` mark the state of both `unlock` and `unlock-ui`):

- 1.1.1 (6 November 2026): the sheet scrolls and clears Play's message only when the user dismisses
  it; the app's debug unlock is read again on every refresh, restore and purchase; restoring while a
  payment is pending reports `PENDING` instead of `NOT_FOUND`.
- 1.1.0 (6 November 2026): `AppUnlock`, `UnlockTexts`, the fragment constraint; `unlock-ui` with
  `UnlockPanel` and `UnlockSheet` (the tag `unlock-1.1.0` predates `unlock-ui`; use 1.1.1).
- 1.0.0 (27 October 2026): `OneTimeUnlock`, taken over from Lazy Moves.

## unlock-ui in short

```kotlin
if (showingPro) {
    UnlockSheet(
        Pro,
        title = stringResource(R.string.pro_title),
        onDismiss = { showingPro = false },
        style = UnlockStyle(horizontalPadding = Spacing.screen, gap = Spacing.gap, groupGap = Spacing.row),
        intro = { Text(stringResource(R.string.pro_intro)) },          // what the unlock includes
        actions = { /* buttons that belong to the purchase, e.g. "Continue without" */ },
    )
}
```

- `UnlockSheet` is a Material 3 bottom sheet drawn from the host app's `MaterialTheme`: title, the
  app's `intro`, then `UnlockPanel`. Owned: the thanks line. Otherwise the buy button with the price
  (kept in place while the price loads or is missing), the app's `actions`, Play's feedback (pending,
  why there is no price, the last purchase or restore), "Try again" while there is no price, and
  "Restore purchase". The message is cleared when the sheet goes.
- `UnlockPanel` alone goes into a surface of the app's own (Lazy Moves' Settings card). An app whose
  screens have no `MaterialTheme` keeps its page over `AppUnlock` (Weatherfold's `ProScreen`).
- `UnlockStyle` holds the spacing (`horizontalPadding`, `bottomPadding`, `gap` inside a group,
  `groupGap` between groups, `fullWidthButton`); pass the app's tokens. `body` replaces the panel for
  an app with another layout over the same flow.

## permissions in short

```kotlin
// One top-level value per kind the app uses; screens, widgets and workers ask it.
val Notifications = AppPermission(
    PermissionKind.Notifications,
    PermissionTexts(
        reason = R.string.notifications_reason,      // "Paperboat shows a quiet notification while it keeps your devices in sync."
        denied = R.string.notifications_denied,      // names the permission as the reason the feature waits
        blocked = R.string.notifications_blocked,    // the settings path; %1$s is the option to pick there
        allow = R.string.permission_allow, openSettings = R.string.permission_open_settings, notNow = R.string.permission_not_now,
    ),
)
// The background location builds on the foreground location, each with its own texts.
val DeviceLocation = AppPermission(PermissionKind.Location(), PermissionTexts(...), explain = Explain.SCREEN)
val WidgetLocation = AppPermission(PermissionKind.BackgroundLocation(), PermissionTexts(...), explain = Explain.SCREEN, first = DeviceLocation)
```

```kotlin
// A Compose screen: the flow from the composition, the feature from one place.
val notifications = rememberPermissionFlow(Notifications) { if (it.usable) startSync() }
Button(onClick = notifications::start) { Text(stringResource(R.string.turn_on_sync)) }
PermissionSheet(notifications)                    // the reason before the dialog, the settings path when blocked
PermissionHint(notifications)                     // the persistent line while the feature is on and the permission off

// An activity: a property, so the launcher registers before the activity starts. The first read waits
// for the first use, and a rotation keeps the open step.
private val location = DeviceLocation.request(this) { if (it.usable) startRecording() }
```

- Kinds: `Location(precision)` (approximate; precise with approximate accepted; precise required),
  `BackgroundLocation(precision)` with `first` as its foreground step, `Notifications`,
  `Media(images, video, audio)`, `NearbyDevices(scan, connect, wifi)`, `Camera`, `Microphone`,
  `PhysicalActivity`, and the special app accesses `NotificationListener(service)` (since 1.1.0,
  ADR-0007), `ExactAlarm` (since 1.2.0, ADR-0008) and `FullScreenIntent` (since 1.3.0, ADR-0013). The kind holds the Android version branches; the app never checks `Build.VERSION` for
  a permission.
- Notification access (`NotificationListener(MyListener::class.java.name)`) has no dialog: the reason,
  then the notification-access page of the app's listener, then the access read again on resume. Its
  status is `GRANTED` or `NOT_ASKED`, never refused or blocked; a later revoke reads as `NOT_ASKED`,
  so `PermissionHint` shows the reason and "Allow" again. The app declares the service in its
  manifest; `blocked` and `openSettings` texts are still required by `PermissionTexts` but never shown.
- Exact alarms (`ExactAlarm`, "Alarms & reminders", for `AlarmManager.setAlarmClock` and the other
  exact alarms) work the same way from Android 12: the reason, then the app's "Alarms & reminders"
  page (App info where a system lacks it), then `canScheduleExactAlarms()` read again on resume;
  `GRANTED` or `NOT_ASKED`. Below Android 12 it is `NOT_NEEDED` and nothing opens. The app declares
  `SCHEDULE_EXACT_ALARM` in its manifest (Android 14 no longer grants it to new installs) and schedules
  its alarms again on `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`, since a revoke cancels
  them. `USE_EXACT_ALARM` is not covered.
- Full-screen notifications (`FullScreenIntent`, for an alarm or call screen over the lock screen) the
  same way from Android 14: the reason, then the app's full-screen page (App info where a system lacks
  it), then `canUseFullScreenIntent()` read again on resume; `GRANTED` or `NOT_ASKED`. Below Android 14
  it is `NOT_NEEDED`. Google Play pre-grants it only to approved alarm and phone apps, and the user may
  turn it off; the app declares `USE_FULL_SCREEN_INTENT` in its manifest and in the Play Console.
- `start()` on the tap that starts the feature: usable, and `onResult` runs at once; otherwise the
  app's reason (`PermissionAsk.REASON`, or straight to the dialog with `Explain.SCREEN` where the
  screen says why), the system dialog, or the settings path (`PermissionAsk.SETTINGS`) once Android
  answers without a dialog: the rationale went after the second refusal, or the activity never
  paused; an answer that could be either a dismissed dialog or a silent one counts at the second in
  a row. `proceed()` from the reason, `openSettings()`, `dismiss()` (closing the reason or the
  settings path with "Not now" reports to `onResult` too, so a chain goes on); `refresh()` runs on
  every resume and `paused()` on every pause, both from the bindings, so a grant or a revoke in the
  settings shows at once. A block that only the kit's mark remembers (`PermissionState.confirmed`
  false) is asked once more before the settings path is named. Both bindings keep `save()` across a
  rotation: a dialog's answer continues the background step, the return from the settings answers.
- `state` (`PermissionState`: `status`, `stage`, `ask`, `busy`, `usable`, `confirmed`, `partial`) is
  everything a surface shows; an app with a surface of its own reads it and calls the same methods.
  `state.textRes(texts)` gives the app's line (the `partial` text while approximate is granted and
  precise refused, the settings path while blocked), `flow.texts` the texts of the step being asked for.
- Background work reads `Permission.isUsable(context)` (or `isGranted` for the full grant), which
  asks the system every time. Nothing is cached across starts (skill `android-permissions`); the only
  mark kept is "answered without a dialog", in the kit's own preferences file, cleared by a grant.
- `PermissionSheet` and `PermissionHint` are Material 3, drawn from the host app's `MaterialTheme`,
  spacing through `PermissionStyle`. Texts come from `PermissionTexts`; the settings path's `%1$s`
  is Android's own name of "Allow all the time" for the background location, the permission group's
  label otherwise, and `PermissionTexts.option` where Android names none (Android 10 for "Allow all
  the time"). Buttons take two lines, so long translations at a large font wrap instead of being cut.
- `PermissionSettings.openChannel(context, channelId)` opens the system page of one notification
  channel, for a settings row such as "Hide the permanent notification" of a foreground service:
  only the user can turn a channel off, and One UI hides the list of channels by default, but opens
  this page all the same (checked on One UI 8.5, 11 November 2026).

## review in short

```kotlin
// One top-level value per app.
val Review = AppReview(ReviewConfig(playPackage = "one.tearoom.weatherfold"))

// The main activity counts its starts as openings (one per calendar day).
override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); Review.observe(this) }

// The main screen: calm = no error, no permission request, no purchase, no onboarding on screen.
LaunchedEffect(calm) { if (calm) Review.askIfDue(activity) }

// The app's own "Rate the app" row, in the app's row style.
SettingsRow(stringResource(R.string.rate_app), onClick = { Review.openListing(context) })
```

- The rule is the same in every app (ADR-0006): the first prompt after at least 7 days since the first
  opening and 10 different local calendar days with an opening; the second at least 90 days and 30
  opening days after it; every later one at least 365 days and 30 opening days after the last; always
  at most once per versionCode. `ReviewPolicy`
  holds it as pure functions; the record lives in the kit's preferences file `one.tearoom.review`.
- `askIfDue` tries on every resume while the screen stays calm (a return from the background is the
  next opening): it waits `ReviewConfig.calmFor` (2 s) and asks only if the activity is still resumed
  and the rule still holds; leaving the calm state or a pause cancels the wait. Play answers the request after a
  moment; the flow shows only if that try is still wanted then, and only a shown flow counts as asked.
  Play throttles on its own and never says whether the dialog showed or someone rated.
- `openListing` opens `market://details?id=…`, else the web page; false when neither opens. Builds
  with an id suffix pass `playPackage`.
- Test builds: `Review.forceNext(context)` prompts at the next calm moment through
  `FakeReviewManager` (which shows nothing), `Review.reset(context)` forgets everything,
  `Review.status(context).describe()` is an English debug line ("3 of 7 days · 4 of 10 opening
  days · …"). An app without a debug screen declares `ReviewDebugReceiver` in its
  `src/debug/AndroidManifest.xml` and uses adb:
  `adb shell am broadcast -n <app id>/one.tearoom.review.ReviewDebugReceiver -a one.tearoom.review.FORCE`
  (also `RESET` and `STATUS`; the status line comes back as the broadcast's data).
- No own pre-question, no routing of unhappy users, no reward: Google forbids all three.

## looks in short

```kotlin
// The app's own start: the kit holds no defaults (Paperboat 205, Mellowbell Watercolour at 50).
val scheme = Looks.scheme(Look.WATERCOLOUR, hue = 50, dark = isSystemInDarkTheme())

// Map it to the app's own tokens; the kit has no theme layer.
val ink = Color(scheme.groundInk)              // words on the ground; scheme.ink on a card or sheet

// The ground in Compose: the wash tinted with the colour matrix, a gradient, or one colour.
val ground = when {
    scheme.wash.isNotEmpty() -> Modifier.paint(
        painterResource(Wash.picture), sizeToIntrinsics = false, contentScale = ContentScale.Crop,
        colorFilter = ColorFilter.colorMatrix(ColorMatrix(Looks.washMatrix(scheme))),
    )
    scheme.ground != scheme.groundEnd -> Modifier.background(Brush.linearGradient(listOf(Color(scheme.ground), Color(scheme.groundEnd))))
    else -> Modifier.background(Color(scheme.ground))
}

// A widget or a canvas: the tinted wash as a bitmap, null outside Watercolour.
val picture: Bitmap? = Wash.tinted(context, scheme)
```

- Six looks (`Look`: `PAPER`, `CONTRAST`, `WATERCOLOUR`, `GRADIENT`, `SOLID`, `DUSK`), one hue from 0 to
  359, light or dark (ADR-0009, from Paperboat ADR-0023). In Paper and Contrast the hue only colours the
  accent; Dusk is dark and dim in both (ADR-0010). An app lists the looks it offers.
- `Scheme` holds every colour as ARGB: the ground (`ground` to `groundEnd`) and what stands directly on
  it (`groundInk`, `groundMuted`, `groundAccent`, `groundOnAccent`, `bar`), what stands on a card or a
  sheet (`surface`, `sheet`, `ink`, `muted`, `line`, `accent`, `onAccent`), the contrast look's `edge`,
  and for Watercolour the three `wash` colours at `strength` and the card's `shadow`. `lightGround` says
  whether the system bars take dark symbols.
- `Looks.strip` is the slider's colours, one for every 30 degrees; `tone(l, c, h)` one OKLCH colour,
  `over`, `luminance` and `contrast` the helpers an app's own checks use.
- The tests hold for the scheme as it is: words 4.5 : 1 on every ground, slip, sheet and button, the
  chosen tab 3 : 1, at all six looks, all 360 hues, light and dark; cards 1.2 : 1 apart over the whole wash.
- `looks/theme-vectors.json` is the one reference for the colours, for this module and for Paperboat's
  Swift side. `looks/make-wash` paints the picture (`looks_wash`, 360 by 640, 92 KB).
- Swift: the package `apple/TearoomLooks` (ADR-0012) gives an iPhone or Mac app the same `Looks.scheme(.watercolour,
  hue: 50, dark: dark)` and `Wash.tinted(scheme)`; an app adds it to its XcodeGen project as a local package.

## widgets in short

```kotlin
// The app's start look; the kit has none. Stored as one line in the app's preferences.
val start = WidgetLook.start(Look.WATERCOLOUR, 50)
val look = WidgetLook.decode(prefs.getString("look", null), start)

// The colours for the phone's light and dark, the wallpaper's main colour deciding where it shows through.
val wallpaper = wallpaperColour(context)
val day = WidgetPalette.of(look, appLook, appHue, look.dark(phoneDark = false, appDark = appDarkByDay), wallpaper)
val night = WidgetPalette.of(look, appLook, appHue, look.dark(phoneDark = true, appDark = appDarkAtNight), wallpaper)
val now = if (phoneDark) night else day
val skin = WidgetSkin(day, night, now, groundPicture(context, now), mark = debuggable)

// Painting RemoteViews (Android 12 and later) with the app's ids for ground, picture, mark and card shapes.
val frame = WidgetFrame(R.id.widget_root, R.id.ground_picture, R.id.debug_mark, R.drawable.widget_card, R.drawable.widget_card_edge)
WidgetPaint(context, views, skin, frame).apply {
    ground()
    card(R.id.list)
    text(R.id.title) { it.cardInk }
    button(R.id.play)
}

// Sizes: k from the laid-out size against a measured reference; the roles on top are the app's.
val k = WidgetScale.k(w, h, WidgetReference.NOVA_2X2, min = 0.9f, max = 1.3f)
val fits = WidgetType(context).fits(name, 16f * k, room, WidgetType.Face.MEDIUM)

// The widget sheet's layout rules on a laid-out widget (debug build).
val findings = SheetViews.check(view, density, sentences = setOf(R.id.step), ornaments = setOf(R.id.debug_mark, R.id.ground_picture))
```

- `WidgetLook`: follow the app or one of the looks with its hue and `WidgetShade` (System, Light, Dark);
  `WidgetBackground` Opaque, Half or None; `WidgetText` Auto, Light or Dark. `colourApplies`,
  `ownColourApplies` and `textApplies` say which controls the widget page shows (ADR-0011, after
  Weatherfold ADR 0008 and 0014, first built in Mellowbell ADR-0014).
- `WidgetPalette`: Opaque keeps the look's inks; Half takes the first ink that reads 4.5 : 1 on half the
  ground over the wallpaper (look ink, the Paper inks, black or white); None has no ground and no card,
  Auto reads the wallpaper. Tested for every look at every 30°, light and dark, on a dark and a light
  wallpaper.
- `WidgetPaint` lays every colour as a day and night pair, so the launcher switches them; the shapes stay
  the app's resources with its radii. `wallpaperColour` needs no permission.
- `WidgetScale` and `WidgetType` are the mechanism; each app keeps its `WidgetMetrics` with its frame,
  type roles and buttons.
- `SheetRules` checks `cut`, `cut-lines`, `clipped`, `edge`, `overlap`, `tiny`, `uneven-v`, `uneven-h` and
  warns `shortened` on rectangles; `SheetViews` takes them from a laid-out widget, a painter can hand its
  own leaves to `SheetRules.check`. `edge = 0` for a widget without a frame.

## testing in short

`one.tearoom.testing.Guardrails` scans sources and resources and returns hits; the app's test asserts
(JUnit 4, JUnit 5 or kotlin.test). Allowed files are paths relative to the source root, a directory
entry such as `ui/theme` covers everything below it.

```kotlin
class GuardrailTest {
    private val sources = Guardrails.sources(Path.of("src/main/java"))
    private val theme = setOf(Path.of("ui/Theme.kt"), Path.of("ui/Components.kt"))

    @Test fun noColourLiterals() = assertNoHits(Guardrails.colourLiterals(sources))
    @Test fun sizesOnlyInTheme() = assertNoHits(Guardrails.rawSizes(sources, allowed = theme))
    @Test fun domainIsPlainKotlin() = assertNoHits(Guardrails.forbiddenImports(sources, mapOf("domain" to listOf("android.", "androidx."))))
    @Test fun oneNetworkClient() = assertNoHits(Guardrails.onlyIn(sources, Regex("openConnection"), setOf(Path.of("data/ApiClient.kt"))))

    @Test fun everyStringIsTranslated() {
        val report = Guardrails.translations(Path.of("src/main/res"), listOf("de", "es", "fr"))
        assertTrue(report.toString(), report.isClean)
    }

    private fun assertNoHits(hits: List<Hit>) = assertTrue(hits.describe(), hits.isEmpty())
}
```

- `sources(vararg roots)` fails when a root is missing or empty, so a wrong path cannot pass.
- `colourLiterals` knows `Color(0x…)`, the named `Color.*` constants, `"#RRGGBB"` and `argb(0x…)`;
  `rawSizes` finds `16.dp`, `14.sp`, `0.5.dp`. Both take another `pattern` when an app differs.
- `forbiddenImports` takes directories (relative to the root, `""` for all) with import prefixes;
  `android.` does not cover `androidx.`.
- `translations` parses every `values*/strings*.xml` as XML: translatable keys in every locale, no
  extra keys, `other` in every plural, equal array sizes, the same format arguments in strings and
  in the `other` item of plurals (`formatted="false"` is skipped). The `TranslationReport` lists
  each problem with locale, key and kind.
- `Baseline` records hits per file (`path: count`) for a rule an app does not meet yet;
  `Baseline.compare(hits, Baseline.read(file))` says whether it `holds` and whether it `isStale`
  (fewer hits than recorded, lower the file). `Baseline.render(hits)` writes a fresh one.

## Apps on this library

Since 27 October 2026 no app has its own Play Billing code; since 6 November 2026 each declares one
`AppUnlock` with its `UnlockTexts` and no longer maps the kit's codes itself (ADR-0004).

| App | Product | Prefs (name/key) | Debug unlock | Surface | Kit tested with |
|---|---|---|---|---|---|
| Dahlia | `pro` | `pro` / `owned` | resource `pro_for_testing` (debug and fast builds); the `free` build counts as not Pro | `UnlockSheet` with Dahlia's intro and "Continue without" | unlock 1.1.1, unlock-ui 1.1.1 (reference app for the billing test matrix, QA-5) |
| Lazy Moves | `plus_unlock` | `plus` / `unlocked` | debug build with the `pref_debug_simulate_plus` setting | `UnlockPanel` in the Plus card of Settings | unlock 1.1.1, unlock-ui 1.1.1 (checks only) |
| Weatherfold | `pro` | `pro` / `unlocked` | debug build unless the `debug_free` preference is set | own `ProScreen` (sky palette, no `MaterialTheme`) over `AppUnlock` | unlock 1.1.1 (checks only) |
| Paperboat | `pro` | `pro` / `unlocked` | debug build (`FLAG_DEBUGGABLE`) | `UnlockSheet` from a Pro row in Settings; not released yet | unlock 1.1.1, unlock-ui 1.1.1 (checks only) |

Since 6 November 2026 all four apps and the Cockpit template run their guardrail tests on `testing`
(Lazy Moves with a counted baseline for raw sizes).

Since 13 November 2026 LSX Switch asks for notification access through `permissions` 1.1.0 and is the
reference app for that kind (ADR-0007); it is also the reference app for exact alarms (`permissions`
1.2.0, ADR-0008).

Since 3 December 2026 Mellowbell asks for full-screen notifications through `permissions` 1.3.0, so its
alarm screen shows over the lock screen, and is the reference app for that kind (ADR-0013).

Since 28 November 2026 Mellowbell draws its two widgets with `widgets` (ADR-0011), its sheet the same
picture for picture as before; Paperboat and Weatherfold keep their own widget code until they move.

`looks` versions:

- 1.1.0 (28 November 2026): `Look.DUSK`, and `lightGround` compares the words with the ground (ADR-0010).

`permissions` versions:

- 1.3.0 (3 December 2026): `PermissionKind.FullScreenIntent`, full-screen notifications (ADR-0013).
- 1.2.0 (13 November 2026): `PermissionKind.ExactAlarm`, the exact-alarm access (ADR-0008).
- 1.1.0 (13 November 2026): `PermissionKind.NotificationListener`, notification access (ADR-0007).

Since 27 November 2026 Paperboat takes its five looks from `looks` (ADR-0009) and maps the scheme to its
own tokens; its Mac and iPhone side keeps `PaperboatCore/Theme.swift` and tests it against the kit's
vector file. Mellowbell takes all six; Paperboat offers the first five.

Since 11 November 2026 all four ask for a Play rating through `review` (ADR-0006, proposed):

| App | Row "Rate the app" | Calm means | Debug |
|---|---|---|---|
| Weatherfold | About page, under Privacy policy | today screen with a place, nothing loading or failed, no location question, no purchase | card on the About page |
| Dahlia | menu, Dahlia page, between Tour and About | editor with a picture, no tour, sheet, menu, About, export or purchase | adb, `ReviewDebugReceiver` in the local builds |
| Paperboat | Settings, About group, under Version | chat with nothing open, no notice, pairing or notification question | group in Settings (debuggable builds) |
| Lazy Moves | Settings, Help and info, under Contact support | diary without a location problem, notice, first-start question, restore offer or data operation | Developer tools in Settings |

## Checks

```sh
scripts/check
```

## Licence

Apache License 2.0, see [LICENSE](LICENSE).
