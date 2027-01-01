# Google sign-in on the iPhone

Approved in conversation on 2026-12-30. It brings forward the Google part of phase 4 of the
[iOS app design](2026-12-24-ios-app-design.md), before the pushes: it needs no server change and, as far as we have
seen, no paid Apple account.

## Why

Someone who created their Viv account with Google has no password, so today they cannot log in on the iPhone.

## Goals

- "Continue with Google" on Log in and Register, "Choose your username", and "Link Google account" on You, with the
  behaviour and the texts that Android has (part 2 of the
  [Google login design](2026-12-24-google-login-and-notifications-design.md)).
- Logging out also forgets the Google account.
- A build without a Google client ID works as today, with no Google buttons.

## Not now

- **Sign in with Apple, or another equivalent login.** App Store guideline 4.8 (read on 2026-12-30) asks an app with
  Google login to offer another one that only collects name and email, lets people hide their email, and does not
  track them for advertising without consent. Our own registration asks for the email, so we do not count on it being
  enough. It needs the paid account and server changes. **It blocks the App Store, not testing on our iPhone.**
- Changes to the Android screens, whose Fragments keep their own connection to the ViewModels (AndRTC#193).
- Silent sign-in from an earlier session. The Viv session is ours, not Google's.

## Approaches

| | For | Against |
|---|---|---|
| **GoogleSignIn 10.1.0 (chosen)** | Official. Takes our nonce. Asks for a token for the web client, the one the server already accepts | Brings five more packages (AppAuth, GTMAppAuth, app-check and others) |
| Our own OAuth over `ASWebAuthenticationSession` | No library | Security code of ours to maintain. The token would name the iOS client, so the server settings would change |
| Google's web page in a web view | None | Google refuses sign-in in embedded web views |

## Shape

```
 shared screens (user)          VivScreen, hosts, SocialSignInEffect   (exist, or get a parameter)
        │ SocialSignIn / SocialSignOut
 shared/iosMain                 NativeSocialSignIn                      (new, Kotlin)
        │ NativeGoogle
 iosApp                         GoogleAccounts → GIDSignIn              (new, Swift)
```

- The ViewModels, the API and the errors do not change.
- `SocialSignIn` is null when there is no client ID, and null hides the buttons.
- The token goes from Google to the server and is kept only in memory by our code. The library keeps its own session
  in the Keychain until log out. Neither the token nor the nonce is ever logged.
- The user closing Google's page is a cancellation, and it shows nothing. The library also reports a page that could
  not open as one. Every other failure shows the existing
  "Google sign-in is not available" message.

**Client IDs.** One iOS client in the Google Cloud project of Android for each bundle id: `dev.xlagunas.viv.dev` and
`dev.xlagunas.viv`. They are not secrets and live in the `.xcconfig` files. The web client ID is the one in
`app/build.gradle`.

**E2E.** That configuration uses a fake Google, compiled only there, that answers `e2e-id-token` like the Android one.

## Testing

- Compose tests on the simulator: each host with a fake `SocialSignIn`, and the whole journey through the native
  navigation.
- Kotlin and Swift tests of each side of the bridge: token, cancellation, failure, answers that come late.
- The three Google Maestro flows, also on iOS.
- By hand, on the iPhone: a known account, a new account, linking, closing Google's page, logging out and choosing
  another account. No automatic test covers the real Google.

## Needed from the owner

The two iOS clients. Everything but the test by hand can be done without them.
