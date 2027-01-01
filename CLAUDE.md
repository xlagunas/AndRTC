# CLAUDE.md

Viv is a WebRTC video-calling app for Android, with an iOS app in progress (`iosApp/`: no pushes yet): users register, manage a contact list and
call each other. It is a multi-module Kotlin project using Metro, coroutines and Flow, SQLDelight,
Ktor client (kotlinx.serialization) and Firebase (Cloud Messaging, Crashlytics, Performance).

## Modules

| Module | Purpose |
|---|---|
| `app` | Application module. Defines the `ENDPOINT` and `WEBSOCKET_URL` build config per flavor. Owns the single application graph (`ApplicationComponent`), `VivApplication`, `MainActivity`, `AndroidNavigator`, push handling. |
| `core` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`). Shared foundations: `Result`, `CoroutineDispatchers`, `Navigator` interface, `HomeEntry` (where a logged-in user lands: contacts, or first the notifications page when the permission is missing and the page was not answered since the last login; use it instead of `navigateToContacts()` when entering the app), the `NotificationAccess` interface (implemented in `app`), ViewModel factory/keys, SQLDelight database (`.sq` schema, generated `VivDatabase` in `cat.xlagunas.core.persistence.sql`, hand-written DAOs and entities in `cat.xlagunas.core.persistence.db`), `AuthDataStore`, `MessageProcessor`, the platform-free `KeyValueStore` interface and its Android `SharedPreferencesKeyValueStore` (provided in `app` over the `"preferences"` SharedPreferences file; same keys and types as earlier versions, so no migration) and its iOS `UserDefaultsKeyValueStore`. Fragment/Activity extensions, `ViewModelFactory`, notifications and the Android resources live in `androidMain`. |
| `user` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`). Login, registration, profile and authentication (token storage, `AuthHeaderPlugin`). Login, Register, "Choose your username" (`SocialRegisterScreen`), You (profile) and the page that asks for notifications (`NotificationsScreen`) are Compose Multiplatform screens built on `designsystem`; only the Fragments that host them (and show their snackbars) are in `androidMain`. Their Roborazzi baselines live in `user/src/androidHostTest/screenshots/`. Google sign-in is shared (`social/`): `SocialLoginViewModel` ("Continue with Google" on Log in and Register), `SocialRegisterViewModel` (the username screen) and linking an existing account while logging in (`PendingSocialLogin`, kept in memory only). The platform side is the `SocialSignIn` interface (`CredentialManagerSignIn` in `androidMain`; on iOS `NativeSocialSignIn` in `shared`, over the Swift `GoogleAccounts`). `LoginCompletion` is what follows every successful login, and it enters the app with `HomeEntry`. You also has "Link Google account" (`ProfileViewModel`), and logging out signs out of Google (`SocialSignOut`). |
| `contact` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`). Contact list and friend requests (remote + local data sources, cache). The contacts home (`ContactsScreen`) and the Add contact sheet (`AddContactSheet`) are Compose Multiplatform screens built on `designsystem`, hosted on Android by `ContactFragment` (the only code in `androidMain`), with `ContactViewModel` (home) and `AddContactViewModel` (sheet); their Roborazzi baselines live in `contact/src/androidHostTest/screenshots/`. |
| `call` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`; no screens). Call creation API (`CallRepository`, `PUT /call/`), the STUN/TURN servers of a call with their temporary credentials (`IceServerRepository`, `GET /call/ice-servers`) and incoming-call push: `CallMessageProcessor` (common) reads the push, looks up the caller by `params.senderId` in the local `friend` table and hands the call to an `IncomingCallNotifier`. `AndroidIncomingCallNotifier` (`androidMain`) builds the notification: caller name and avatar, Answer and Decline actions. |
| `conference` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`) with the WebRTC conference screen. The domain, `ConferenceViewModel`, the screens and the negotiation with each peer (`ConferenceRepositoryImp`: order of offers and answers, queued ICE candidates) are common; it drives WebRTC through the `PeerEngine` interface (one `WebRtcPeerEngine` for each platform: in `androidMain` and, in Swift, in `iosApp`; `FakePeerEngine` in tests). On Android, WebRTC, Socket.IO, the graph and `ConferenceActivity` (entry and permissions) are in `androidMain`. On iOS, `iosMain` has `IosCall` (one call: its graph `IosConferenceGraph`, its permissions and its view controller) and `NativeCalls` (what Swift provides). Connected calls are only tested automatically on iOS (`iosAppTests`, only its engine): try a real one when changing `PeerEngine` or the negotiation. `CallVideo` is a plain handle without Compose, drawn by `CallVideoView` (`expect`/`actual`: `WebRtcCallVideo` on Android, `IosCallVideo` on iOS). It declares what it needs from the app in `ConferenceDependencies`, which `ApplicationComponent` implements and its own `ConferenceComponent` graph includes; the signaling URL comes in `ConferenceSettings`. The call screen (`CallScreen`) is Compose on `designsystem`, always dark, hosted by `ConferenceActivity`; its Roborazzi baselines (`conference/src/androidHostTest/screenshots/`) cover ringing, in call, no answer, controls hidden, mic+camera off, failed and three-party. Its permissions screen (`PermissionsScreen`) is Compose on `designsystem`, also hosted by `ConferenceActivity`; only its permission logic and that screen's baselines are tested. In-app entries (contact call button, notification Answer) go through the non-exported `InAppConferenceEntry` activity-alias (`ConferenceEntry` in `core`), the only entry whose contact extras are honoured; the exported room link first asks "Join call?" (`JoinCallScreen`, dark baseline), and nothing starts until Join. The activity is `singleTop`, so a second call intent while one is on screen is dropped. |
| `designsystem` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`; all code in `commonMain`). Viv design system in Compose Multiplatform (`cat.xlagunas.designsystem`): theme, brand and platform pieces, which use Material 3 on both platforms for now. `Modifier.exposeTestTags()` makes the test tags of a screen visible to Maestro. Android keeps the androidx Compose versions of the BOM. Its Roborazzi baselines and Compose UI tests are in `designsystem/src/androidHostTest` (`screenshots/`). |
| `resources` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`) with the user-facing strings as Compose Multiplatform resources (`cat.xlagunas.resources.Res`): one `<feature>_strings.xml` per feature in `src/commonMain/composeResources/values`, `values-ca` and `values-es`. Also the Google logo of `VivGoogleButton` (`drawable/google_g.png`), taken from Google's official sign-in button images: do not redraw it. |
| `shared` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`) with what both apps need to start: `MainViewModel` (start destination), `configureLogging`, `ViewModelModule` and `CommonModule` (the providers both graphs share; each graph adds its own `SqlDriver`, `KeyValueStore`, `CoroutineDispatchers`, `HttpClient`, `Navigator` and `NotificationAccess`). Also what only iOS uses: every screen behind one composable (`VivScreen`, one per `Route`), `CommandNavigator` (a `Navigator` that turns each call into a `NavCommand`), `IosCallLauncher` (shows one call at a time over the whole app), `NativeGoogle` (what Swift provides of Google sign-in; null hides its buttons) and, in `iosMain`, `NativeNavigation` (the `UINavigationController` that runs those commands and closes the screens that leave), `ComposeScreens` (one Compose controller per screen, each with its own ViewModels), its graph (`IosAppGraph`) and the entry point `VivIosApp`; it is linked as the framework `Shared`, which exports `call`, `conference` and `signaling` to Swift. Its packages are `cat.xlagunas.viv.*`, like in `app`. |
| `iosApp` | The Xcode project of the iOS app (not a Gradle module): a SwiftUI shell that shows `VivIosApp` from `shared`, the Swift side of the calls (`iosApp/Calls`: WebRTC and Socket.IO, from Swift packages), Google sign-in (`iosApp/Google`; the E2E configuration compiles a fake one) and its XCTest target (`iosAppTests`), with the configurations Debug, E2E and Release. See `iosApp/README.md`. |
| `push` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`). Push token registration and routing of incoming push payloads (a `Map`, no Firebase types) to `MessageProcessor`s. Firebase is only in `androidMain` (`FirebasePushTokenSource`), behind the `PushTokenSource` interface. The token is sent on login and through `PushTokenPresenter.onNewToken`: on rotation on Android, on every launch on iOS (Apple's guidance; the iOS app must call it). |
| `signaling` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`; all code in `commonMain`, tests in `commonTest`). Signaling protocol used by the conference (`Signaling`, implemented by `RoomSignaling`: rooms, offers, answers, ICE candidates). It has no Android or Socket.IO dependency: it talks to the server through the `SignalingConnection` interface, implemented by a `SocketIOConnection` for each platform: the Android one (Java Socket.IO client) lives in `conference`, the iOS one (Swift client) in `iosApp`. The connection lives as long as the call (`ConferenceViewModel`), not the screen. |
| `test-utils` | **Kotlin Multiplatform** module (Android, `iosArm64`, `iosSimulatorArm64`) with shared test code (no instrumentation tests remain): `CoreTestRule`, `recordStates`, `RecordingNavigator`, `FakeBackend`, `InMemoryKeyValueStore` (and `KeyValueStoreContract`, which every `KeyValueStore` implementation must pass), JSON fixtures and `jdbcInMemoryDriver()` (SQLDelight JDBC in-memory driver, foreign keys on; Android only: common tests use `inMemoryDriver()`). `CoreTestRule` and `LogRecorder` are JUnit rules on the JVM and offer `wrap { }` in `commonTest`. Re-exports `test-utils-jvm`. |
| `test-utils-jvm` | **Kotlin Multiplatform** module (JVM, `iosArm64`, `iosSimulatorArm64`; the name predates iOS) with shared test code (`StateRecorder`, `FakeBackend` on Ktor `MockEngine`, `RouteTable`, fixtures), re-exported by `test-utils`. JSON fixtures live in `src/commonMain/fixtures` and are compiled in by `generateFixtures`; read them with `fixture(path)`. `FakeBackend` is a JUnit rule on the JVM; `commonTest` has no rules, so tests there call `backend.wrap { }`. |
| `e2e-backend` | JVM fake backend, a Ktor server (CIO) (built on `test-utils-jvm` routing (`RouteTable`) and fixtures) that the Maestro E2E flows talk to. |

Feature modules follow `ui/` → `domain/` → `data/` packages (`domain` holds interfaces and
models, `data` holds DTOs, converters, APIs and repository implementations). Older modules
(`call`, `push`) are flat.

## Build and test

Product flavors: `development` (points to a LAN backend), `production` and the debug-only `e2e`
(wired to `e2e-backend`).
Build types: `debug` and `release`. Use the `developmentDebug` variant for local work.
The `test` tasks of pure-JVM modules and `testAndroidHostTest` (or `jvmTest`) of KMP modules are aliased as `testDevelopmentDebugUnitTest`, so the
commands below also cover them.

The `e2e` flavor is debug-only, lives in `app/src/e2e/` and never ships. A per-flavor
`VariantModule` (`app/src/standard/java` vs `app/src/e2e/java`) provides `@BaseUrl` and
`PushTokenProvider`, so the e2e build talks to `e2e-backend` without Firebase. Details in
`e2e/README.md`.

```bash
./gradlew assembleDevelopmentDebug               # build the app
./gradlew testDevelopmentDebugUnitTest           # all unit tests (what CI runs)
./gradlew :user:testDevelopmentDebugUnitTest     # one module
./gradlew :user:testDevelopmentDebugUnitTest --tests 'cat.xlagunas.user.login.LoginViewModelTest'
./gradlew spotlessApply                          # format (ktlint); CI runs spotlessCheck
./gradlew :koverHtmlReportCoverage :koverXmlReportCoverage  # merged coverage report (Kover)
python3 -m unittest discover -s .github/scripts -p 'test_*.py'  # tests of the CI coverage summary script
./gradlew :app:assembleE2eDebug                  # build the E2E APK
./gradlew :e2e-backend:run                       # start the fake backend (127.0.0.1:8484)
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration E2E -sdk iphonesimulator -derivedDataPath iosApp/build build  # build the iOS app for the simulator (needs Xcode)
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'id=<simulator UDID>' -derivedDataPath iosApp/build  # the Swift tests, calls included (needs Xcode)
maestro test --exclude-tags ios-only e2e/        # run the Maestro flows (emulator + backend up)
maestro --device <simulator UDID> test --include-tags ios e2e/  # the flows that also run on iOS
./gradlew :app:checkE2eIsolation :app:testE2eDebugUnitTest  # E2E code stays out of shipping variants
./gradlew :designsystem:recordRoborazziAndroidHostTest  # re-record the designsystem screenshot baselines (plain tests verify them)
./gradlew :user:recordRoborazziAndroidHostTest  # re-record the user screen (Login, Register, You, notifications) screenshot baselines (plain tests verify them)
./gradlew :contact:recordRoborazziAndroidHostTest  # re-record the contact screen (home, Add contact sheet) screenshot baselines (plain tests verify them)
./gradlew :conference:recordRoborazziAndroidHostTest  # re-record the call and permissions screen screenshot baselines (plain tests verify them)
./gradlew checkDomainPurity                      # domain packages import no platform types; ViewModels and states no Compose
./gradlew :signaling:iosSimulatorArm64Test :resources:iosSimulatorArm64Test :test-utils-jvm:iosSimulatorArm64Test :test-utils:iosSimulatorArm64Test :core:iosSimulatorArm64Test :push:iosSimulatorArm64Test :call:iosSimulatorArm64Test :designsystem:iosSimulatorArm64Test :user:iosSimulatorArm64Test :contact:iosSimulatorArm64Test :conference:iosSimulatorArm64Test :shared:iosSimulatorArm64Test  # shared modules on an iOS simulator (needs Xcode and an iOS runtime)
```

Before declaring work done, run `spotlessApply`, then `assembleDevelopmentDebug`,
`testDevelopmentDebugUnitTest`, `checkDomainPurity` and `:app:checkE2eIsolation :app:testE2eDebugUnitTest` (the
latter because `assembleDevelopmentDebug` does not compile `src/e2e`). All must pass.

Coverage: Kover is applied from the root `build.gradle` to the modules in its
`coverageModules` list (`test-utils`, `test-utils-jvm` and `e2e-backend` are test infrastructure and not covered; `resources` only has generated code), using the `developmentDebug` variant
(`android` for the KMP modules, listed in `multiplatformModules`; iOS runs are not measured).
The merged report lands in `build/reports/kover/htmlCoverage/index.html` and
`build/reports/kover/reportCoverage.xml`; each module also gets
`<module>/build/reports/kover/reportCoverage.xml`. Generated code (Metro, SQLDelight's `cat.xlagunas.core.persistence.sql` package,
`R`/`BuildConfig`, view binding) is excluded. Use the leading colon to run only the
merged report (`:koverXmlReportCoverage`); without it Gradle also runs every module's own
`koverXmlReportCoverage` task. A new production module must be added to
`coverageModules` and, in `.github/workflows/android.yml`, to the `--module` list of the
"Write coverage summary" step and to the per-module `koverXmlReportCoverage` tasks of the
"Generate coverage report" step.

Requirements and caveats:
- `app/google-services.json` is gitignored (public repository) but required to build:
  - CI writes it from the `GOOGLE_SERVICES` secret. PRs that don't get the secret (forks,
    Dependabot) build with `.github/ci/google-services.placeholder.json`; pushes and manual
    runs still fail without it.
  - Locally, keep a copy outside the repository and point the `viv.googleServicesJson`
    Gradle property to it in `~/.gradle/gradle.properties`:
    `viv.googleServicesJson=/Users/<you>/.config/andrtc/google-services.json`.
    `app/build.gradle` copies it into `app/` whenever it differs, so fresh clones and git
    worktrees build without extra steps. Edit the external copy, not `app/google-services.json`.
- The Android SDK is found through `ANDROID_HOME` (or `sdk.dir` in the gitignored
  `local.properties`). Export `ANDROID_HOME` so worktrees, which have no `local.properties`,
  find it too.
- Versioning reads `git describe --tags` and the commit count, so the checkout needs tags
  and full history.
- **Do not run `assembleRelease` / `bundleRelease` locally**: release signing needs the
  `PROD_KEYSTORE_PASSWORD`, `PROD_KEY_ALIAS` and `PROD_KEY_PASSWORD` env vars, which only
  exist in CI. To check R8 rules locally, run `./gradlew :app:minifyProductionReleaseWithR8`.
- `testReleaseUnitTest` is disabled in `app`.

## Architecture

**Dependency injection (Metro).** There is one application graph, the `ApplicationComponent`
interface in `app` (`cat.xlagunas.viv.di`), annotated `@DependencyGraph(AppScope::class, …)` and
created with `createGraphFactory<ApplicationComponent.Factory>()`. Feature modules expose
`@BindingContainer`s (`UserModule`, `ContactModule`, `PushModule`, …) that are listed explicitly
in the graph's `bindingContainers` (no `@ContributesTo` or other contribution annotations, and no
Dagger interop). Application singletons are `@SingleIn(AppScope::class)`. `CallRepository` is provided by
`ApplicationComponent` through `CallDataModule`, and `ConferenceComponent` (a second graph, scoped
with `@Feature`) takes `ConferenceDependencies`, the interface `ApplicationComponent` implements, as
an `@Includes` factory parameter (so it gets `CallRepository` from its accessor). A graph can only use what an included graph exposes as an
accessor. Where a provider is needed, inject `() -> T`. Metro is a compiler plugin
(`apply plugin: 'dev.zacsweers.metro'`), applied to every module that has injected classes,
binding containers or graphs; `domain` packages never import it. It is tied to the Kotlin compiler,
so a Kotlin upgrade needs a Metro release compatible with it.

**ViewModels.** ViewModels extend `ViewModel` and launch work in
`viewModelScope` (e.g. `ContactViewModel`, `LoginViewModel`). ViewModels get constructor-injected with `@Inject` (on the class), and are
bound in `ViewModelModule` (in `shared`) with `@Binds @IntoMap @ViewModelKey(...)`.
Fragments obtain them with the `Fragment.viewModel(Foo::class.java)` extension from
`core/common`. A new ViewModel is not usable until it is bound in `ViewModelModule`.

**State.** ViewModels expose a read-only `StateFlow` of a sealed state type (e.g. `LoginState` with
`LoginState.Idle` / `LoginState.Loading`). Actions set `Loading` synchronously before launching
their coroutine. A result that triggers a one-off UI effect (snackbar, navigation, permission prompt)
goes back to `Idle` through a ViewModel method the screen calls once it handled it
(`on…Handled()` / `on…Shown()`). Screens collect with `repeatOnLifecycle(Lifecycle.State.STARTED)`
(on `viewLifecycleOwner` in Fragments). Errors are logged with Kermit (`Logger.withTag(...)`; configured in `app` by `configureLogging`) and mapped to a user-facing state; never let a coroutine
failure go unhandled. Show transient messages with `Fragment.displayMessage(...)` (Snackbar) in Fragment (View) screens; Compose screens use a Compose `SnackbarHost` instead (e.g. the contacts home and the Add contact sheet, whose snackbar renders inside the sheet's own window).

**Async.** Coroutines and Flow are the standard. Inject `CoroutineDispatchers`
(`io`, `main`, `default`) from `core` instead of using `Dispatchers.*` directly, so tests can
swap them.

**Navigation.** Use the `Navigator` interface from `core`; `AndroidNavigator` in `app`
implements it, and `CommandNavigator` in `shared` does on iOS. Feature modules never reference each other's
screens directly. A new iOS screen is a `Route` plus its branch in `VivScreen`. Do not add Compose back handlers
to the shared screens: on iOS they turn on a back swipe of Compose, which fights with the one of UIKit.

**Push messages.** Incoming FCM messages are routed by `PushMessageHandler` to
`MessageProcessor` implementations registered in `PushMessageProcessorsModule`.

**Strings.** User-facing text goes in `resources`, in English, Catalan and Spanish; read it with `stringResource(Res.string.…)` in Compose or the suspending `getString(Res.string.…)` elsewhere (`org.jetbrains.compose.resources`). Use positional arguments (`%1$s`; `%s` is not replaced) and do not escape quotes. ViewModels and states expose typed values, never text or resources. Only text the Android system reads stays in `res/values*`: the app names and `title_conference` (manifests, in `core`) and the notification channel name (in `app`).

**Domain purity.** `domain` packages are platform-free (no `org.webrtc`, `android*`, `java*`/`javax*` or Metro imports); map platform types in `data`. ViewModels and states (`*ViewModel.kt`, `*State.kt`) import neither Compose nor resources, so a platform's UI can be replaced. Both are enforced by `checkDomainPurity`. Common code that needs a lock uses `kotlinx.atomicfu.locks` (`@Synchronized` does not exist on iOS).

**Persistence.** SQLDelight lives in `core`: tables and queries are in `core/src/commonMain/sqldelight/cat/xlagunas/core/persistence/sql/*.sq` and generate `VivDatabase` in `cat.xlagunas.core.persistence.sql`. Callers use the hand-written `UserDao` / `FriendDao` (`cat.xlagunas.core.persistence.db`); every DAO function is `suspend` or returns `Flow`, on the injected `CoroutineDispatchers`. `createVivDatabase(driver)` is common; `androidSqlDriver(context, name)` (`androidMain`) and `iosSqlDriver(name)` (`iosMain`) turn foreign keys on (`name = null` gives an in-memory database). The schema of every version is exported to `core/src/commonMain/sqldelight/databases/<version>.db` (`./gradlew :core:generateCommonMainVivDatabaseSchema`) and must be committed; `verifyMigrations` checks it (`./gradlew :core:verifySqlDelightMigration`; run the two tasks as separate invocations, one combined invocation fails). Changing the schema needs a migration file `core/src/commonMain/sqldelight/migrations/<from-version>.sqm` plus the newly exported `.db`; do not use destructive migrations (never drop and recreate tables to lose data).

## Testing strategy (applies to every PR)

The tests are the safety net for the Kotlin Multiplatform refactor, so they must survive
it. Full design: `docs/superpowers/specs/2026-11-26-testing-strategy-design.md`.
Every PR that adds or changes behaviour follows these rules:

- **Layer 1 — core integration tests (JVM, the default).** Drive a ViewModel (or a push
  `MessageProcessor`) with the *real* core underneath: repositories, data sources,
  converters, `AuthHeaderPlugin`, the SQLDelight database in memory (`jdbcInMemoryDriver()` from `test-utils`, plain JVM; the push harness keeps `androidSqlDriver(context, null)` under Robolectric), and the Ktor client built
  with `HttpClientFactory.ktorClient(backend.engine, backend.url)`. Fake only the edges: HTTP with `FakeBackend`, `Navigator` with
  `RecordingNavigator`, and Firebase, time and notifications with hand-written fakes.
  Build the graph by hand in a small harness, not with Metro.
- **Assert only observable behaviour:** the sequence of states (Turbine `test { }`), the
  recorded navigation, the HTTP requests the backend received, and persisted data when
  that is the behaviour. Cover success, 401/403, other 4xx, 5xx, disconnect and malformed
  body for each action that hits the network. Use only `FakeResponse` / `ReceivedRequest`
  from `FakeBackend`; never import HTTP engine types (MockEngine, OkHttp) in tests.
- **Write tests that can move to `commonTest`:** AssertK for assertions, Turbine
  inside `runTest` for `Flow`/`StateFlow` (ViewModel state included); `recordStates` remains
  only for `Flow`.
- **Never mock** repositories, data sources or converters in new tests. Prefer fakes in
  `test-utils`. No mocking library is on the classpath; if a mock is unavoidable, add Mokkery
  (it supports Kotlin/Native), never Mockito or MockK.
- **No new test code tied to an HTTP engine or Metro** beyond the graph tests in `app` and the adapters in
  `test-utils` (`CoreTestRule`, `recordStates`), so tests move to `commonTest` mechanically.
- **Layer 2 — pure unit tests** only for logic with no collaborators (converters,
  mappers, decisions such as `PermissionsOutcome`).
- **Layer 3 — E2E (Maestro flows in `e2e/`):** the real app in the `e2e` variant against
  `e2e-backend`, so the same flows can later run on iOS. Add or update a flow when a PR
  changes a critical journey (register, login, contacts, friend requests, call, push).
- **Layer 3b — screenshots (Roborazzi, JVM), from the Compose migration on:** its first
  PR (step 0) records baselines of the View screens; after that, a PR that changes a
  screen updates its baselines on purpose and attaches the diff.
- **Bugs found by tests:** fix small, clear bugs in the same PR, in their own commit, with
  the test asserting the correct behaviour. For large problems or missing features, open
  an issue and pin today's behaviour with `// Pins current behaviour, see #NNN`.
- **Waiting:** no `Thread.sleep`; use the bounded `await...` helpers.
- **PR description:** list the behaviours covered (and the inventory items they tick
  from the spec), bugs fixed or pinned, and the coverage change from the Kover comment.

## Testing conventions

- Tests run on JUnit 4. Kotlin Multiplatform modules use the `kotlin.test` annotations (`Test`,
  `BeforeTest`, `AfterTest`); `app` stays on `org.junit`. `@Rule` and `@RunWith`
  have no `kotlin.test` equivalent and stay on `org.junit`. AssertK `assertThat` for assertions.
- In Kotlin Multiplatform modules, core and unit tests go in `commonTest` (with `inMemoryDriver()`
  from `test-utils`), so they run on the JVM and on iOS; wrap them with `rule.wrap { }` and
  `backend.wrap { }`. Tests that need Robolectric (Android classes, Compose and screenshot tests)
  go in `androidHostTest`. In `app`, use Robolectric only for tests that need
  Android classes or the Android SQLite driver.
- Use `CoreTestRule` from `test-utils` (`testImplementation project(':test-utils')`): it sets
  `Dispatchers.Main`, `CoroutineDispatchers` on the test dispatcher, and a `testScope`
  for `@ApplicationScope`, which it cancels after each test (pass or fail). Use Turbine
  (`libs.turbine`) for `Flow`/`StateFlow`, including ViewModel `StateFlow` state, and `recordStates(...)` for `Flow` only.
  `StateRecorder` is `AutoCloseable`: `close()` detaches it from its source, so close the
  recorders you create (the core harnesses do it in their own `close()`).
- Never assert "nothing happened" right after an action: wait for the work to finish first
  (`FakeBackend.awaitIdle()` or the harness helpers such as `awaitHttpIdle()` in
  `UserCoreHarness`, before asserting no navigation).
- Test names follow `givenX_whenY_thenZ`.
- Kotlin classes are final. Do not add `open` only for a test: put an interface at the edge and
  write a fake.
- Every test must assert something; no empty or assertion-less tests (issue #89).
- UI journeys are covered by the Maestro flows in `e2e/`. No Espresso tests remain (no
  mock-ViewModel UI tests); new UI coverage goes in Maestro flows.

## Code style

- Formatting is enforced by Spotless with ktlint (`./gradlew spotlessApply`). CI fails on
  `spotlessCheck`.
- Use view binding (`_binding` / `binding` pattern, cleared in `onDestroyView`); data
  binding is disabled in `app`.
- Keep code, comments, identifiers and commit messages in English.

## Git and CI workflow

- The default branch is `main`. Never commit directly to it: create a branch
  (`feature/…`, `fix/…`, `chore/…`, `docs/…`) and open a PR against `main`.
- The Kotlin Multiplatform migration (#185) lives in the long-term branch `kmp-migration` until it is
  complete and working; only then is it merged into `main`. Its PRs, one per module, target
  `kmp-migration` (or the previous PR of the stack) and are merged with merge commits, not squashed.
  Merge `main` into it often.
- Commit messages are short imperative sentences (`Add ViewModel unit tests and fix their
  error handling`). Reference the GitHub issue in the PR body (`Closes #82`).
- CI (`.github/workflows/android.yml`) runs `spotlessCheck`, `assembleDevelopmentDebug` and
  `testDevelopmentDebugUnitTest` on every PR, whatever its base branch; the `unit-tests` job also runs
  `:app:checkE2eIsolation` and `:app:testE2eDebugUnitTest`. GitHub Actions is the only CI.
- iOS CI (`.github/workflows/ios.yml`, macOS runner) compiles the KMP modules for iOS, runs their `commonTest`
  and `iosTest` suites on a simulator, builds the Xcode project and runs its tests. It runs on PRs that can affect iOS (its `paths` list),
  after a merge to `main` or `kmp-migration`, or by hand. It is not a required check: when GitHub has no free macOS runner the job is
  cancelled after 15 minutes. It does not run the Maestro flows on iOS: run them, and the `iosSimulatorArm64Test` tasks,
  on a Mac before opening a PR that touches a KMP module or `iosApp`. Add every newly converted module to that
  workflow's Gradle command and `paths` list.
- The `e2e` job (`E2E (Maestro)`) builds the e2e APK and `e2e-backend`, boots an emulator and
  runs the Maestro flows in `e2e/`; it uploads the `maestro-report` artifact. It is not a
  required check.
- Coverage in CI: the `unit-tests` job writes a coverage table (total and per module) to the
  job summary and uploads a `coverage-report` artifact (HTML, XML, summary) on successful
  runs. A separate `coverage-comment` job (only `pull-requests: write`, no checkout)
  creates or updates one PR comment marked `<!-- kover-coverage -->`, only for PRs from
  branches of this repository (fork PRs get no comment). The table is built by
  `.github/scripts/coverage_summary.py`.
- No minimum coverage is enforced yet; a changed-code gate is a possible follow-up. Do not
  add Kover `verify` rules without an issue.

## Gotchas

- OkHttp is a direct dependency only of `app` (Ktor engine, logging, Chucker) and the `androidMain` of `conference`
  (Socket.IO `IO.Options`); common code must not use it.
- iOS: Kotlin cannot free a cycle that goes through Swift or UIKit. A lambda given to a Compose controller or to a Swift
  object must not capture who holds that controller or object (`IosCall`, `IosCallLauncher`), and nothing may use
  `Dispatchers.IO`, whose idle threads keep what they last ran (inject `CoroutineDispatchers`). `CallMemoryTests` (`iosAppTests`) checks that a finished call is freed.
- `android.nonTransitiveRClass=false`: modules rely on transitive `R` classes. Do not
  flip it without refactoring the `R` imports.
- `app/build.gradle` excludes `com.google.protobuf:protobuf-lite` everywhere to avoid a
  Firebase Performance crash seen in past instrumentation tests (none remain). Keep that exclusion.
- The `development` flavor `ENDPOINT` is a LAN IP (`app/build.gradle`); it is not reachable
  from CI or emulators outside that network.
- Dependency and plugin versions live only in the version catalog `gradle/libs.versions.toml`.
  Reference them as `libs.…` in `build.gradle` files; never hardcode a version in a module.
