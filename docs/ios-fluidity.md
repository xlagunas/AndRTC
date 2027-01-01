# Fluidity of the iOS app

The iOS app draws its screens with Compose. This page records whether they feel as smooth as native ones,
measured on a real iPhone with a Release build. The simulator and Debug builds do not count.

**Status: measured on 2026-12-25. Everything the user does passes; opening the app does not meet the limits** (one
late frame in each launch and a stop of up to 267 ms, see "Results"). The Compose navigation had failed before, and UIKit replaced
it (`docs/superpowers/plans/2026-12-25-ios-native-navigation.md`); "First measurements" has the numbers that led to it.

## Pass

- Hitch time ratio under 5 ms/s in every scenario (Apple's "good" level).
- No hang over 250 ms, leaving out the first keyboard of each launch: its cost is iOS loading it (see "The first keyboard").
- The owner sees nothing stutter.

## Prepare

1. Start the backend on the address of the Mac, only on a Wi-Fi you trust, and choose the long list:

   ```bash
   E2E_BACKEND_HOST=$(ipconfig getifaddr en0) ./gradlew :e2e-backend:run
   ```

   ```bash
   curl -X POST "http://$(ipconfig getifaddr en0):8484/__scenario/contacts_many"
   ```

   Viv only loads pictures from `https` addresses, and this backend has `http` ones: the contacts show their initials.

2. Install a Release build that talks to it. The separate bundle id keeps `dev.xlagunas.viv` free. Give your
   team id in `DEVELOPMENT_TEAM`, and do not commit it:

   ```bash
   xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Release \
     -destination 'generic/platform=iOS' -derivedDataPath iosApp/build -allowProvisioningUpdates \
     VIV_BASE_URL="http://$(ipconfig getifaddr en0):8484" INFOPLIST_FILE=Config/Info-local.plist \
     PRODUCT_BUNDLE_IDENTIFIER=dev.xlagunas.viv.perf VIV_DISPLAY_NAME="Viv Perf" DEVELOPMENT_TEAM=<team id> build
   ```

   ```bash
   xcrun devicectl device install app --device <iPhone name> iosApp/build/Build/Products/Release-iphoneos/Viv.app
   ```

3. Log in with any username and password. In Instruments, record the app with Animation Hitches and Hangs.

## Results

iPhone 15 Pro Max, iOS 27.2.1, commit 545a4883, 2026-12-25. Three valid recordings of each; the worst one counts. The
launch is the first 3 s and is left out of the other rows.

| Scenario | Hitch ratio (ms/s) | Longest hang (ms) | Result |
|---|---|---|---|
| Contacts → You → back with the button (1) | 1.4 / 1.0 / 0.0 | 47 / 46 / 191 | Pass |
| Back with the swipe, slow and fast (1) | same recordings | same recordings | Pass |
| Scroll of 200 contacts while pictures load (2) | 0.6 / 0.0 / 1.9 | 168 / 146 / 0 | Pass |
| Scroll of 200 contacts with initials | 3.7 / 1.5 / 0.8 | 0 / 0 / 0 | Pass |
| Add contact sheet with the keyboard (3) | 0.0 / 0.6 / 0.0 | 191 / 168 / 146 | Pass |
| Cold launch, six launches (4) | 9.3 / 3.2 / 11.2 / 17.7 / 12.0 / 6.8 | 113 / 267 / 40 / 178 / 84 / 231 | **Fail** |

1. One tour: twice with the button, a slow swipe, a fast one, then the sheet. The numbers are of the whole tour, so they
   are not split by gesture. The owner confirmed that the screen follows the speed of the finger.
2. With a test build, because Viv only loads `https` pictures: in `pictureUrl` (`VivAvatar.kt`) it accepted `http`, and
   it added the launch time to each address so that nothing was cached. Never commit that. The first two recordings end
   with the sheet, where their longest hang is. A fourth recording was discarded: its list was not scrolled.
3. The sheet in the third tour and in the first two recordings with pictures; the numbers are of each whole recording.
   The first tour did not reach the sheet, and the second one not the keyboard.
4. Each launch has one hitch, of 8 to 33 ms, in 0.5 to 3 s of activity, so a single late frame is enough to fail. The
   267 ms stop is before the first screen appears. Part of it (about 30 ms) is loading fonts.

## Call screen prototype

The shared call screen over WebRTC video: the camera sent and received inside the same iPhone, 1280×720 at 30 fps,
with the controls appearing and disappearing every 1.5 s. iPhone 15 Pro Max, 2026-12-25, local branch
`spike/ios-call-video`. The first 3 s are left out.

| Controls | Hitch ratio (ms/s) | Longest hang (ms) | Result |
|---|---|---|---|
| Compose, three recordings | 1.3 / 0.6 / 0.0 | 0 / 0 / 0 | Pass |
| SwiftUI, one recording, to compare | 0.0 | 0 | Pass |

- The only late frame, in two of the three, is the change from ringing to in call (8 and 25 ms). The controls caused none.
- Another recording was discarded because the iPhone locked itself in the middle.
- It is not a real call: no network, no sound, and at most 22 s.

## First measurements

iPhone 15 Pro Max, iOS 27.2.1, 2026-12-24 and 25. Hitch ratio in ms/s of each recording.

| Scenario | Compose navigation | UIKit prototype |
|---|---|---|
| Scroll of 200 contacts with initials, no pictures | 0.0 / 1.0 / 0.0 | not measured |
| Contacts → You → back, buttons and swipes (*) | 13.6 / 8.1 / 13.4 | 0.0 / 0.0 / 2.1 |
| The same, followed by the Add contact sheet | 27.5 / 8.7 / 17.5 | 3.2 / 70.8 / 3.4 |

(*) The part of each recording before the sheet, cut by hand from the trace, so it is approximate.

- With Compose the back swipe always closed at the same speed, and the owner noticed. The prototype felt very fluid.
- The 70.8 is one stop of 1.4 s on the first tap on a text field. Without it that recording gives about 6.
- The first keyboard stopped the app for 0.8 s with Compose and 0.9 and 1.4 s with the prototype. See "The first keyboard".
- Two prototype recordings have a gap of 3.2 and 1.9 s without samples, in the sheet part. Probably the recorder failed, but it is not proved.

## The first keyboard

How long the app stops on the first tap on a text field after a cold launch. The control is an app with nothing but
a UIKit `UITextField`. Same iPhone, 2026-12-25, commit 545a4883, launches of both apps in turn; in ms.

| App | 1 | 2 | 3 | Median |
|---|---|---|---|---|
| Control (UIKit only) | 1833 | 230 | at least 74 (*) | at least 230 |
| Viv, contacts search | 190 | 317 | 110 | 190 |

(*) The tap came at the end of the recording, which cut the stop. The median is at least 230 whatever its real length.

- Viv is not slower than an app without Compose, so it is the price of iOS and there is nothing to fix in Viv.
- The long stop also happens without Compose. The 1833 was the first launch of the first session; Viv was the first of
  the second one, seven hours later, and stopped 317.
- Three launches of each app are few: they show that Viv is not the cause, not how often the long stop appears.

## If something fails

Measure again after each step, in this order:

1. `parallelRendering = false`, if the trace shows the main thread waiting for the renderer.
2. Optimise what the trace names.
3. A native screen in SwiftUI for the one that fails. The spec has the criteria. This needs its own plan.
