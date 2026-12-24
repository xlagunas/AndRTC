# Notification Permission Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Explain and request the notification permission before contacts, and show in "You" when notifications are off.

**Architecture:** `core` decides, behind a `NotificationAccess` interface, whether contacts or the notifications page opens (`HomeEntry`). The page and its ViewModel are shared code in `user`. `app` implements `NotificationAccess` for Android and hosts navigation.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, Metro, Roborazzi, Maestro.

**Spec:** `docs/superpowers/specs/2026-12-24-google-login-and-notifications-design.md`, Part 1. Part 2 (Google) gets its own plan and PR.

## Global Constraints

- Branch `feature/notification-permission`, from `kmp-migration`; the PR targets `kmp-migration`.
- Shared code goes in `commonMain`, with no Android imports. Permission request, settings intent and Fragment are Android-only.
- Below Android 13 (API 33) the page is never shown. `minSdk` is 24.
- Copy goes in `resources` in English, Catalan and Spanish; ViewModels never expose text.
- Tests: `givenX_whenY_thenZ`, AssertK, Turbine, no mocks, no `Thread.sleep`.
- The camera and microphone screen does not change.

## Review Focus

1. The page is on screen and the app is killed before an answer: it is shown again at the next start (Task 1).
2. Two quick taps, or an answer arriving twice: contacts opens once (Task 2).
3. Only the calls channel is turned off in the system settings: "You" still says notifications are off (Task 3).
4. The person returns from the system settings with notifications on: the row disappears without reopening "You" (Task 4).
5. Log out and log in again without the permission: the page is shown again (Task 2).

---

### Task 1: Decide where to land

**Files:**
- Create: `core/src/commonMain/kotlin/cat/xlagunas/core/notification/NotificationAccess.kt`
- Create: `core/src/commonMain/kotlin/cat/xlagunas/core/navigation/HomeEntry.kt`
- Modify: `core/src/commonMain/kotlin/cat/xlagunas/core/navigation/Navigator.kt`
- Modify: `test-utils/src/commonMain/kotlin/cat/xlagunas/test/utils/RecordingNavigator.kt`
- Create: `test-utils/src/commonMain/kotlin/cat/xlagunas/test/utils/FakeNotificationAccess.kt`
- Modify: `app/src/main/java/cat/xlagunas/viv/AndroidNavigator.kt`
- Test: `core/src/commonTest/kotlin/cat/xlagunas/core/navigation/HomeEntryTest.kt`

**Interfaces (produces):**

```kotlin
interface NotificationAccess {
    /** Whether incoming calls can be shown right now. */
    fun areEnabled(): Boolean

    /** Whether the system has a runtime permission for notifications that is not granted yet. */
    fun needsPermission(): Boolean
}

@Inject
class HomeEntry(navigator: Navigator, access: NotificationAccess, settings: KeyValueStore) {
    /** Opens the notifications page if it is still due, otherwise contacts. */
    fun open()

    /** The person answered the page: it is not due again until the next login. Opens contacts. */
    fun onNotificationsAnswered()
}

// Navigator gains
fun navigateToNotifications()

// test-utils
class FakeNotificationAccess(var enabled: Boolean = true, var permissionNeeded: Boolean = false) : NotificationAccess
// NavigationCall gains: data object ToNotifications
```

The answer is stored as the boolean `notifications_page_answered` in `KeyValueStore`. Logging out already clears that store, which is what makes the page due again.

- [ ] **Step 1: Write the failing tests**

```kotlin
class HomeEntryTest {
    private val navigator = RecordingNavigator()
    private val access = FakeNotificationAccess()
    private val settings = InMemoryKeyValueStore()

    private fun homeEntry() = HomeEntry(navigator, access, settings)

    @Test
    fun givenPermissionNotNeeded_whenOpened_thenContacts() {
        homeEntry().open()
        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToContacts)
    }

    @Test
    fun givenPermissionNeeded_whenOpened_thenNotifications() {
        access.permissionNeeded = true
        homeEntry().open()
        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToNotifications)
    }

    @Test
    fun givenPageAnswered_whenOpenedAgain_thenContacts() {
        access.permissionNeeded = true
        homeEntry().onNotificationsAnswered()
        homeEntry().open()
        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToContacts, NavigationCall.ToContacts)
    }

    @Test
    fun givenPageShownButNotAnswered_whenOpenedAgain_thenNotifications() {
        access.permissionNeeded = true
        homeEntry().open()
        homeEntry().open()
        assertThat(navigator.calls.values).containsExactly(NavigationCall.ToNotifications, NavigationCall.ToNotifications)
    }
}
```

- [ ] **Step 2: Run** `./gradlew :core:testAndroidHostTest --tests '*HomeEntryTest'`. Expected: does not compile, `HomeEntry` unresolved.
- [ ] **Step 3: Implement the interfaces above.** In `AndroidNavigator`, `navigateToNotifications()` logs a warning for now; Task 3 gives it its Fragment.
- [ ] **Step 4: Run the same command.** Expected: PASS.
- [ ] **Step 5: Commit** `Decide whether the notifications page opens before contacts`.

### Task 2: The notifications page

**Files:**
- Create in `user/src/commonMain/kotlin/cat/xlagunas/user/notifications/`: `NotificationsViewModel.kt`, `NotificationsScreen.kt`
- Modify: `designsystem/src/commonMain/kotlin/cat/xlagunas/designsystem/icons/VivIcons.kt` (add `Notifications`, the Material "notifications" filled path) and `VivIconsScreenshotTest.kt`
- Modify: `user_strings.xml` in `values`, `values-ca` and `values-es`
- Modify: `user/src/commonMain/kotlin/cat/xlagunas/user/login/LoginViewModel.kt`
- Modify: `user/src/commonTest/kotlin/cat/xlagunas/user/core/UserCoreHarness.kt`
- Test: `NotificationsCoreTest.kt` and `LoginCoreTest.kt` in that same `core` test package
- Test: `NotificationsScreenTest.kt` and `NotificationsScreenScreenshotTest.kt` in `user/src/androidHostTest/kotlin/cat/xlagunas/user/notifications/`

**Interfaces:**
- Consumes: `HomeEntry`, `FakeNotificationAccess`, `NavigationCall.ToNotifications` (Task 1).
- Produces:

```kotlin
@Inject
class NotificationsViewModel(homeEntry: HomeEntry) : ViewModel() {
    /** Granted, denied or "Not now": continues to contacts, once. */
    fun onAnswered()
}

@Composable
fun NotificationsScreen(onAllow: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier)

// LoginViewModel: `homeEntry: HomeEntry` is a new last parameter; success calls homeEntry.open().
// Its navigator stays, for registration.
// UserCoreHarness: `val notificationAccess = FakeNotificationAccess()` and `fun notificationsViewModel()`.
```

**Copy:**

| Key | English | Catalan | Spanish |
|---|---|---|---|
| `notifications_title` | So people can call you | Perquè et puguin trucar | Para que puedan llamarte |
| `notifications_explain` | Viv uses notifications to tell you when someone calls. Without them, you miss the call. | Viv fa servir les notificacions per avisar-te quan algú et truca. Sense notificacions, perds la trucada. | Viv usa las notificaciones para avisarte cuando alguien te llama. Sin ellas, pierdes la llamada. |
| `notifications_allow` | Allow | Permet | Permitir |
| `notifications_not_now` | Not now | Ara no | Ahora no |

- [ ] **Step 1: Write the failing core tests**, with the `coreTest` wrapper `ProfileCoreTest` uses:
  - `givenPageShown_whenAnswered_thenContacts`: `onAnswered()`; calls are exactly `ToContacts`.
  - `givenPageShown_whenAnsweredTwice_thenContactsOnce`: `onAnswered()` twice; calls are exactly `ToContacts`.
  - In `LoginCoreTest`, `givenPermissionNeeded_whenLoginSucceeds_thenNotificationsPage`: calls are exactly `ToNotifications`, and `harness.appMessages.pending.value` is still `AppMessage.WelcomeBack("anna")`, for contacts to show later.
  - In `LoginCoreTest`, `givenPageAnsweredAndLoggedOut_whenLoginSucceeds_thenNotificationsPageAgain`: answer the page, log out through `profileViewModel()`, log in; the last call is `ToNotifications`.
- [ ] **Step 2: Run** `./gradlew :user:testDevelopmentDebugUnitTest`. Expected: does not compile.
- [ ] **Step 3: Implement the ViewModel, the `LoginViewModel` change and the harness.** Run again. Expected: PASS, with the existing login tests unchanged.
- [ ] **Step 4: Write the failing screen tests.** `NotificationsScreenTest`: a tap on `notifications_allow_button` calls only `onAllow`; a tap on `notifications_not_now_button` calls only `onNotNow`. `NotificationsScreenScreenshotTest`: `notifications_light`, `notifications_dark`, and one at `w320dp-h480dp` with font scale 2, where both buttons must be reachable by scrolling.
- [ ] **Step 5: Implement `NotificationsScreen`**: the layout of conference's `PermissionsScreenContent` with one 40 dp `VivIcons.Notifications` icon, `safeDrawingPadding()`, a vertically scrolling column, and the root tag `notifications_screen`. It is not extracted to `designsystem`, so the camera and microphone screen stays as it is.
- [ ] **Step 6: Record** with `./gradlew :user:recordRoborazziAndroidHostTest` and `./gradlew :designsystem:recordRoborazziAndroidHostTest`, and look at every new PNG. Only the icons baseline may change among the existing ones. Then run both modules' `testDevelopmentDebugUnitTest`. Expected: PASS.
- [ ] **Step 7: Commit** `Add the notifications page after logging in`.

### Task 3: Connect it on Android

**Files:**
- Create: `app/src/main/java/cat/xlagunas/viv/notification/AndroidNotificationAccess.kt`
- Create: `user/src/androidMain/kotlin/cat/xlagunas/user/notifications/NotificationsFragment.kt`
- Modify in `app/src/main`: `AndroidManifest.xml`, `AndroidNavigator.kt`, `home/MainViewModel.kt`, `di/ApplicationModule.kt`, `di/ViewModelModule.kt`
- Test in `app/src/test/java/cat/xlagunas/viv`: `notification/AndroidNotificationAccessTest.kt`, `home/MainCoreTest.kt`, `home/MainCoreHarness.kt`, `di/ApplicationGraphTest.kt`

**Interfaces:**
- Consumes: `NotificationAccess`, `HomeEntry` (Task 1); `NotificationsViewModel`, `NotificationsScreen` (Task 2).
- Produces: `class AndroidNotificationAccess(context: Context, notificationManager: NotificationManagerCompat, @ChannelId channelId: String) : NotificationAccess`; `MainViewModel(authenticationRepository, navigator, homeEntry)`, whose start for a logged-in user is `homeEntry.open()`.

- [ ] **Step 1: Write the failing tests**
  - `AndroidNotificationAccessTest` (Robolectric):
    - SDK 33 without `POST_NOTIFICATIONS`: `needsPermission()` is true.
    - SDK 33 with it granted through `shadowOf(app).grantPermissions(...)`: false.
    - SDK 32: false.
    - App notifications turned off (`shadowOf(notificationManager).setNotificationsEnabled(false)`): `areEnabled()` is false.
    - Calls channel with `IMPORTANCE_NONE`: `areEnabled()` is false.
    - Everything on: `areEnabled()` is true.
  - `MainCoreTest.givenLoggedInUserAndPermissionNeeded_whenResolveStartDestination_thenNavigatesToNotifications`: calls are exactly `ToNotifications` and `startResolved` is true.
  - Add `NotificationsViewModel::class.java` to `VIEW_MODELS` in `ApplicationGraphTest`.
- [ ] **Step 2: Run** `./gradlew :app:testDevelopmentDebugUnitTest`. Expected: does not compile.
- [ ] **Step 3: Implement.**
  - `needsPermission()` is `SDK_INT >= 33` and `checkSelfPermission` not granted. `areEnabled()` checks the app switch and, from API 26, the calls channel; a channel that does not exist yet counts as on.
  - Declare `android.permission.POST_NOTIFICATIONS` in the app manifest.
  - `NotificationsFragment` registers `ActivityResultContracts.RequestPermission()`. "Allow" launches it, any result calls `onAnswered()`, and "Not now" calls `onAnswered()` directly.
  - `navigateToNotifications()` opens the Fragment as a root destination, with no back stack entry.
- [ ] **Step 4: Run the same command**, then `./gradlew assembleDevelopmentDebug :app:testE2eDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `Request the notification permission on Android`.

### Task 4: "Notifications are off" in You

**Files:**
- Modify: `ProfileViewModel.kt` and `ProfileScreen.kt` in `user/src/commonMain/kotlin/cat/xlagunas/user/profile/`
- Modify: `user/src/androidMain/kotlin/cat/xlagunas/user/profile/ProfileFragment.kt`
- Modify: the three `user_strings.xml`
- Test: `ProfileCoreTest.kt`, `ProfileScreenTest.kt`, `ProfileScreenScreenshotTest.kt`

**Interfaces:**
- Consumes: `NotificationAccess` (Task 1) and the harness's `notificationAccess` (Task 2).
- Produces:

```kotlin
// ProfileViewModel: `notificationAccess: NotificationAccess` is a new last parameter.
val notificationsOff: StateFlow<Boolean>
fun refreshNotifications()

// ProfileScreen: new parameters after logoutState and onLogout respectively.
notificationsOff: Boolean, onOpenNotificationSettings: () -> Unit
```

**Copy** (each fits on one line, because the row truncates):

| Key | English | Catalan | Spanish |
|---|---|---|---|
| `profile_notifications_off` | Notifications are off | Notificacions desactivades | Notificaciones desactivadas |
| `profile_notifications_off_hint` | Turn them on to receive calls | Activa-les per rebre trucades | Actívalas para recibir llamadas |

- [ ] **Step 1: Write the failing tests**
  - `ProfileCoreTest.givenNotificationsOff_whenProfileOpened_thenNotificationsOff`: value is true.
  - `ProfileCoreTest.givenNotificationsTurnedOn_whenRefreshed_thenNoLongerOff`: true, set `enabled = true`, `refreshNotifications()`, false.
  - `ProfileScreenTest`: with `notificationsOff = true`, a tap on `profile_notifications_off` calls `onOpenNotificationSettings` once; with false, the tag does not exist.
  - Screenshots: `profile_notifications_off`, light and dark.
- [ ] **Step 2: Run** `./gradlew :user:testDevelopmentDebugUnitTest`. Expected: does not compile.
- [ ] **Step 3: Implement.** The row is a clickable `VivListRow` above "Details". `ProfileFragment.onStart()` calls `refreshNotifications()`. A tap opens `Settings.ACTION_APP_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE` from API 26, and `ACTION_APPLICATION_DETAILS_SETTINGS` below it.
- [ ] **Step 4: Record** with `./gradlew :user:recordRoborazziAndroidHostTest`. The existing profile baselines must not change. Run the tests again. Expected: PASS.
- [ ] **Step 5: Commit** `Show in You when notifications are off`.

### Task 5: End to end, documentation and final checks

**Files:**
- Create: `e2e/flows/notifications_not_now.yaml`
- Modify: `e2e/README.md`, `CLAUDE.md`

Maestro grants every permission by default when it launches the app, so the existing flows should not see the page. Confirm it by running them all.

- [ ] **Step 1: Write the flow**, like `login_success.yaml` but launching with `permissions: { notifications: deny }`:
  1. Log in as `anna` and wait for `notifications_screen`.
  2. Tap `notifications_not_now_button`; wait for `search` and see "Welcome back, anna".
  3. Open "You" and see `profile_notifications_off`.
  4. Stop the app and launch it again without clearing its state, with the same denied permission; it opens on `search`.
- [ ] **Step 2: Run** `maestro test e2e/` on an API 34 emulator, with the e2e app installed and `:e2e-backend:run` started. Expected: every flow passes.
- [ ] **Step 3: Check the system request by hand** on that emulator with the permission denied: "Allow" shows Android's request, and both of its answers reach contacts.
- [ ] **Step 4: Update the documentation.** `CLAUDE.md`: the notifications page and `HomeEntry` in the `core` and `user` rows. `e2e/README.md`: how a flow sees the page.
- [ ] **Step 5: Run the project checks**, all of which must pass:

```bash
./gradlew spotlessApply
./gradlew assembleDevelopmentDebug testDevelopmentDebugUnitTest checkDomainPurity :app:checkE2eIsolation :app:testE2eDebugUnitTest
./gradlew :core:iosSimulatorArm64Test :user:iosSimulatorArm64Test
```

- [ ] **Step 6: Commit** `Cover the notifications page end to end`. Pushing and opening the PR wait for the owner's go-ahead.
