# Fluidity of the iOS app

The iOS app draws its screens with Compose. This page records whether they feel as smooth as native ones,
measured on a real iPhone with a Release build. The simulator and Debug builds do not count.

**Status: the Compose navigation failed and UIKit replaced it** (`docs/superpowers/plans/2026-12-25-ios-native-navigation.md`).
The final version is not measured yet: the table below is for it. See "First measurements" for what led to the change.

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

Phone, iOS version, commit and date: pending. Three recordings of each; the worst one counts.

| Scenario | Hitch ratio (ms/s) | Longest hang (ms) | Visible stutter |
|---|---|---|---|
| Contacts → You → back with the button | | | |
| Back with the swipe, slow and fast | | | |
| First scroll of 200 contacts while pictures load | | | |
| Add contact sheet with the keyboard | | | |
| Cold launch | | | |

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
