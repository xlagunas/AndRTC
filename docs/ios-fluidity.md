# Fluidity of the iOS app

The iOS app draws its screens with Compose. This page records whether they feel as smooth as native ones,
measured on a real iPhone with a Release build. The simulator and Debug builds do not count.

**Status: not measured yet.** Everything needed is ready; it takes an iPhone in Developer Mode and an Apple ID in Xcode.

## Pass

- Hitch time ratio under 5 ms/s in every scenario (Apple's "good" level).
- No hang over 250 ms.
- The owner sees nothing stutter.

## Prepare

1. Start the backend on the address of the Mac, only on a Wi-Fi you trust, and choose the long list:

   ```bash
   E2E_BACKEND_HOST=$(ipconfig getifaddr en0) ./gradlew :e2e-backend:run
   ```

   ```bash
   curl -X POST "http://$(ipconfig getifaddr en0):8484/__scenario/contacts_many"
   ```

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

## If something fails

Measure again after each step, in this order:

1. `parallelRendering = false`, if the trace shows the main thread waiting for the renderer.
2. Optimise what the trace names.
3. `UINavigationController` behind `Navigator`. This needs its own plan.
