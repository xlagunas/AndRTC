# Viv UI redesign and brand identity — design

Date: 2026-12-07. Status: approved.
Mockups of the selected options (HTML and PNG): [`docs/design/ui-redesign/`](../../design/ui-redesign/README.md).
They are illustrations: copy in them is Catalan, sizes are approximate. This document wins where they differ.

## Intent

Viv is meant to ship as a product on Android and, later, iOS. Today the UI looks like a
prototype: the Android Studio default palette (`#3F51B5` / `#FF4081`), a launcher icon on the
default teal grid background, fixed-dp layouts, hardcoded English labels, grey placeholder
avatars, and a conference screen with no controls at all (not even hang up). There is no brand.

The goal is a UI that looks like a product built by a team, follows 2026 patterns, and uses the
navigation an Android user (and later an iOS user) expects without thinking.

## Goals

- A brand identity built on the existing mark: the **V** of Viv inside camera **viewfinder
  brackets**, with a red **rec dot**.
- One shared, branded UI in Compose Multiplatform with platform conventions where users notice
  them (see "Platform adaptation").
- Redesign every screen the app has today, keeping today's features.
- Add the minimum missing to make the call screen usable: **hang up**, **mute** and **camera
  on/off during the call**.

## Non-goals (for now)

- Chats, call history, a Calls tab, editing the profile, profile photos.
- System call integration (Android `ConnectionService`/Telecom full-screen incoming call,
  iOS CallKit). Incoming calls stay a notification.
- Backend changes beyond adding the caller's id to the call push (see "Call lifecycle").
- A full SwiftUI or "looks made by Apple" iOS UI (Liquid Glass etc.). May be revisited later.

## Anti-goals

- Redesigning the current View screens and then rewriting them in Compose (double work).
- Red everywhere: red is reserved for what is "live".
- A pure black UI (rejected as too harsh).
- A bottom navigation bar with a tab that is almost always empty.

## Constraints

- KMP migration (epic #186): all UI moves to Compose Multiplatform, Android + iOS. Only
  CMP-compatible libraries (Coil 3, JetBrains Navigation, Compose Resources, CMP Material 3).
- DI is moving to Metro (#183) in parallel; avoid long-lived branches that conflict with it.
- Testing strategy (`docs/superpowers/specs/2026-11-26-testing-strategy-design.md`) applies:
  layer 1 tests for new behaviour, Roborazzi baselines from the Compose migration on, Maestro
  flows updated when a critical journey changes.
- WebRTC video renderers stay native views embedded in Compose (`AndroidView` / `UIKitView`).

## Approaches considered

1. **Design system first in CMP, then screen by screen (chosen).** A tiny PR re-skins what can
   be re-skinned cheaply today (icon, splash, XML theme colours). Then a shared design-system
   module, then each screen moves to Compose with the new design in its own PR. Roborazzi
   baselines record each change on purpose. No double work; each step ships.
2. Redesign in Views now, migrate to Compose later. Visible sooner, but every screen is built
   twice and nothing carries over to iOS.
3. Big-bang Compose redesign on one long branch. One review, but weeks of drift and conflicts
   with the Metro/KMP work in flight.

The user picked 1.

## Brand

### Mark and app icon

The existing vector (`core/src/main/res/drawable/ic_launcher_foreground.xml`) already contains
the concept. Redraw it cleanly:

- Two viewfinder brackets (left `[` and right `]`), equal stroke weight.
- A **V** with rounded caps and joins, heavier than the brackets.
- The **rec dot** in the top-left corner inside the left bracket, rec red.
- Background: **Tinta** (`#141A2E`), replacing the default teal grid.
- Variants: Android adaptive (foreground + background + **monochrome** layer for themed icons),
  round; iOS squircle with light, dark and tinted appearances (assets prepared now, used when
  the iOS app exists); mark on light background (dark mark).
- The mark is also used small in the top bar next to "Viv" and inside notifications.

### Colour

| Token | Value | Use |
|---|---|---|
| Tinta (brand base) | `#141A2E` | Dark-mode background, icon background, primary text in light mode |
| Rec red | `#E5253A` | Only "live" things: call/answer/hang-up, the rec dot, new-item badges, FAB, destructive actions (log out) |
| Dark surfaces | `#1D2540`, `#27304F`, outline `#313B5C` | Cards, search field, secondary buttons |
| Dark text | `#EEF1F8`, muted `#9AA3BD` | |
| Light background / surfaces | `#F6F7FB`, `#FFFFFF`, `#E6EAF4`, outline `#D5DAE8` | |
| Light text | `#141A2E`, muted `#5B6480` | |

Primary buttons are text-colour-on-background inverted (light pill in dark mode, Tinta pill in
light mode); red is not the default button colour. Exact Material 3 role mapping
(`primary`, `secondaryContainer`, …) and the tonal steps between these values are left to the
builder, checked for WCAG AA contrast.

- **Theme mode: follows the system** (light and dark). The call screen is always dark.
- **Dynamic colour (Material You) is off**: the brand colours are used on Android 12+ too.

### Type

The **system font on each platform**: SF Pro on iOS, Roboto on Android (the CMP default
font family on each). Hierarchy: large bold screen titles (≈26–32sp), 15–16sp list primary text,
12–13sp secondary text.

### Motion and brand details

- While an outgoing call rings: viewfinder **corner brackets** frame the screen and the **rec
  dot pulses** next to "Calling…".
- During a call: the elapsed time next to a small static rec dot.

## Information architecture

- **Logged out:** the app opens on **Log in**, with "Create one" leading to **Register**.
  (Today the app opens on contacts and login lives behind the profile tab; this changes.)
- **Logged in:** **Contacts is the home screen.** There is **no bottom navigation bar** until
  there are at least three destinations (chats/history later; they will add the bar then).
- **Top bar:** mark + "Viv", and the user's **avatar** (initials) on the right, which opens
  **You** (profile + log out). The current `⋮`/bottom-bar Profile and Settings entries go away.
- **Friend requests** appear as a section at the top of Contacts **only when there are any**,
  with a red count badge.
- **Add contact:** a sheet with search; opened from a **FAB on Android** and a **`+` in the top
  bar on iOS** (explicit user decision to differ here).
- Placeholders for future: a Chats tab becomes the first tab of a bottom bar when chats exist.

## Screens

Reference mockups in brackets: `[01]`…`[06]` are the files in `docs/design/ui-redesign/`; a letter or number after the dash is the option or screen on that page.

1. **Splash** [03]: the mark only, centred, on the theme background.
2. **Log in** [03]: mark, large title ("Welcome back"), subtitle, wide username and password
   fields, one primary button ("Log in"), and "No account? Create one" below.
3. **Register** [05-1]: one page with today's fields (username, first name, last name, email,
   password); **inline field errors** under each field; one primary button.
4. **Contacts / home** [01-A, 04-1, 06]: search field; requests section (incoming request card
   with reject ✕ and "Accept"); contacts list rows = avatar (initials on a colour derived from
   the user), full name, `@username`, and a **video-call icon button** on the right. Sent
   requests awaiting an answer show dimmed with "Waiting for reply" and no call button.
   **Only the call button starts a call; tapping the row does nothing for now.**
5. **Empty and error states** [05-6]: no contacts → icon, "No contacts yet", explanation and a
   red "Add a contact" button. Network errors → snackbar with "Try again" (as today).
6. **Add contact sheet** [05-3, 06]: search by name or username; each result shows "Add",
   "Sent" (disabled) or "Already a contact".
7. **You** [05-2, 06]: large avatar, name, `@username`, grouped read-only fields (first name,
   last name, email), and "Log out" in red at the bottom. Not editable.
8. **Outgoing call, ringing** [02-A]: starts **immediately** when the call button is tapped —
   the "Do you want to call X?" dialog is removed. Own camera full-screen behind, contact
   avatar and name, "Calling…" with pulsing rec dot, viewfinder corners, control bar.
9. **In call** [02-A]: remote video full-screen, own video as a small rounded
   picture-in-picture top right, elapsed time top left, floating translucent control bar:
   **mic toggle, camera toggle, flip camera, hang up (red)**. Tapping the video hides/shows the
   controls. With several remote participants, today's `conferenceLayout()` tiling stays; the
   controls and PiP sit on top.
10. **Media choice**: the "Camera and audio / Camera only / Audio only" list sheet is removed.
    The call starts with camera and mic on; the user turns either off with the control bar
    (camera off = audio call).
11. **Permissions** [05-5]: a full screen explaining why camera and microphone are needed, one
    red "Allow access" button and "Not now". If permanently denied, the button opens system
    settings (today's `PermissionsOutcome` logic stays).
12. **Incoming call** [05-4]: still a notification, branded (mark as small icon), the caller's
    avatar as large icon, title = caller's full name, text "Incoming video call", actions
    **Decline** and **Answer** (answer in red). See "Call lifecycle" for the payload change.

## Platform adaptation

Shared: theme, colours, the call screens, all content and layout. Per-platform variants
(about five components):

| Component | Android | iOS |
|---|---|---|
| Top bar | Material 3 top app bar | Large title that collapses on scroll, iOS-style bar buttons |
| Add contact entry | Extended FAB, red | `+` bar button |
| Sheets | Modal bottom sheet with drag handle and scrim | Page sheet: screen behind scales back, "Cancel" left, title centred |
| Lists | Flat Material list rows | Inset grouped lists (Settings style) |
| Font | Roboto (system) | SF Pro (system) |

Also native per platform: back gesture (predictive back on Android, edge swipe on iOS), system
alerts and permission dialogs, notifications, haptics, scroll physics.

## New behaviour (needs tests)

- Hang up: leaves the conference and closes the call screen.
- Mute / unmute the microphone and turn the camera off / on during the call.
- Flip between front and back camera.
- Calls start without a confirmation dialog and without the media-choice list.
- Logged-out users land on Log in.
- In a 1:1 call, when the other person leaves, the call screen closes on its own.
- Ringing timeout: the caller's call ends with "No answer" when nobody joins in time, and the
  callee's notification expires after the same time.
- The incoming call notification shows the caller's name and avatar from the app's local
  contacts, looked up by the caller id in the push (`params.senderId`), and falls back to
  "Incoming video call" when the id is missing or unknown (layer 1 test on
  `CallMessageProcessor`, plus the backend change in the backend's own repository).

## Call lifecycle (user decisions)

- The caller's ringing screen shows the contact's name and avatar, passed from the contact list
  when the call starts (the app already has them).
- "Ringing" becomes "in call" when the first remote peer joins.
- **The incoming call shows who is calling: name and avatar.** The call push carries only the
  caller's user id next to the room id (`params.senderId`, added by a backend change). The app
  looks the caller up in its local contacts (`friend` table) and takes the name and avatar from
  there; until there are photos, the avatar is the caller's initials on their derived colour,
  used as the notification's large icon. The app falls back to "Incoming video call" when the
  id is missing or unknown (for example, a push while logged out), so app and backend can ship
  in either order.
- **Decline only dismisses the notification**; the caller is not told. (`CallRepository.rejectCall`
  and `acceptCall` are `TODO()` stubs today and stay unused.)
- **Ringing timeout (user decision): 45 s.** If no remote peer joins within it, the caller's
  call ends by itself and shows "No answer" briefly before closing. On the callee's side the
  incoming notification expires after the same time (`setTimeoutAfter` on Android). Both are
  client-only: no backend change. The exact duration is the builder's call within 30–60 s.
- Mute and camera-off are **local only**: the other side sees black video and no indicator.
- Deferred (later, likely with the new signaling service): decline that notifies the caller,
  withdrawing the notification when the caller hangs up early,
  and a remote mute/camera-off indicator.

## Localisation (user decision)

All user-facing strings move to string resources (Compose Resources once on Compose): **English
as the default, plus Catalan and Spanish from day one.** Hardcoded labels in layouts and code are
removed as each screen is rebuilt. Maestro flows select by id or test tag, not by visible text,
wherever possible.

Each follows the testing strategy: layer 1 ViewModel tests for the state changes, Maestro flows
updated (`call_contact.yaml` loses the confirmation dialog; login/register flows change entry
point and ids), Roborazzi baselines per migrated screen.

## Delivery order

1. **PR 0 — brand on today's UI:** new icon (adaptive + monochrome), splash, XML theme colours
   switched to Tinta/rec red (Material 3 XML theme), so the app looks coherent while screens
   migrate. No layout changes.
2. **Design-system module** in shared code: theme (light/dark, Tinta palette, type), the mark as
   a vector, and components: top bar (with platform variants), contact row, request card,
   primary/secondary buttons, text field with inline error, empty state, sheet, call control
   bar, badges.
3. **Screens, one PR each**, in an order the builder picks (suggested: Log in/Register → You →
   Contacts + Add contact → Permissions → Call). Each PR records Roborazzi baselines for the new
   screen and updates Maestro flows it affects.

Steps 2–3 run as part of the KMP/Compose migration, not as a separate track.

Calls made by the designer (not asked of the user; correct them if wrong):

- **Compose before KMP.** Screens are built in Compose with CMP-compatible libraries on top of
  today's Android ViewModels and Dagger, and move to `commonMain` (with Metro) when the KMP
  migration reaches them. The redesign does not wait for #183, and does not do the migration.
  The design-system module is written as CMP-ready code (no Android-only APIs in its public
  surface) and becomes a KMP module when the KMP scaffolding exists.
- **iOS variants: seams now, implementations later.** The platform-varying components are
  defined with a seam (expect/actual or a platform slot) and an Android implementation. The
  iOS implementations are built when the iOS app exists.
- **`conference` stays a dynamic feature module** for this work. Turning it into a regular or
  KMP module belongs to the KMP migration.
- **Roborazzi:** no View-screen baselines (step 0 of the testing strategy is skipped, since every
  screen changes on purpose). Each Compose screen records fresh baselines in its own PR, in its
  main states (loading, content, empty, error), light and dark.

## Left to the builder

- Exact Material 3 colour-role mapping, tonal palette and contrast checks.
- Spacing scale, corner radii, elevation, icon set (Material Symbols is fine on both platforms
  unless it looks off on iOS).
- Avatar colour derivation from the user id/username.
- Animation timings for the pulsing dot and viewfinder corners.
- Whether PR 0 moves the splash to the AndroidX SplashScreen API.
- Screen order in step 3 and how the conference migration embeds the WebRTC renderers.
