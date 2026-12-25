# E2E tests (Maestro)

Black-box flows that run the `e2e` flavor of the Android app, or the `E2E` configuration of the iOS app,
against `e2e-backend`, a JVM fake backend.
App id: `dev.xlagunas.viv.e2e.dev`.

## Prerequisites

- JDK 17 and the Android SDK (`ANDROID_HOME`)
- [Maestro](https://maestro.mobile.dev) CLI (`maestro --version`)
- An emulator or device (`adb devices`)

## Run locally

```bash
# 1. Start the fake backend on 127.0.0.1:8484 (the app reaches it at http://10.0.2.2:8484)
./gradlew :e2e-backend:run                 # keep it running in its own terminal

# 2. Build and install the app (needs a booted emulator)
./gradlew :app:assembleE2eDebug
adb install -r app/build/outputs/apk/e2e/debug/app-e2e-debug.apk

# 3. Run the flows
maestro test --exclude-tags ios-only e2e/
```

On an iOS simulator (needs a Mac with Xcode), with the same backend running:

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration E2E -sdk iphonesimulator -derivedDataPath iosApp/build build
xcrun simctl install booted iosApp/build/Build/Products/E2E-iphonesimulator/Viv.app
maestro --device <simulator UDID> test --include-tags ios e2e/
```

Flows tagged `ios` run on both platforms; the ones also tagged `ios-only`, only on iOS. Flows without
tags need something iOS does not have yet (calls, pushes, Google). CI runs only Android.
Differences between platforms go in a sub-flow or under `when: platform`: `close_keyboard.yaml` instead of
`hideKeyboard`, and `enter_home.yaml` after a login, because a clean iOS install always asks for notifications.

Each flow selects its own scenario (`scripts/select_scenario.js`) and runs `clearState`.
Template for new flows, in this order: `clearState` (kills the previous app process), then the
`runScript` scenario selection (scenario hardcoded in the flow's `env`), then
`runFlow: ../subflows/launch_app.yaml`. That sub-flow launches the app and waits for its first screen
(Log in when logged out, contacts when logged in), retrying the launch because the emulator can kill a process started right after
`clearState` (see the comment in the sub-flow). Sub-flows live outside `flows/`, so they never run
as tests on their own.
No fixed sleeps: use `assertVisible` / `extendedWaitUntil`.

## Backend control endpoints

```bash
curl -X POST localhost:8484/__scenario/logged_in_contacts   # select a scenario (resets routes and request log)
curl localhost:8484/__requests                              # requests received since the scenario was selected
curl localhost:8484/__health
```

Scenarios: `logged_in_contacts` (auth, contact list, search, accept/reject/request, call creation),
`contacts_empty` (logged in, no contacts), `contacts_many` (200 contacts, to measure scrolling; Viv shows their initials, because it only loads `https` pictures), `register` (`PUT /user/` succeeds), `login_rejected`
(`POST /auth` returns 401), `google_known_user` (Google login of an existing account),
`google_new_user` (Google login asks to register, then `POST /auth/social/register` succeeds),
`google_link` (password login, then `POST /user/identities` links Google),
`empty` (no routes). The `e2e` flavor signs in with a fake Google (`login_google`), so no
Google account is needed.

## Assert a request reached the backend

`scripts/assert_request.js` fails the flow unless `GET /__requests` has an entry with the given
method and path (and, optionally, a body containing the `BODY_CONTAINS` substring, matched as plain text):

```yaml
- runScript:
    file: ../scripts/assert_request.js
    env:
      BACKEND_URL: ${BACKEND_URL || 'http://localhost:8484'}
      METHOD: POST
      PATH: /auth
      BODY_CONTAINS: anna
```

## Add a scenario

Add it to `e2e-backend/src/main/java/cat/xlagunas/e2e/backend/Scenarios.kt` (routes and
JSON fixtures), then set it in the `SCENARIO` env of your flow's `runScript`. Each flow owns its scenario. To try a
scenario, select it with `curl -X POST localhost:8484/__scenario/<name>` or run a single flow file
(`maestro test e2e/flows/<flow>.yaml`). The backend only listens on this computer;
`E2E_BACKEND_HOST=<LAN address>` lets a real phone reach it (see `docs/ios-fluidity.md`). `BACKEND_URL` can be overridden with `maestro test -e BACKEND_URL=...`.

Compose screens (Log in, Register, You) expose their `testTag`s as view ids (`login_username`,
`login_password`, `login_button`, `login_create_account`, `register_*`, `profile_back`,
`logout_button`, `profile_link_google`), so flows select them by id. A logged-out launch lands on Log in; a successful
login lands on the contacts home (`search`). Its top bar avatar (`action_profile`) opens You, and
`add_contact_button` opens the Add contact sheet (`add_contact_sheet`, search field
`add_contact_search`, `add_friend_button`, `request_sent_label`). The list is `contacts_list`, with
`contacts_empty`, `requests_section` and `requests_badge` for pending requests.

The page that asks for notifications (`notifications_screen`, `notifications_allow_button`,
`notifications_not_now_button`) opens before contacts only without the notification permission.
`launchApp` grants every permission by default, so a flow that needs the page launches with
`permissions: { notifications: deny }` (see `notifications_not_now.yaml` and
`notifications_allow.yaml`). While notifications are
off, You shows `profile_notifications_off`.

Calling a contact
(`call_friend_button`) opens the call screen (`call_screen`) with no confirmation dialog. The
permissions explanation page (`permissions_allow_button`) is skipped when camera and microphone are
already granted, which `launchApp` does, so flows tap it only conditionally. No signaling server
runs in E2E (the `e2e` flavor of `app` points the call socket at `e2e-backend`), so a call stays
ringing (`call_ringing`) and flows cannot reach "in call"; they cover creation (`PUT /call/`),
ringing and hang up (`call_hang_up_button`, back to the contacts home).
