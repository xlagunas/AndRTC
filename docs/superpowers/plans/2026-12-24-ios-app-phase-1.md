# iOS app, phase 1 (app without calls): Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** an iPhone app where a person logs in with a password, registers, manages contacts and sees their profile, against the current servers.

**Architecture:** a new KMP module, `shared`, holds what both apps need to start (start logic, ViewModel bindings, common providers), a Compose root on JetBrains Navigation, and the iOS Metro graph. The Xcode project in `iosApp/` only shows the view controller that `shared` returns. Android keeps its Fragments and starts using `shared` for the code that moved out of `app`.

**Tech Stack:** Kotlin 2.5.0, Compose Multiplatform 1.13.0, JetBrains Navigation 2.10.0, JetBrains Lifecycle 2.11.0, Metro 1.6.1, Ktor 3.6.3 (Darwin engine), SQLDelight native driver, Xcode 27.3, Maestro.

**Spec:** `docs/superpowers/specs/2026-12-24-ios-app-design.md` (section "1. App without calls" and "Keeping the UI replaceable").

## Global Constraints

- ViewModels, states and `domain` never import Compose or resources. UIs navigate only through `Navigator`.
- The iOS graph does not know which UI runs: it receives the `Navigator`.
- No business logic in Swift or in a Compose host. A decision found in a host goes to the ViewModel.
- Test tags keep today's names: the same Maestro flows run on both platforms.
- Bundle ids: `dev.xlagunas.viv` (Release), `dev.xlagunas.viv.dev` (Debug), `dev.xlagunas.viv.e2e.dev` (E2E; the same id as the Android e2e app, so the flows need no parameter).
- Servers: Release `https://api.viv.xlagunas.dev`, Debug `http://192.168.0.159:8080`, E2E `http://localhost:8484`. Plain HTTP is allowed only in Debug and E2E.
- Minimum iOS 16.0. iPhone only, portrait and landscape.
- The Google buttons are hidden on iOS, and no Firebase is added.
- User-facing text goes in `resources` in English, Catalan and Spanish. Versions only in `gradle/libs.versions.toml`.
- Classes that move out of `app` keep their package, so no import changes.
- Before each PR: `./gradlew spotlessApply`, then `assembleDevelopmentDebug testDevelopmentDebugUnitTest checkDomainPurity :app:checkE2eIsolation :app:testE2eDebugUnitTest`, and the `iosSimulatorArm64Test` of every module touched. "Android checks" below means the first group.
- Commit messages: short imperative sentences in English. Never commit to `main`.

## Review Focus

1. **Tapping back twice quickly** on You or Register: the app shows the previous screen, never an empty one (Task 3).
2. **Logging out on iPhone, which has no push token yet**: it logs out instead of showing "couldn't log out" (Task 5).
3. **A message whose screen closes**, such as "registered, please log in": it is still readable on the next screen (Task 4).
4. **Notifications changed in iOS Settings** while the app is in the background: You is right when the person comes back (Task 4).
5. **The server cannot be reached at launch** with a saved session: contacts opens with the stored list (Task 7, `contacts_list_and_cache.yaml`).

## Pull requests

| PR | Tasks | What a reviewer gets |
|---|---|---|
| 1 | 1, 2 | `shared` exists and Android runs on it, with no visible change |
| 2 | 3, 4 | The Compose root, tested, still without an app |
| 3 | 5, 6 | The app opens on the simulator |
| 4 | 7 | The Maestro flows pass on iOS |
| 5 | 8 | Fluidity measured, and what it led to |

## File map

```
shared/build.gradle                              framework "Shared", static; targets like the other KMP modules
shared/src/commonMain/kotlin/cat/xlagunas/viv/
  home/MainViewModel.kt, SessionState.kt         moved from app
  logging/LoggingConfiguration.kt                moved from app
  di/ViewModelModule.kt                          moved from app
  di/CommonModule.kt                             providers that both graphs repeat today
  navigation/Route.kt, ComposeNavigator.kt       destinations and the Navigator of the Compose root
  call/CallLauncher.kt                           starts a call outside the UI; phase 1 says it cannot
  ui/VivApp.kt                                   the Compose root
shared/src/iosMain/kotlin/cat/xlagunas/viv/
  di/IosAppGraph.kt, IosAppModule.kt             the iOS graph
  notification/IosNotificationAccess.kt
  push/NoPushTokenSource.kt
  VivIosApp.kt                                   what Swift uses
user|contact/src/commonMain/…/*Host.kt           ViewModel ↔ screen, one per screen
designsystem/…/components/VivMessages.kt         messages that outlive a screen
iosApp/                                          Xcode project
```

---

### Task 1: `shared` module with the start logic

**Files:**
- Create: `shared/build.gradle`, `shared/src/commonMain/kotlin/cat/xlagunas/viv/di/CommonModule.kt`
- Move from `app/src/main/java/cat/xlagunas/viv/` to `shared/src/commonMain/kotlin/cat/xlagunas/viv/`: `home/MainViewModel.kt`, `home/SessionState.kt`, `logging/LoggingConfiguration.kt`, `di/ViewModelModule.kt`
- Move: `core/src/androidMain/kotlin/cat/xlagunas/core/di/ViewModelFactory.kt` to `commonMain`
- Move tests: `app/src/test/java/cat/xlagunas/viv/home/MainCore{Harness,Test}.kt` to `shared/src/commonTest/kotlin/cat/xlagunas/viv/home/`
- Modify: `settings.gradle`, `build.gradle` (`coverageModules`, `multiplatformModules`), `app/build.gradle`, `app/.../di/{ApplicationComponent,ApplicationModule,DatabaseModule}.kt`, `.github/workflows/android.yml` (two coverage lists), `.github/workflows/ios.yml`, `CLAUDE.md`

**Interfaces:**
- Produces: `@BindingContainer class CommonModule` providing `VivDatabase` (from a `SqlDriver`), `UserDao`, `FriendDao`, `UserConverter`, `FriendConverter`, `AuthDataStore`, `TimeProvider`, `@ApplicationScope CoroutineScope`, with the scopes they have today. Each graph still provides `SqlDriver`, `KeyValueStore`, `CoroutineDispatchers` (`Dispatchers.IO` is not common), `HttpClient`, `Navigator` and `NotificationAccess`.
- Produces: `ViewModelFactory(creators: Map<KClass<out ViewModel>, () -> ViewModel>)` in common code.

- [ ] **Step 1: Create the module.** Copy `user/build.gradle` as a base: namespace `cat.xlagunas.shared`, Metro, Compose and serialization plugins, no Roborazzi. Depend with `api` on `:core`, `:user`, `:contact`, `:push`, `:designsystem`, `:resources`; not on `:call` or `:conference`. Keep `linkerOpts '-lsqlite3'` and the `testDevelopmentDebugUnitTest` alias.
- [ ] **Step 2: Move the tests first** and make them common: `inMemoryDriver()`, `kotlin.test` annotations, `rule.wrap { }` / `backend.wrap { }`, and a `ViewModelProvider.Factory` that overrides the `KClass` method. The five test names and their assertions do not change.
- [ ] **Step 3: Run** `./gradlew :shared:testAndroidHostTest`. Expected: does not compile, `MainViewModel` is unresolved.
- [ ] **Step 4: Add the failing test of the factory** in `core/src/commonTest/.../di/ViewModelFactoryTest.kt`:

```kotlin
@Test
fun givenRegisteredViewModel_whenCreatedByClass_thenReturnsIt() {
    val factory = ViewModelFactory(mapOf(FooViewModel::class to { FooViewModel() }))
    assertThat(factory.create(FooViewModel::class, CreationExtras.Empty)).isInstanceOf<FooViewModel>()
}

@Test
fun givenUnknownViewModel_whenCreated_thenFailsNamingIt() {
    val failure = assertFailure { ViewModelFactory(emptyMap()).create(FooViewModel::class, CreationExtras.Empty) }
    failure.isInstanceOf<IllegalArgumentException>()
    failure.messageContains("FooViewModel")
}
```

- [ ] **Step 5: Move the classes** and override only `create(modelClass: KClass<T>, extras: CreationExtras): T` in `ViewModelFactory`. Exact lookup by key; drop the `isAssignableFrom` search, which no binding uses.
- [ ] **Step 6: Extract `CommonModule`** from `ApplicationModule` and `DatabaseModule`, add it to `ApplicationComponent`, and add `implementation project(':shared')` to `app`. `DatabaseModule` keeps only the `SqlDriver`.
- [ ] **Step 7: Run** `./gradlew :core:testAndroidHostTest :shared:testAndroidHostTest :core:iosSimulatorArm64Test :shared:iosSimulatorArm64Test`, then the Android checks. Expected: all pass, `ApplicationGraphTest` included. If the Android `ViewModelProvider` asks for the `Class` method, the graph test fails: override that one too, in an Android subclass bound by `app`.
- [ ] **Step 8: Open the app** on an emulator (`e2e` variant): `maestro test e2e/flows/smoke.yaml e2e/flows/logout.yaml`. Expected: both pass.
- [ ] **Step 9: Document and commit.** Add `shared` to the module table, the iOS test command and the coverage list in `CLAUDE.md`. `git commit -m "Move the start logic and common providers to a shared module"`

### Task 2: Keep Compose out of ViewModels and states

**Files:** Modify `build.gradle` (`checkDomainPurity`), `CLAUDE.md`.

- [ ] **Step 1: Extend the task.** Files named `*ViewModel.kt` or `*State.kt` in `*/src/*Main/kotlin/**` and `*/src/main/java/**`, except the module `designsystem` (its `VivEmptyState` is a component), must not import `androidx.compose.`, `org.jetbrains.compose.` or `cat.xlagunas.resources.`. Message: `Compose or resource imports found in ViewModels or states:` followed by `path:line: import`. The domain rule stays as it is.
- [ ] **Step 2: Prove that it fails.** Add `import androidx.compose.runtime.Composable` to `LoginViewModel.kt` and run `./gradlew checkDomainPurity`. Expected: FAIL naming `LoginViewModel.kt`. Remove the import and run again. Expected: PASS. (Checked on 2026-12-24: no current file breaks the rule.)
- [ ] **Step 3: Commit.** `git commit -m "Check that ViewModels and states do not import Compose"`

`CallVideo` is not caught, because of its name. Phase 2 removes Compose from it.

### Task 3: Navigation of the Compose root

**Files:**
- Create: `shared/.../navigation/Route.kt`, `shared/.../navigation/ComposeNavigator.kt`, `shared/.../call/CallLauncher.kt`
- Modify: `core/.../message/AppMessage.kt`, `contact/.../ui/home/ContactsScreen.kt`, `resources/.../values{,-ca,-es}/contact_strings.xml`, `gradle/libs.versions.toml`
- Test: `shared/src/commonTest/.../navigation/ComposeNavigatorTest.kt`, `shared/src/commonTest/.../call/CallsUnavailableTest.kt`, `shared/src/iosTest/.../navigation/NavigationIosTest.kt`, `contact/src/androidHostTest/.../ContactsScreenTest.kt`

**Interfaces:**
- Produces:

```kotlin
@Serializable sealed interface Route {
    @Serializable data object Start : Route        // blank, until the first destination is known
    @Serializable data object Login : Route
    @Serializable data object Registration : Route
    @Serializable data object Notifications : Route
    @Serializable data object Contacts : Route
    @Serializable data object Profile : Route
}
sealed interface NavCommand {
    data class Root(val route: Route) : NavCommand   // fresh stack
    data class Push(val route: Route) : NavCommand
}
class ComposeNavigator(callLauncher: CallLauncher) : Navigator { val commands: Flow<NavCommand> }
fun NavController.execute(command: NavCommand)
fun NavController.goBack()
fun interface CallLauncher {
    fun start(contactId: Long, contactName: String, contactUsername: String, contactImageUrl: String?)
}
class CallsUnavailable(appMessages: AppMessages) : CallLauncher   // posts AppMessage.CallsUnavailable
```

- [ ] **Step 1: Add the libraries**: `org.jetbrains.androidx.navigation:navigation-compose:2.10.0` and `org.jetbrains.androidx.lifecycle:lifecycle-{viewmodel,runtime}-compose:2.11.0`.
- [ ] **Step 2: Write the failing navigator tests** (Turbine on `commands`):
  - `givenNobodyCollecting_whenNavigating_thenCommandsArriveLaterInOrder`: `navigateToLogin()`, `navigateToRegistration()`, then collect: `Root(Login)`, `Push(Registration)`.
  - `givenEachDestination_whenNavigating_thenRootsAndPushesMatchAndroid`: contacts, Log in and notifications are `Root`; profile and registration are `Push`.
  - `givenSocialRegistration_whenNavigating_thenNothingIsSent` (Google arrives in phase 4; it logs a warning).
  - `givenContact_whenStartCall_thenLauncherGetsIt`: id 7, "Jordi", "jordi", null.
  - `givenCallsUnavailable_whenStart_thenPostsTheMessage`: `appMessages.pending.value` is `AppMessage.CallsUnavailable`.
- [ ] **Step 3: Run** `./gradlew :shared:testAndroidHostTest`. Expected: does not compile.
- [ ] **Step 4: Implement.** `commands` comes from an unlimited `Channel`, so a ViewModel can navigate before the root is on screen. `Root` pops the whole graph inclusively; both use `launchSingleTop`.
- [ ] **Step 5: Write the failing stack tests** in `iosTest` with `runComposeUiTest` and a `NavHost` of texts:
  - `givenProfileOpen_whenRootLogin_thenNothingIsBehindIt`: `previousBackStackEntry` is null.
  - `givenProfileOpen_whenGoBackTwiceAtOnce_thenContactsStays`: the current destination is `Contacts`.
  - `givenContacts_whenProfilePushedTwice_thenOneBackReturnsToContacts`.
- [ ] **Step 6: Implement `goBack()`**: it pops only when `previousBackStackEntry` is not null.
- [ ] **Step 7: Show the message.** Add `AppMessage.CallsUnavailable` and the string `contacts_calls_unavailable`: en "Calls are not available on iPhone yet", ca "Les trucades encara no estan disponibles a l'iPhone", es "Las llamadas aún no están disponibles en iPhone". Test in `ContactsScreenTest`, like the `GoogleLinked` one: `givenCallsUnavailableMessage_whenShown_thenSnackbarSaysIt`.
- [ ] **Step 8: Run** the `shared` and `contact` tests on Android and on the simulator, and the Android checks. Expected: PASS.
- [ ] **Step 9: Commit.** `git commit -m "Add the navigation of the shared Compose root"`

### Task 4: Hosts and Compose root

**Files:**
- Create: `core/src/commonMain/.../notification/NotificationPermission.kt`; `designsystem/.../components/VivMessages.kt`; `user/src/commonMain/.../login/LoginHost.kt`, `register/RegisterHost.kt`, `profile/ProfileHost.kt`, `notifications/NotificationsHost.kt`; `contact/src/commonMain/.../ui/ContactsHost.kt`; `shared/.../ui/VivApp.kt`
- Modify: `user/.../profile/ProfileScreen.kt`, `contact/.../ui/ContactFragment.kt`
- Test: `user/src/iosTest/.../HostsIosTest.kt`, `shared/src/iosTest/.../ui/VivAppIosTest.kt`, `user/src/androidHostTest/.../ProfileScreenTest.kt`

**Interfaces:**
- Consumes: `Route`, `ComposeNavigator`, `execute`, `goBack` (Task 3); `MainViewModel` (Task 1).
- Produces:

```kotlin
class VivMessages(val hostState: SnackbarHostState, scope: CoroutineScope) {
    fun show(actionLabel: (suspend () -> String)? = null, onAction: () -> Unit = {}, text: suspend () -> String)
}
@Composable fun LoginHost(viewModel: LoginViewModel, messages: VivMessages)
@Composable fun RegisterHost(viewModel: RegisterViewModel, messages: VivMessages, onBack: () -> Unit)
@Composable fun ProfileHost(viewModel: ProfileViewModel, messages: VivMessages, permission: NotificationPermission, onBack: () -> Unit)
@Composable fun NotificationsHost(viewModel: NotificationsViewModel, permission: NotificationPermission)
@Composable fun ContactsHost(viewModel: ContactViewModel, addContactViewModel: AddContactViewModel)

/** What the root needs from the platform. */
interface NotificationPermission {      // in core, package cat.xlagunas.core.notification
    suspend fun refresh()
    suspend fun request()
    fun openSettings()
}
@Composable fun VivApp(navigator: ComposeNavigator, viewModelFactory: ViewModelProvider.Factory, permission: NotificationPermission)
```

- [ ] **Step 1: Let the profile hide Google.** Failing test in `ProfileScreenTest`: `givenNoGoogle_whenShown_thenLinkButtonIsAbsent` (no node with tag `profile_link_google`). Make `onLinkGoogle: (() -> Unit)? = null` and hide the button when null. `LoginScreen` and `RegisterScreen` already work this way with `onGoogle`. No baseline changes: the tests that show the button now pass a lambda.
- [ ] **Step 2: Write the failing host tests** with the real ViewModels of `UserCoreHarness`:
  - `givenWrongPassword_whenLoginFails_thenMessageShownOnce`
  - `givenRegistered_whenScreenCloses_thenMessageIsStillShown`: remove `RegisterHost` from the composition right after `Success`; "acme successfully registered, please log in" is displayed.
  - `givenLogoutFails_whenRetryTapped_thenLogsOutAgain`: the backend receives nothing, the push token provider fails once and is asked twice.
  - `givenAllowTappedTwice_whenRequestRuns_thenAskedOnce`
  - `givenNotificationsTurnedOff_whenAppComesBack_thenYouSaysSo`: with a fake permission, move the lifecycle to `STARTED` and back to `RESUMED`; `profile_notifications_off` appears.
- [ ] **Step 3: Implement the hosts** with the connection that the Fragments have today, minus Google (phase 4 adds it). Rules:
  - `VivMessages.show` runs in the root's scope and resolves its text there, so a message outlives its screen.
  - The host calls `on…Handled()` / `on…Shown()` right after `show`.
  - On every `ON_RESUME`, `ProfileHost` calls `permission.refresh()` and, when it returns, `refreshNotifications()`: iOS answers asynchronously.
  - `ContactsHost` is the body of `ContactFragment`, which now calls it. The other Fragments do not change.
- [ ] **Step 4: Write the failing root tests**, with fake HTTP and the hand-written graph of `MainCoreHarness`:
  - `givenLoggedOut_whenOpened_thenLogin`
  - `givenLoggedIn_whenOpened_thenContacts`
  - `givenLoggedInAndPermissionNeeded_whenNotNow_thenContacts`
  - `givenProfile_whenLogout_thenLoginWithNothingBehind`
  - `givenPermissionUnknown_whenOpened_thenRefreshedBeforeTheFirstScreen`: a `refresh()` that suspends keeps `Start` on screen.
- [ ] **Step 5: Implement `VivApp`**: `VivTheme`, one `NavHost` starting at `Route.Start`, one `SnackbarHost` over it (above the keyboard and the safe area), and the collection of `navigator.commands`.
  - `Start` shows the theme background and runs `permission.refresh()` and then `resolveStartDestination()`, once.
  - Each destination gets its ViewModels with `viewModel(factory = viewModelFactory)`, so they live as long as their entry.
  - Transitions: the library's defaults, which include the iOS back swipe.
- [ ] **Step 6: Run** the `designsystem`, `user`, `contact` and `shared` tests on both targets, and the Android checks. Expected: PASS, with no screenshot difference.
- [ ] **Step 7: Commit.** `git commit -m "Add the shared Compose root and its screen hosts"`

### Task 5: iOS graph

**Files:**
- Create: `shared/src/iosMain/.../di/IosAppGraph.kt`, `di/IosAppModule.kt`, `notification/IosNotificationAccess.kt`, `push/NoPushTokenSource.kt`, `VivIosApp.kt`
- Modify: `shared/build.gradle` (Darwin engine; framework `Shared`, `isStatic = true`)
- Test: `shared/src/iosTest/.../di/IosAppGraphTest.kt`, `notification/IosNotificationAccessTest.kt`, `push/IosLogoutTest.kt`

**Interfaces:**
- Consumes: `CommonModule`, `ViewModelModule` (Task 1), `CallsUnavailable` (Task 3), `VivApp`, `NotificationPermission` (Task 4).
- Produces, for Swift: `class VivIosApp(baseUrl: String, debug: Boolean) { fun viewController(): UIViewController }`.

- [ ] **Step 1: Write the failing notification tests.** The system centre needs an app bundle, so test the mapping, `fun accessFor(status: UNAuthorizationStatus): Access`, where `data class Access(val enabled: Boolean, val needsPermission: Boolean)`:

| Status | enabled | needsPermission |
|---|---|---|
| not determined | false | true |
| denied | false | false (iOS never asks twice) |
| authorized, provisional, ephemeral | true | false |

- [ ] **Step 2: Implement `IosNotificationAccess`**, which is both `NotificationAccess` and `NotificationPermission`. iOS only answers asynchronously, so it keeps the last `Access`, which `refresh()` and `request()` update. Before the first refresh: `Access(enabled = true, needsPermission = false)`. `request()` asks for alert, sound and badge. `openSettings()` opens `UIApplicationOpenNotificationSettingsURLString`.
- [ ] **Step 3: Write the failing test** `givenNoPushToken_whenLogout_thenSessionEnds`: `ProfileViewModel` with `PushTokenProviderImpl(settings, NoPushTokenSource())` navigates to Log in, and the token and user row are gone. Also `givenNoPushToken_whenLogin_thenContactsOpensAndNoTokenIsSent`.
- [ ] **Step 4: Implement `NoPushTokenSource`**: `getToken()` throws `IllegalStateException("No push token until phase 3")`, which `LoginCompletion` already tolerates; `deleteToken()` does nothing.
- [ ] **Step 5: Write the failing graph test** `givenGraph_whenEveryViewModelRequested_thenCreated`: create the graph with a `RecordingNavigator` and an in-memory driver, and create each class bound in `ViewModelModule` through its factory.
- [ ] **Step 6: Implement the graph.** `@DependencyGraph(AppScope::class)` with `CommonModule`, `ViewModelModule`, `UserModule`, `ContactModule`, `PushModule`, `IosAppModule`. The factory takes `Navigator`, `IosNotificationAccess`, `SqlDriver` and `@BaseUrl String`. `IosAppModule` provides:
  - `UserDefaultsKeyValueStore("cat.xlagunas.viv.preferences")` and the `CoroutineDispatchers`.
  - The Ktor client: `HttpClientFactory.ktorClient(Darwin.create(), baseUrl) { install(AuthHeaderPlugin(authDataStore)) }`.
  - `SocialSignOut { }`.
- [ ] **Step 7: Implement `VivIosApp`**: it configures logging, builds one graph with `iosSqlDriver("viv.db")` and one `ComposeNavigator`, and returns a `ComposeUIViewController` with `VivApp`. `AppMessages` must be the same instance in `CallsUnavailable` and in the graph: expose it from the graph and create the launcher lazily.
- [ ] **Step 8: Run** `./gradlew :shared:iosSimulatorArm64Test :shared:linkReleaseFrameworkIosArm64`. Expected: PASS and a framework in `shared/build/bin/iosArm64/releaseFramework/`.
- [ ] **Step 9: Commit.** `git commit -m "Add the iOS dependency graph"`

### Task 6: Xcode project

**Files:** Create `iosApp/iosApp.xcodeproj` (with a shared scheme `iosApp`), `iosApp/Config/{Debug,Release,E2E}.xcconfig`, `iosApp/iosApp/{iOSApp.swift,Info.plist,Info-local.plist,Assets.xcassets}`, `iosApp/README.md`. Modify `.gitignore`, `CLAUDE.md`.

**Interfaces:** Consumes `VivIosApp(baseUrl:debug:)` and `viewController()` from Task 5.

- [ ] **Step 1: Create the project** by hand with synchronized folders (`objectVersion = 77`), so adding a file never changes it and no generator is needed. Three configurations, each with its xcconfig: bundle id, `VIV_BASE_URL` (write `//` as `/$()/`, because xcconfig reads it as a comment), and `KOTLIN_FRAMEWORK_BUILD_TYPE` (`debug` for Debug and E2E, `release` for Release).
- [ ] **Step 2: Add the Kotlin build phase**, before "Compile Sources", with user script sandboxing off:

```sh
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"   # Xcode does not read the shell profile
cd "$SRCROOT/.." && ./gradlew :shared:embedAndSignAppleFrameworkForXcode
```

Link with `-framework Shared -lsqlite3`.
- [ ] **Step 3: Write the plists.** Both have `VivBaseUrl = $(VIV_BASE_URL)`, `CADisableMinimumFrameDurationOnPhone = true` (120 Hz; Compose also checks it at start), a launch screen with the background colour, and the localizations en, ca and es. Only `Info-local.plist` (Debug and E2E) adds `NSAllowsArbitraryLoads` and `NSLocalNetworkUsageDescription`.
- [ ] **Step 4: Write `iOSApp.swift`**: a SwiftUI `App` that creates one `VivIosApp` and shows its controller through `UIViewControllerRepresentable`, ignoring the safe area (Compose handles it and the keyboard). No other logic.
- [ ] **Step 5: Build** `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration E2E -sdk iphonesimulator -derivedDataPath iosApp/build build`. Expected: `BUILD SUCCEEDED`. Repeat with `Release`.
- [ ] **Step 6: Check the difference between plists**: `diff <(plutil -convert xml1 -o - iosApp/iosApp/Info.plist) <(plutil -convert xml1 -o - iosApp/iosApp/Info-local.plist)`. Expected: only the two keys of Step 3.
- [ ] **Step 7: Look at it** on the simulator against `:e2e-backend:run`, scenario `logged_in_contacts`: log in, open the Add contact sheet, call Jordi (the message appears), open You, swipe back, log out. Repeat in Catalan and in dark mode. Check that the keyboard never covers the focused field and that no Google button appears.
- [ ] **Step 8: Document** how to open, build and run it in `iosApp/README.md` and `CLAUDE.md`. Ignore `iosApp/build/` and `xcuserdata/`.
- [ ] **Step 9: Commit.** `git commit -m "Add the iOS app project"`

### Task 7: Maestro flows on iOS

**Files:** Create `e2e/subflows/enter_home.yaml`, `e2e/subflows/close_keyboard.yaml`, `e2e/flows/call_unavailable_ios.yaml`, `e2e/flows/notifications_allow_ios.yaml`. Modify the flows below, `.github/workflows/android.yml`, `e2e/README.md`.

- [ ] **Step 1: Tag the flows.** `ios`: smoke, login_success, login_wrong_credentials, register, logout, contacts_list_and_cache, friend_request_accept, friend_request_reject, friend_request_send, notifications_not_now, and the two new ones. The new ones also get `ios-only`. Android CI and the documented Android command add `--exclude-tags ios-only`; iOS runs `maestro test --include-tags ios e2e/`. Left out of iOS: `call_contact` (phase 2), `push_friend_request` (phase 3), `google_*` (phase 4), `notifications_allow` (Android's dialog).
- [ ] **Step 2: Run them as they are** on the simulator and note which fail. The known differences are in the next steps; fix others in a subflow, never by removing an assertion.
- [ ] **Step 3: `enter_home.yaml`** replaces the wait for `search` after a login: wait for `search|notifications_screen`; on iOS, if `notifications_screen` is visible, tap `notifications_not_now_button`; then wait for `search`. A clean iOS install always has the permission pending.
- [ ] **Step 4: `close_keyboard.yaml`** replaces `hideKeyboard`: on Android it runs `hideKeyboard`; on iOS it taps the non-interactive title of the screen if `hideKeyboard` does not work with Compose fields.
- [ ] **Step 5: Adapt the rest** with `when: platform`: the `e2e-push-token` assertion of `login_success` only on Android; in `friend_request_send`, close the sheet on iOS by swiping it down instead of `pressKey: back`; in `notifications_not_now`, launch without the `permissions` block on iOS if Maestro rejects it.
- [ ] **Step 6: New flows.** `call_unavailable_ios`: log in, tap `call_friend_button`, "Calls are not available on iPhone yet" is visible and `search` still is. `notifications_allow_ios`: tap `notifications_allow_button`, accept the system dialog, contacts opens, and You has no `profile_notifications_off`.
- [ ] **Step 7: Run both platforms**: iOS with `--include-tags ios` (12 flows) and Android with `--exclude-tags ios-only` (16 flows). Expected: all pass, twice in a row on iOS.
- [ ] **Step 8: Commit.** `git commit -m "Run the E2E flows on iOS"`

### Task 8: Fluidity on a real iPhone

Needs the owner's iPhone in developer mode and an Apple ID in Xcode (a free one is enough). Debug builds and the simulator do not count.

**Files:** Modify `e2e-backend/.../Scenarios.kt`, `E2eBackend.kt`, `Main.kt` and their tests. Create `docs/ios-fluidity.md`.

- [ ] **Step 1: Add the scenario `contacts_many`**: 200 accepted contacts, "Contact 001" to "Contact 200", each with its own picture URL, `/picture/<id>.png`, served by the backend after 200 ms. Test: `GET /contact/list` has 200 entries and `GET /picture/7.png` answers 200 with `image/png`.
- [ ] **Step 2: Let the phone reach it**: `E2E_BACKEND_HOST` (default `127.0.0.1`) sets the address to listen on and the host in the picture URLs. Use it only for this measurement, on a trusted Wi-Fi.
- [ ] **Step 3: Install a Release build** with the local server, without touching the project: `-configuration Release`, with `VIV_BASE_URL`, `INFOPLIST_FILE=iosApp/Info-local.plist`, `DEVELOPMENT_TEAM` and `PRODUCT_BUNDLE_IDENTIFIER=dev.xlagunas.viv.perf` in the command line. The separate id keeps `dev.xlagunas.viv` free for the paid account.
- [ ] **Step 4: Record with Instruments** (Animation Hitches and Hangs), three times each: contacts → You → back with the button; slow and fast back swipes; the first scroll of the 200 contacts while pictures load; opening the Add contact sheet with the keyboard; cold launch.
- [ ] **Step 5: Write `docs/ios-fluidity.md`**: phone, iOS version, commit, and per scenario the hitch time ratio (ms/s), the longest hang and whether the owner sees it stutter. Pass: under 5 ms/s, which is Apple's "good" level, no hang over 250 ms, and nothing visible to the owner.
- [ ] **Step 6: If something fails**, follow this order and measure again after each: `parallelRendering = false` if the trace shows the main thread waiting for the renderer; optimise what the trace names; then `UINavigationController` behind `Navigator`, which needs the owner's go-ahead and its own plan.
- [ ] **Step 7: Commit.** `git commit -m "Record the first fluidity measurements on iPhone"`

## Done when

- The 12 iOS flows and the 16 Android flows pass.
- The fluidity table passes on the owner's iPhone.
- `CLAUDE.md` describes `shared` and `iosApp`, and the phase 1 section of the spec is marked as done.
