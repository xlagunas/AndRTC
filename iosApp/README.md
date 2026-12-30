# Viv for iOS

A thin SwiftUI app that shows the shared Compose screens. All the logic, the screens and the dependency
graph are in Kotlin (`shared`, `VivIosApp`); this folder has the Xcode project, its settings,
`iOSApp.swift` and what needs Swift libraries: calls (`iosApp/Calls`) and Google sign-in (`iosApp/Google`).

Not there yet: pushes, so the iPhone does not ring when somebody calls.

## Requirements

- Xcode 27 or later, with an iOS simulator.
- The Android SDK (`ANDROID_HOME`, or `~/Library/Android/sdk`) and a JDK: the build runs Gradle, which
  configures every module, the Android ones too.

## Run it

Open `iosApp/iosApp.xcodeproj`, choose a simulator and press Run. A build phase runs
`./gradlew :shared:embedAndSignAppleFrameworkForXcode`, so there is nothing to build first.

From the command line, for the simulator:

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration E2E -sdk iphonesimulator -derivedDataPath iosApp/build build
```

On an iPhone, turn on Developer Mode and choose your team in Signing & Capabilities. Do not commit the team.

## Calls

The call itself (screen, negotiation, protocol) is Kotlin, in `conference` and `signaling`. Swift implements two of
its interfaces, because their libraries are Swift packages:

- `SignalingConnection`: `SocketIOConnection`, over `socket.io-client-swift`. It reconnects by itself: the library
  starts again on a timer even while an attempt is still running.
- `PeerEngine`: `WebRtcPeerEngine`, over WebRTC. Keep its configuration equal to the Android one.

WebRTC comes from `Packages/WebRTC`, a package with only the address and the checksum of the binary of
[webrtc-sdk](https://github.com/webrtc-sdk/Specs). It is the same WebRTC as on Android (150.7871) but not the same
build: 150.7871.01 is 65 MB, and the 150.7871.10 of Android is 655 MB for iOS. The package of webrtc-sdk itself does
not resolve in this version. To update it, change the address and the checksum of the release.

The simulator has no camera: calls work, without the own video.

While there are no pushes, Debug and E2E join a call from its room id:

```bash
xcrun simctl openurl booted 'viv-debug://join?room=ROOM'
```

On an iPhone:

```bash
xcrun devicectl device process launch --device <device> --payload-url 'viv-debug://join?room=ROOM' dev.xlagunas.viv.dev
```

## Google sign-in

The screens and the flow are shared with Android. Swift only opens Google's page and returns the token
(`GoogleAccounts`, over [GoogleSignIn](https://github.com/google/GoogleSignIn-iOS)).

Each bundle id has its own iOS client, in the Google Cloud project of the Android app. `VIV_GOOGLE_CLIENT` in the
`.xcconfig` is its id without `.apps.googleusercontent.com`; it is not a secret. With `none` the app has no Google
buttons. `GIDServerClientID` is the web client, the one the backend accepts: keep it equal to `GOOGLE_WEB_CLIENT_ID` in
`app/build.gradle`.

E2E signs in with a fake Google (`E2eGoogle`), which the other configurations do not compile.

**Before the App Store:** guideline 4.8 asks an app with Google sign-in for another login that only collects the name and
the email, lets people hide their email, and does not track them for advertising without consent, such as Sign in with
Apple. Viv has none yet.

## Tests

`iosAppTests` runs inside the app: the Swift classes, calls between two WebRTC engines, and the call screen with its
native videos.

```bash
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'id=<simulator UDID>' -derivedDataPath iosApp/build
```

`SocketIOConnectionTests` needs a real signaling server (viv-node) and is skipped without one, also in CI. With one on
port 3000, put `TEST_RUNNER_VIV_SIGNALING_URL=http://localhost:3000` before the command. Run it when you change
`SocketIOConnection`.

## Configurations

Each one has its `.xcconfig` in `Config/`, with the addresses of the backend and of the signaling server.

| Configuration | Bundle id | Server |
|---|---|---|
| Debug | `dev.xlagunas.viv.dev` | the backend of the local network (same address as the `development` flavor; change both) |
| E2E | `dev.xlagunas.viv.e2e.dev` | `e2e-backend` on this Mac (`./gradlew :e2e-backend:run`) |
| Release | `dev.xlagunas.viv` | production |

Debug and E2E use `Config/Info-local.plist`, which allows plain HTTP. Release uses `Config/Info.plist`,
which does not and has no `viv-debug` links. Keep the two equal otherwise.

New files in `iosApp/iosApp/` join the app on their own (synchronized folder): do not add them to the project.
