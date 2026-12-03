# ADR-0013 · Special app access in the permission flow: full-screen notifications

Status: accepted, 3 December 2026 (user decision, Mathis, in the Mellowbell chat: "Ja, beides bauen",
after the Play build of Mellowbell rang without its alarm screen).

## Context

An alarm clock shows its ringing screen over the lock screen through a notification with a full-screen
intent (`Notification.Builder.setFullScreenIntent`), which needs `USE_FULL_SCREEN_INTENT`. Up to
Android 13 the manifest permission granted it at install. From Android 14 it is a special app access:
Google Play grants it at install only to apps it has approved as an alarm clock or a phone app, and the
user may turn it off on a page of the settings at any time. Without it Android shows the notification
as a banner and the screen stays dark. Mellowbell's debug build, installed with adb, had the access;
the build from Play's internal track did not, although the Play Console declaration asks for it.

## Decision

- A new kind `PermissionKind.FullScreenIntent`, `settingsOnly` like `ExactAlarm` (ADR-0008). Additive:
  no existing kind, rule or surface changes, and `:permissions` goes to 1.3.0.
- From Android 14 the kind holds one kit key (`one.tearoom.permissions.access.FULL_SCREEN_INTENT`) in
  the granted sets; below 14 it holds none, so the policy reads `NOT_NEEDED` and nothing opens.
- The access is read with `NotificationManager.canUseFullScreenIntent()` on every resume and every
  `isUsable(context)`; nothing is cached.
- The page: `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` with `package:<app>`, the app's own
  switch. Where a system has no such page, App info opens instead.
- Two states, as in ADR-0007: `GRANTED` while the access is on, `NOT_ASKED` otherwise; no mark, no
  option name.
- The app declares `USE_FULL_SCREEN_INTENT` in its manifest and its use in the Play Console; the
  notification and the screen it opens are the app's.
- Reference app for the manual test (rule 6): Mellowbell. The skill `android-permissions` matrix runs
  there on the emulator: access off (with `appops`), the reason and the page, turned on, revoked while
  an alarm is set, update.

## Reasons

- One flow for everything the user grants (ADR-0005, ADR-0007); the `settingsOnly` path covers it with
  a reader and a page.
- Relying on Play's pre-grant alone was the other way: it depends on Google's review, does not reach
  every install (the internal track did not get it), and the user can turn the access off.

## Consequences

- Robolectric 4.16 does not model the access (`canUseFullScreenIntent` stays false); the way back to
  granted is tested on the fake device in `PermissionFlowTest`.
