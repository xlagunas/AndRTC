# iOS app: design

Status: approved on 2026-12-24. Part of #186. Covers #284, #190, #193 and #194 on iOS.

Items marked **(call)** were decided by the author of this document, not by the project owner.

## Why

Most of the testers use iPhones (10 iOS, 2 Android). The shared code already runs on iOS, but there is no
app to install. The goal is a working iOS app that calls, and is called by, the Android app.

The UI starts as the shared Compose one. A native SwiftUI UI may be compared with it later (an A/B test),
so the design keeps the UI replaceable with as few changes as possible.

## Goals

- Log in, contacts, profile and video calls on iPhone, against the current servers.
- iPhone ↔ Android calls in both directions. The iPhone rings when it is locked or the app is closed.
- A fluid UI: this is the owner's main performance concern.
- Replacing the UI touches no ViewModel, repository, WebRTC, push or backend code.

## Non-goals

- Writing the SwiftUI UI now. This design only keeps the door open.
- The new signaling protocol (#285), the SFU (#282) and Core-Telecom on Android.
- iPad layouts, Picture in Picture, screen sharing. App Store release (TestFlight only).

## What would make it a failure

- Testers get an app that cannot ring.
- Business logic in Swift, or in a Compose host, that a second UI would have to write again.

## Approaches

**Navigation root**

- **A. Shared Compose root, used first on iOS (chosen).** Android keeps its Fragments and moves later, in its
  own PR. Reaches the iPhone sooner; two navigations live side by side for a while.
- B. Move Android first (#190, #193), then iOS. One navigation from the start, but it delays the iPhone and
  risks regressions in the app that works.

**Navigation library**

- **JetBrains Navigation (chosen first, replaced on 2026-12-25).** Brings the back swipe, transitions, ViewModel scope per screen and
  state restoration. It draws like any Compose animation, so it costs the same as our own.
- Our own list of screens: no dependency, but all of the above by hand.
- **`UINavigationController` with one Compose controller per screen (chosen on 2026-12-25).** System transitions,
  which stay smooth when the app is busy, but a separate navigation for iOS. It was the fallback, and the first
  measurement on an iPhone failed: Compose closes a screen at a fixed speed, whatever the speed of the finger.
  The owner tried a prototype and chose it. What the screens draw stays shared, and Android is not affected.
  Plan: `docs/superpowers/plans/2026-12-25-ios-native-navigation.md`.

**How two UIs would live together**

- **Two complete roots over the same core (chosen).** The app picks one at launch. Each UI owns its
  navigation, so neither has to host the other's screens.
- Mixing UIs screen by screen inside one navigation: finer grained, but every transition between them
  crosses Compose and UIKit, which spoils the fluidity being compared.
- The **call screen is the exception**: it is presented on its own, outside both navigations, so it can be
  swapped alone.

## Architecture

```
            ┌──────────── iosApp (Swift, Xcode) ────────────┐
            │ entry point · CallKit · PushKit · permissions │
            │ Socket.IO · WebRTC · Google sign-in           │
            └───────┬──────────────────────────┬────────────┘
        UI (one of) │                          │ implements Kotlin interfaces
   ┌────────────────┴───────────┐              │
   │ Compose root │ SwiftUI root │              │
   │  (now)       │  (maybe)     │              │
   └────────────────┬───────────┘              │
                    ▼                          ▼
     ViewModels · states · Navigator · repositories · database (shared)
```

- **`iosApp/`**: the Xcode project. Swift Package Manager brings WebRTC (webrtc-sdk, the same WebRTC milestone as
  `webrtc` in the version catalog, but 150.7871.01: the iOS build of the Android one is ten times bigger) and the
  Socket.IO client.
- **`shared`** (new KMP module) **(call)**: builds the single framework the app links. `commonMain` has the Compose
  root and the start logic now in `app`'s `MainViewModel`; `iosMain` has the iOS Metro graph. Gradle module
  `app` keeps the Android graph.
- Native code is written in **Swift behind the existing Kotlin interfaces**, passed into the graph's factory.
  It avoids Kotlin bindings for Swift libraries.

| Interface | iOS implementation |
|---|---|
| `SignalingConnection` | Swift Socket.IO client (#284) |
| `PeerEngine` | Swift, over WebRTC |
| `PushTokenSource` | APNs and PushKit tokens |
| `IncomingCallNotifier` | CallKit |
| `NotificationAccess` | `UNUserNotificationCenter` |
| `SocialSignIn`, `SocialSignOut` | GoogleSignIn (phase 4) |
| `Navigator` | `UINavigationController`, in `shared` (`iosMain`) |

## Keeping the UI replaceable

Checked in the code on 2026-12-24: ViewModels, states and `domain` packages have no Compose types, with
**one exception**. `CallVideo` has a `@Composable Render(...)`, and it is part of `RemoteParticipant`,
`LocalVideoState` and `PeerEngine`. A SwiftUI screen could not draw it, and Swift cannot implement it, so it
has to change for phase 2 anyway.

Rules:

1. **`CallVideo` becomes a plain handle** without Compose. Drawing it moves to the UI layer: a composable
   that receives the handle, with one implementation per platform.
2. **ViewModels, states and `domain` never import Compose or resources.** Extend the `checkDomainPurity`
   task to cover ViewModel and state files, so CI enforces it.
3. **Hosts only connect** a ViewModel to a screen. The connection that Android has in its Fragments
   (collecting states, showing messages, launching Google) is written once as shared composables in
   `commonMain`, used by iOS now and by Android when it moves. Any decision found there goes to the ViewModel.
4. **UIs navigate only through `Navigator`.** Each UI brings its own implementation.
5. **The graph does not know which UI runs.**
6. **Same accessibility identifiers in both UIs** (today's test tags), so the same Maestro flows test both.
7. **CallKit, audio session, permissions and call start live outside the UI.** A UI only shows the state
   and sends actions.

Not solved now **(call)**: how SwiftUI reads `StateFlow` and sealed states. SKIE 0.10.16, its latest release, supports up to
Kotlin 2.4.21 and the project uses 2.5.0; Swift Export is in Beta. Choose when the native UI starts.
Nothing in phases 1 to 4 depends on it.

## The A/B test (phase 5, only if the owner decides to do it)

- The variant is read once at launch from a local setting, and changed from a hidden option that asks to
  restart. No remote configuration.
- **Every tester uses both variants**, about a week each, half of them starting with each one. With ten
  people, splitting them into two groups would mostly measure the people, not the UI.
- Compare hitches, hangs and launch time (MetricKit, tagged with the variant), and ask what annoyed them,
  without naming the technology.
- The cheapest first step is the call screen alone: the most demanding one, and already swappable.

## Phases

Each phase is one or more PRs against `main`, following the testing strategy.

### 0. Close KMP (done)
#301 is merged. On 2026-12-24 a Pixel 3a XL and an emulator, on the same Wi-Fi and the production servers,
connected four calls, two in each direction, with video on both sides. Not covered: different networks and TURN
(part of phase 2).

### 1. App without calls (done; the cold launch is over the fluidity limits)
Xcode project, `shared`, graph, Ktor Darwin engine, navigation, log in with password, register, contacts, profile,
the notifications page. The Google button is hidden, and calling a contact shows that calls are not available yet **(call)**.

*Done when* the equivalent Maestro flows pass on the simulator against `e2e-backend`, and the first
fluidity check passes. The iOS flows (13 with the back swipe) and the 16 Android ones pass. On the
owner's iPhone everything is fluid except the cold launch, which is slightly over the limits: see `docs/ios-fluidity.md`.

### 2. Calling
Started with a throwaway test of WebRTC video under Compose controls on a real iPhone, because this was the
biggest risk. It passed on 2026-12-25 (`docs/ios-fluidity.md`), so the call screen is the shared Compose one. Then,
with the plan `docs/superpowers/plans/2026-12-25-ios-calls.md`: `CallVideo` without Compose, Socket.IO, `PeerEngine`, audio
session (speaker, interruptions, Bluetooth), camera and microphone permissions, the call screen.

*Done when* iPhone and Android connect with both apps open, in both directions, on the same Wi-Fi and with
one phone on mobile data (through our TURN server). The iPhone gets no pushes until phase 3, so to test the
Android → iPhone direction it joins from a debug-only entry that takes the room id **(call)**.

### 3. Being called
Needs the **paid Apple Developer account** (99 USD a year); enrolling can take days, so start during phase 2.

- **App:** PushKit token, CallKit for incoming calls. Every VoIP push must report a call to CallKit at once, or iOS
  stops delivering them. The caller's name comes from the local `friend` table; if unknown, a generic text.
  It rings for at most `RingingCall.TIMEOUT`, because the server does not announce that the caller hung up.
- **Backend (`andrtc_backend`):** send to APNs directly, since Firebase does not carry VoIP pushes. Choose
  the channel by the token's `platform`, which is stored but not used today. New values: `IOS_VOIP` for calls
  and `IOS` for the rest. One server setting selects Apple's sandbox or production.
- **Backend, for Android:** send call pushes with high priority. Today they have none and can arrive late.
- **Shared code:** `PushTokenDto` always says `ANDROID`; the platform becomes a parameter and iOS registers
  two tokens. iOS registers on every launch, and the backend answers 409 to a repeated token: count it as registered.

Two problems seen in the phase 0 calls, which need the server and also affect Android:

- When one side hangs up, the other takes about 11 seconds to close the call, because nobody tells it.
- Answering on one device leaves the user's other devices ringing.

The backend part can go in parallel with phase 2. APNs carries every iOS push, so the iOS app does not include Firebase **(call)**.

*Done when* a locked iPhone, and one with the app closed, ring and connect with Android.

### 4. Testers
Google sign-in, friend request notifications, room links, icon, and TestFlight, whose crash reports are
enough for now **(call)**. Before opening it to external testers, check whether Apple requires another login option next to Google.

*Done when* the iOS testers install it from TestFlight and make calls.

### 5. Decide the UI
With real use: keep Compose, move single screens, or run the A/B test above. Android moves to the shared root
at any point after phase 1, in its own PR, reusing the shared screens with its own navigation.

## Fluidity

Measured in **release builds on a physical iPhone** with Instruments; debug builds are misleading.

| When | What | If it fails |
|---|---|---|
| End of phase 1 | Forward and back between screens, slow and fast back swipes, contact list scroll while data and pictures load | The Compose navigation failed on 2026-12-25, so `UINavigationController` is now behind `Navigator`. With it, all of this passes; only the cold launch is over the limits (`docs/ios-fluidity.md`) |
| Start of phase 2 | Real video with controls appearing and disappearing | Passed on 2026-12-25 with a prototype. A real call is measured at the end of phase 2; if it fails, optimise, then the call screen in SwiftUI |

- Target: no visible hitches at 60 Hz, and 120 Hz on Pro iPhones (needs an `Info.plist` key).
- Video frames never go through Kotlin: WebRTC's Metal view is embedded as a native view.
- Compose 1.13.0 can freeze the main thread for up to a second with parallel rendering. The fix
  ([compose-multiplatform-core#3633](https://github.com/JetBrains/compose-multiplatform-core/pull/3633)) is only in
  1.14.0-alpha01. If it shows up, turn `parallelRendering` off until 1.14 is stable.

## Testing

- Shared behaviour: layer 1 tests in `commonTest`, also run on the iOS simulator.
- The screens and `Navigator`: tests in `iosTest` on the real UIKit stack, for the start destination, fresh stacks,
  going back, and which ViewModels are alive.
- Swift implementations: kept thin. What can be tested without a device gets XCTest; the rest is in a manual
  call checklist per phase (both directions, Wi-Fi, mobile data, lost connection, mute, camera, hang up).
- Maestro flows: the same files for both platforms, with the app id as a parameter.
- iOS CI runs the shared tests and builds the app on PRs that can affect iOS, but it is not a required
  check: macOS runners have been unreliable. The Maestro flows on iOS are run locally before each iOS PR **(call)**.

## Builder's calls

- Build settings: Debug, Release and E2E configurations, with the same servers as the Android flavors. Plain
  HTTP is allowed only in the ones that use a local server.
- Bundle ids follow Android: `dev.xlagunas.viv` with the `.dev` and `.e2e` suffixes.
- Minimum iOS 16, unless a tester has an older phone. The session token is stored like on Android, in the platform's `KeyValueStore`.
- File layout inside `iosApp/` and `shared`.

## Needed from the owner

- An iPhone in developer mode, with an Apple ID in Xcode (a free one is enough), for the fluidity check at the end of phase 1.
- The paid account, during phase 2.
- The names of the testers' iPhone models and iOS versions, before phase 4.
