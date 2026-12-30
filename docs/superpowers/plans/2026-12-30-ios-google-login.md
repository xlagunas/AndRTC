# Google Sign-In on iOS Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Log in, register and link an account with Google on the iPhone, as on Android.

**Architecture:** The shared hosts of `user` get an optional `SocialSignIn`. `shared/iosMain` implements it over `NativeGoogle`, a small interface that Swift implements with GoogleSignIn. The ViewModels and the server do not change.

**Tech Stack:** Kotlin 2.5.0, Compose Multiplatform 1.13.0, Metro 1.6.1, Swift 5, GoogleSignIn-iOS 10.1.0 (SPM), XCTest, Maestro.

**Spec:** `docs/superpowers/specs/2026-12-30-ios-google-login-design.md`

## Global Constraints

- Branch `feature/ios-google-login`, on top of `feature/ios-calls` (AndRTC PR 309). Its PR targets that branch until it is merged.
- GoogleSignIn exactly `10.1.0`; product `GoogleSignIn` only, not `GoogleSignInSwift`.
- iOS 16.0 stays the minimum.
- Never log a token, a nonce or a provider's message: only error types and codes.
- No new user-facing strings: the existing `social_*` ones cover everything.
- No Compose back handlers in shared screens. No `Dispatchers.*` in new code: inject `CoroutineDispatchers`.
- The fake Google must not be compiled into Debug or Release.
- Never commit the Apple team id.
- Android behaviour and its Roborazzi baselines stay as they are.

## Review Focus

1. Google's page covers the app while it is open: the request must survive and be asked once (Tasks 1 and 6).
2. Google answers twice, or after the screen has gone: the second answer is ignored, with no crash (Task 3).
3. Logging out runs outside the main thread, and GoogleSignIn is UIKit code: sign-out must reach Swift on the main thread (Task 3).
4. The email already has a password account: Log in opens in linking mode, from Log in, Register and "Choose your username" (Task 2).
5. No client ID, as in CI or a fresh clone: the app builds, starts and shows no Google button (Task 4).

---

### Task 1: The shared hosts offer Google

**Files:**
- Modify: `user/src/commonMain/kotlin/cat/xlagunas/user/login/LoginHost.kt`, `register/RegisterHost.kt`, `profile/ProfileHost.kt`
- Create: `user/src/commonMain/kotlin/cat/xlagunas/user/social/SocialLoginEffects.kt`
- Modify: `shared/src/commonMain/kotlin/cat/xlagunas/viv/ui/VivScreen.kt` (pass null for now)
- Test: `user/src/iosTest/kotlin/cat/xlagunas/user/HostsIosTest.kt`

**Interfaces:**
- Consumes: `SocialSignInEffect`, `SocialLoginViewModel`, `SocialLoginState.isReady()`, `SocialLoginFailure.message()` / `linkMessage()`.
- Produces (`signIn == null` hides Google):

```kotlin
@Composable fun LoginHost(viewModel: LoginViewModel, socialViewModel: SocialLoginViewModel, messages: VivMessages, signIn: SocialSignIn?)
@Composable fun RegisterHost(viewModel: RegisterViewModel, socialViewModel: SocialLoginViewModel, messages: VivMessages, signIn: SocialSignIn?, onBack: () -> Unit)
@Composable fun ProfileHost(viewModel: ProfileViewModel, messages: VivMessages, permission: NotificationPermission, signIn: SocialSignIn?, onBack: () -> Unit)
@Composable internal fun SocialLoginEffects(viewModel: SocialLoginViewModel, state: SocialLoginState, signIn: SocialSignIn, messages: VivMessages)
```

- [ ] **Step 1: Write the failing tests** in `HostsIosTest`. The fake is `SocialSignIn { nonce -> nonces += nonce; SocialCredential("id-token") }`; routes and fixtures are those of `SocialLoginCoreTest` and `LinkingCoreTest`.
  - `givenGoogle_whenLoginTapped_thenAskedOnceWithTheNonceAndLoggedIn`: tap `login_google`; `nonces` has exactly the nonce of the fixture, the backend received `POST /auth/social` with `id-token`, and the navigator recorded the entry to the app.
  - `givenGoogleUnavailable_whenLoginTapped_thenMessageShownOnce`: the fake throws `SocialSignInException(Unavailable)`; `social_unavailable` appears, goes away and does not come back.
  - `givenGoogleCancelled_whenLoginTapped_thenNoMessageAndEnabledAgain`.
  - `givenNoSignIn_whenLoginShown_thenNoGoogleButton`; the same for Register (`register_google`) and You (`profile_link_google`).
  - `givenPendingLinking_whenLoginShown_thenLinkingAndNoGoogleButton`: after `pendingSocialLogin.startLinking("id-token")`.
  - `givenExpiredTokenToLink_whenPasswordLogin_thenGoogleIsAskedAgain`: `POST /user/identities` answers 401 `INVALID_TOKEN` and then 204; `nonces.size == 1`.
  - `givenGoogle_whenRegisterTapped_thenLoggedIn`.
  - `givenGoogle_whenLinkTapped_thenLinkedMessage`: `social_linked` is shown and `POST /user/identities` was received.
  - `givenIdentityInUse_whenLinkTapped_thenItsMessage`: `social_identity_in_use`.
- [ ] **Step 2: Run them.** `./gradlew :user:iosSimulatorArm64Test --tests '*HostsIosTest*'`. Expected: it does not compile, because the parameters do not exist.
- [ ] **Step 3: Implement.** Connect the screens exactly as `LoginFragment`, `RegisterFragment` and `ProfileFragment` do, with `messages.show` in place of `displayMessage`. `LoginHost` has two effects: `SocialLoginEffects`, and a `SocialSignInEffect` for `LoginState.RequestingCredential`. Remove "It offers no Google … yet" from the three KDocs. `VivScreen` gets its `SocialLoginViewModel` with `viewModel(factory = …)` and passes `signIn = null`.
- [ ] **Step 4: Run them again**, and `./gradlew :user:testDevelopmentDebugUnitTest`. Expected: PASS, with no baseline changed.
- [ ] **Step 5: Commit** `Offer Google sign-in in the shared login, register and profile hosts`.

### Task 2: "Choose your username" on iOS

**Files:**
- Create: `user/src/commonMain/kotlin/cat/xlagunas/user/social/SocialRegisterHost.kt`
- Modify: `shared/src/commonMain/kotlin/cat/xlagunas/viv/navigation/Route.kt`, `CommandNavigator.kt`, `shared/src/commonMain/kotlin/cat/xlagunas/viv/ui/VivScreen.kt`, `shared/src/iosMain/kotlin/cat/xlagunas/viv/ui/ComposeScreens.kt`, `shared/src/iosMain/kotlin/cat/xlagunas/viv/VivIosApp.kt` (passes null)
- Test: `HostsIosTest.kt`, `CommandNavigatorTest.kt`, `VivScreensHarness.kt`, `VivScreensIosTest.kt`

**Interfaces:**
- Consumes: the hosts of Task 1.
- Produces: `Route.SocialRegistration`; `VivScreen(…, signIn: SocialSignIn?, …)` and `ComposeScreens(…, signIn: SocialSignIn?, …)`, both right after `permission`;

```kotlin
@Composable fun SocialRegisterHost(viewModel: SocialRegisterViewModel, messages: VivMessages, signIn: SocialSignIn?, onBack: () -> Unit)
```

- [ ] **Step 1: Write the failing tests.**
  - `CommandNavigatorTest`: replace `givenSocialRegistration_whenNavigating_thenNothingIsSent` with `…_thenItIsPushed`: `NavCommand.Push(Route.SocialRegistration)`.
  - `HostsIosTest.givenNothingPending_whenSocialRegisterShown_thenBackToLogin`: the navigator recorded Log in.
  - `HostsIosTest.givenServerError_whenCreateTapped_thenMessageShownOnce`.
  - `VivScreensIosTest`, with one shared `PendingSocialLogin` in the harness and `SocialLoginViewModel` and `SocialRegisterViewModel` in its factory:
    - `givenNewGoogleUser_whenUsernameChosen_thenContacts`: `login_google`, then `social_create`; contacts is the only screen on the stack.
    - `givenChooseUsername_whenGoesBack_thenLoginAndTokenForgotten`: `pendingSocialLogin.value.value` is null.
    - `givenEmailInUse_whenGoogleTapped_thenLoginInLinkingMode`, once from Log in and once from Register: one screen on the stack, and no `login_google`.
    - `givenChooseUsername_whenHaveAccount_thenLoginInLinkingMode`: closing the old screen must not drop the token.
- [ ] **Step 2: Run them.** `./gradlew :shared:iosSimulatorArm64Test :user:iosSimulatorArm64Test`. Expected: it does not compile.
- [ ] **Step 3: Implement.** The host does what `SocialRegisterFragment` does. `onScreenShown()` is called with `repeatOnLifecycle(RESUMED)`. Remove the unused logger of `CommandNavigator`.
- [ ] **Step 4: Run them again**, and `./gradlew :shared:testDevelopmentDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `Add the username screen of Google users to the iOS navigation`.

### Task 3: The Kotlin side of Google

**Files:**
- Create: `shared/src/iosMain/kotlin/cat/xlagunas/viv/social/NativeGoogle.kt`, `NativeSocialSignIn.kt`
- Modify: `shared/src/iosMain/kotlin/cat/xlagunas/viv/VivIosApp.kt`, `di/IosAppGraph.kt`, `di/IosAppModule.kt`, `iosApp/iosApp/iOSApp.swift` (passes `nil`)
- Test: `shared/src/iosTest/kotlin/cat/xlagunas/viv/social/NativeSocialSignInTest.kt`, `IosAppGraphTest.kt`

**Interfaces:**
- Produces:

```kotlin
/** Google sign-in, which Swift implements. Called on the main thread; each sign-in answers once, there too. */
interface NativeGoogle {
    fun signIn(nonce: String, presenter: UIViewController, onToken: (String) -> Unit, onCancelled: () -> Unit, onFailed: () -> Unit)
    fun signOut()
}
class NativeSocialSignIn(google: NativeGoogle, dispatchers: CoroutineDispatchers, presenter: () -> UIViewController) : SocialSignIn
class NativeSocialSignOut(google: NativeGoogle?, dispatchers: CoroutineDispatchers) : SocialSignOut
```

`VivIosApp` gets `nativeGoogle: NativeGoogle?` as its last parameter. `IosAppGraph.Factory.create` gets `@Provides socialSignOut: SocialSignOut` as its last one, and `provideSocialSignOut` goes away.

- [ ] **Step 1: Write the failing tests** in `NativeSocialSignInTest`, with a hand-written `FakeNativeGoogle` that keeps the callbacks.
  - `givenToken_whenSignIn_thenCredentialWithIt`, and Google got the nonce and the presenter.
  - `givenCancelled_whenSignIn_thenCancelledFailure`; `givenFailure_whenSignIn_thenUnavailableFailure`.
  - `givenTwoAnswers_whenSignIn_thenTheFirstCounts`.
  - `givenCancelledCoroutine_whenGoogleAnswers_thenNothingHappens`.
  - `givenBackgroundThread_whenSignOut_thenGoogleIsCalledOnTheMainDispatcher`: a `main` dispatcher that records its dispatches.
  - `givenNoGoogle_whenSignOut_thenNothingFails`.
- [ ] **Step 2: Run them.** `./gradlew :shared:iosSimulatorArm64Test --tests '*NativeSocialSignInTest*'`. Expected: it does not compile.
- [ ] **Step 3: Implement.** `withContext(dispatchers.main)` around `suspendCancellableCoroutine`, resuming only while `isActive`. In `VivIosApp` the presenter is the screen in front: `navigation.controller`, or the last of its `presentedViewController` chain. The callbacks must not capture `VivIosApp` or a controller.
- [ ] **Step 4: Run** `./gradlew :shared:iosSimulatorArm64Test`. Expected: PASS.
- [ ] **Step 5: Commit** `Bridge Google sign-in between Kotlin and Swift`.

### Task 4: The Swift side of Google

**Files:**
- Create: `iosApp/iosApp/Google/GoogleAccounts.swift`, `iosApp/iosApp/Google/E2eGoogle.swift`, `iosApp/iosAppTests/GoogleAccountsTests.swift`
- Modify: `iosApp/iosApp/iOSApp.swift`, `iosApp/iosApp.xcodeproj/project.pbxproj`, `Package.resolved`, the three `Config/*.xcconfig`, `Config/Info.plist`, `Config/Info-local.plist`

**Interfaces:**
- Consumes: `NativeGoogle` of Task 3.
- Produces: `GoogleSettings(clientId: String?)`, whose `make() -> NativeGoogle?` is nil without a client; and, so the tests need no Google:

```swift
protocol GoogleSession {
    func signIn(presenting: UIViewController, nonce: String, completion: @escaping (_ idToken: String?, _ error: Error?) -> Void)
    func signOut()
}
final class GoogleAccounts: NativeGoogle { init(session: GoogleSession) }
```

**Settings.** `VIV_GOOGLE_CLIENT` is the client ID without `.apps.googleusercontent.com`, or `none`. The plists derive the rest:

| Key | Value |
|---|---|
| `GIDClientID` | `$(VIV_GOOGLE_CLIENT).apps.googleusercontent.com` |
| `GIDServerClientID` | the `GOOGLE_WEB_CLIENT_ID` of `app/build.gradle` |
| `CFBundleURLSchemes` (own entry) | `com.googleusercontent.apps.$(VIV_GOOGLE_CLIENT)` |

All three configurations start with `none`; Task 6 fills in Debug and Release.

- [ ] **Step 1: Add the package** GoogleSignIn, `exactVersion` 10.1.0, to the app target, and `E2E` to `SWIFT_ACTIVE_COMPILATION_CONDITIONS` of the E2E configuration in `project.pbxproj` (`"DEBUG E2E"`; the project sets it, so the xcconfig would lose). Resolve: `xcodebuild -resolvePackageDependencies -project iosApp/iosApp.xcodeproj -scheme iosApp -derivedDataPath iosApp/build`. Expected: exit 0, and `Package.resolved` has `googlesignin-ios` 10.1.0.
- [ ] **Step 2: Write the failing tests** in `GoogleAccountsTests`, with a fake `GoogleSession`.
  - `testGivenToken_whenSignIn_thenTokenOnly`; `testGivenClosedPage_whenSignIn_thenCancelledOnly` (`GIDSignInError.canceled`).
  - `testGivenAnyOtherError_whenSignIn_thenFailedOnly`: `GIDSignInError.keychain` and a `URLError`.
  - `testGivenNoTokenAndNoError_whenSignIn_thenFailedOnly`.
  - `testGivenNoClient_whenMade_thenNil`: nil, empty and `none.apps.googleusercontent.com`.
  - `testGivenTheApp_thenItsUrlSchemeMatchesItsClient`: reads the `Info.plist` of the host app.
- [ ] **Step 3: Run them** with `xcodebuild test … -only-testing:iosAppTests/GoogleAccountsTests`. Expected: it does not compile.
- [ ] **Step 4: Implement.** The real `GoogleSession` calls `GIDSignIn.sharedInstance.signIn(withPresenting:hint:additionalScopes:nonce:completion:)` and returns `result?.user.idToken?.tokenString`. `E2eGoogle` is inside `#if E2E` and answers `e2e-id-token`. `iOSApp` uses it in E2E and `GoogleSettings` elsewhere. `onOpenURL` runs in every configuration: `GIDSignIn.sharedInstance.handle(url)` first, and `viv-debug` only in `DEBUG`.
- [ ] **Step 5: Run the whole Swift suite.** Expected: 0 failures; the signaling and real camera tests are skipped as before.
- [ ] **Step 6: Build Release for the simulator** and look for the fake: `strings` on the app binary finds no `e2e-id-token`. Write down the app size before and after.
- [ ] **Step 7: Commit** `Sign in with Google on iOS`.

### Task 5: Flows, documentation and all the checks

**Files:**
- Modify: `e2e/flows/google_login.yaml`, `google_register.yaml`, `google_link.yaml` (tag `ios`), `e2e/README.md`, `iosApp/README.md`, `CLAUDE.md`, `.github/workflows/ios.yml` if a path is missing

- [ ] **Step 1: Tag the three flows** and run them on the simulator with `:e2e-backend:run`. Expected: 3 passed. A step that only fails on iOS is fixed without weakening the Android one.
- [ ] **Step 2: Run every `ios` flow.** Expected: all pass.
- [ ] **Step 3: Update the documents.** `CLAUDE.md`: iOS is no longer "without Google sign-in", `CommandNavigator`, the `user`, `shared` and `iosApp` rows. `iosApp/README.md`: a "Google" section with the client IDs, `none`, and guideline 4.8 as a blocker for the App Store.
- [ ] **Step 4: Run** `./gradlew spotlessApply`, then `assembleDevelopmentDebug testDevelopmentDebugUnitTest checkDomainPurity :app:checkE2eIsolation :app:testE2eDebugUnitTest`, every `iosSimulatorArm64Test` of `CLAUDE.md`, and the whole Swift suite. Expected: all pass.
- [ ] **Step 5: Commit** `Run the Google flows on iOS and document the setup`.

### Task 6: The real Google, on the iPhone

Needs the owner: the two iOS clients, and the phone.

- [ ] **Step 1: Client IDs.** Put them in `Debug.xcconfig` and `Release.xcconfig`. Build Debug for the iPhone with the production server and install it.
- [ ] **Step 2: Try it**, with the owner:
  1. An account that already uses Google on Android: it enters, with the same contacts.
  2. Close Google's page: no message, and the button works again.
  3. Log out and tap Google again: it lets you choose the account.
  4. A Google account that is new to Viv: "Choose your username", then contacts.
  5. A Google account whose email has a password account: linking mode, password, "Google linked".
  6. Link from You.
  7. No network: a message, and the button works again.
- [ ] **Step 3: If the server refuses the token**, decode the claims `aud`, `azp` and `nonce` locally, without printing the rest: `aud` must be the web client.
- [ ] **Step 4: Record the results** in `docs/ios-google-login-checklist.md` and commit `Record the Google sign-in tests on the iPhone`.
