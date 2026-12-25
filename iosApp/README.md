# Viv for iOS

A thin SwiftUI app that shows the shared Compose screens. All the logic, the screens and the dependency
graph are in Kotlin (`shared`, `VivIosApp`); this folder only has the Xcode project, its settings and
`iOSApp.swift`.

Not there yet: calls (the button says so), pushes and Google sign-in.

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

## Configurations

Each one has its `.xcconfig` in `Config/`.

| Configuration | Bundle id | Server |
|---|---|---|
| Debug | `dev.xlagunas.viv.dev` | the backend of the local network (same address as the `development` flavor; change both) |
| E2E | `dev.xlagunas.viv.e2e.dev` | `e2e-backend` on this Mac (`./gradlew :e2e-backend:run`) |
| Release | `dev.xlagunas.viv` | production |

Debug and E2E use `Config/Info-local.plist`, which allows plain HTTP. Release uses `Config/Info.plist`,
which does not. Keep the two equal otherwise.

New files in `iosApp/iosApp/` join the app on their own (synchronized folder): do not add them to the project.
