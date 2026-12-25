# iOS native navigation: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** on iPhone, moving between screens feels like any other iOS app: the back swipe follows the finger and closes at its speed.

**Architecture:** a `UINavigationController` replaces the Compose `NavHost`. Each screen is its own `ComposeUIViewController`, and what it draws stays shared. ViewModels, hosts, `Navigator` and Android do not change.

**Tech Stack:** Kotlin 2.5.0, Compose Multiplatform 1.13.0, UIKit through Kotlin/Native, Maestro.

**Spec:** `docs/superpowers/specs/2026-12-24-ios-app-design.md` ("Navigation library", "Fluidity").

## What the prototype showed

Local branch `prototype/ios-native-navigation`, never to be merged. Read it for the UIKit calls that work.

- The owner tried it on an iPhone 15 Pro Max and found it very fluid. The numbers are in `docs/ios-fluidity.md`.
- The 12 iOS Maestro flows pass on it.
- Compose stores absolute accessibility positions and recalculates them only when something changes in Compose. UIKit moves the view without telling it, so after going back every position was 30% to the left. Changing a semantics property when UIKit has finished the transition fixes it.
- With one `VivMessages` per screen, "registered, please log in" would be lost with the Register screen. One shared instance keeps it.
- Compose clears the ViewModels of a closed screen only when the garbage collector frees its controller. We must clear them ourselves.
- UIKit works in `iosTest` with a `UIWindow` and `animated = false`. Animated transitions kill the test process, and without a window `didShowViewController` never arrives.

## Global Constraints

- ViewModels, states, `domain` and the `*Host` composables do not change. UIs navigate only through `Navigator`.
- Test tags keep their names. Android code and screenshots do not change.
- Minimum iOS 16.0. `interactiveContentPopGestureRecognizer` exists only since iOS 26: check `respondsToSelector` before reading it.
- Versions live only in `gradle/libs.versions.toml`. Never commit the Apple team id.
- Before the PR: `./gradlew spotlessApply`, then `assembleDevelopmentDebug testDevelopmentDebugUnitTest checkDomainPurity :app:checkE2eIsolation :app:testE2eDebugUnitTest`, `:shared:iosSimulatorArm64Test`, and the Maestro flows on iOS.
- Branch `feature/ios-native-navigation`, one PR. Its base is `claude/ios-app-planning-69bcb8` while AndRTC#307 is open, then `main`.

## Review Focus

1. **Going back and tapping or using VoiceOver at once**: the touch lands on what is drawn (Task 3).
2. **A swipe started and abandoned halfway**: the screen stays, still works, and keeps its ViewModel (Tasks 1 and 3).
3. **Tapping the profile picture twice, or during a transition**: one You screen, and no tap is lost (Task 1).
4. **Logging out and in as somebody else**: no ViewModel of the first session is alive (Tasks 1 and 2).
5. **An iPhone older than iOS 26**: the app opens, and the swipe works from the edge (Tasks 1 and 3).

## File map

```
shared/src/commonMain/kotlin/cat/xlagunas/viv/
  navigation/CommandNavigator.kt   renamed from ComposeNavigator.kt; loses the NavController extensions
  navigation/Route.kt              no longer @Serializable
  ui/VivScreen.kt                  one screen: theme, surface, host and messages. Replaces VivApp.kt
shared/src/iosMain/kotlin/cat/xlagunas/viv/
  navigation/NativeNavigation.kt   the UIKit stack. Knows nothing about Compose
  ui/ComposeScreens.kt             builds the Compose controller of a route
  VivIosApp.kt                     connects both
shared/src/iosTest/kotlin/cat/xlagunas/viv/
  navigation/NativeNavigationTest.kt   replaces NavigationIosTest.kt
  ui/VivScreensIosTest.kt              renamed from VivAppIosTest.kt
e2e/flows/back_swipe_ios.yaml
```

---

### Task 1: The UIKit stack

**Files:**
- Create: `shared/src/iosMain/kotlin/cat/xlagunas/viv/navigation/NativeNavigation.kt`
- Test: `shared/src/iosTest/kotlin/cat/xlagunas/viv/navigation/NativeNavigationTest.kt`

**Interfaces:**
- Consumes: `NavCommand`, `Route` (they exist).
- Produces:

```kotlin
/** A screen on the stack. [onClosed] runs once, when it has left the stack for good. */
class NativeScreen(val route: Route, val controller: UIViewController, val onClosed: () -> Unit)

class NativeNavigation(
    private val createScreen: (Route) -> NativeScreen,
    private val onSettled: () -> Unit = {},
    private val animated: Boolean = true,
) {
    val controller: UINavigationController
    suspend fun execute(command: NavCommand)
    fun goBack()
}
```

- [ ] **Step 1: Write the failing tests.** Put `navigation.controller` in a `UIWindow` of 390×844, use `animated = false`, plain `UIViewController`s, and run the main run loop until the expected state (bounded to 5 s). `stack` is the list of routes in `controller.viewControllers`; `closed` records each `onClosed`.

| Test | Asserts |
|---|---|
| `givenNew_whenShown_thenStart` | `stack == [Start]` |
| `givenProfileOpen_whenRootLogin_thenNothingIsBehindIt` | `stack == [Login]`, `closed == [Start, Contacts, Profile]` in any order |
| `givenContacts_whenProfilePushedTwice_thenOneProfile` | `stack == [Contacts, Profile]`, and one Profile was created |
| `givenProfileOpen_whenGoBackTwiceAtOnce_thenContactsStays` | `stack == [Contacts]`, `closed` has Profile once |
| `givenProfileOpen_whenNothingIsClosed_thenContactsIsNotClosed` | after the push settles, `closed == [Start]` |
| `givenEachChange_whenItSettles_thenOnSettledRuns` | the count grows after a root, a push and a back |
| `givenOneScreen_whenBackSwipe_thenItDoesNotBegin` | `interactivePopGestureRecognizer.delegate.gestureRecognizerShouldBegin` is false with one screen, true with two |

- [ ] **Step 2: Run them.** `./gradlew :shared:iosSimulatorArm64Test --tests '*NativeNavigationTest*'`. Expected: FAIL to compile, `NativeNavigation` is not defined.

- [ ] **Step 3: Implement `NativeNavigation`:**
  - Hidden navigation bar, and `Route.Start` as the first screen. Read `controller.view` before touching the recognisers, which do not exist until then.
  - Both back recognisers (edge, and content where it exists) get our delegate, held in a property because UIKit keeps it weak. It begins only with more than one screen and no transition running.
  - `execute` first waits while `controller.transitionCoordinator != null`, with `delay(16)` in a loop. Do not use the coordinator's completion: when it cannot be registered it never runs, and navigation would stop for ever.
  - `Root` calls `setViewControllers`, without animation when it replaces `Route.Start`. `Push` does nothing if its route is already on top.
  - `goBack` does nothing during a transition or with one screen.
  - On `didShowViewController`: call `onClosed` for every screen that is no longer in `viewControllers`, then `onSettled`. An abandoned swipe removes nothing, so it closes nothing.
  - `controller.view.backgroundColor` is `UIColor.systemBackgroundColor`: it shows behind the rounded corners while a screen moves.

- [ ] **Step 4: Run them again.** Same command. Expected: 7 tests PASS.
- [ ] **Step 5: Commit**: `Add a UIKit navigation stack for iOS`

### Task 2: Screens on the UIKit stack

**Files:**
- Create: `shared/src/commonMain/.../ui/VivScreen.kt`, `shared/src/iosMain/.../ui/ComposeScreens.kt`
- Rename: `ComposeNavigator` → `CommandNavigator` (class, file, log tag and its test), `VivAppIosTest` → `VivScreensIosTest`, `VivAppHarness` → `VivScreensHarness`
- Modify: `VivIosApp.kt`, `Route.kt`, `shared/build.gradle`, `gradle/libs.versions.toml`
- Delete: `ui/VivApp.kt`, `NavigationIosTest.kt`, `NavController.execute`, `NavController.goBack`

**Interfaces:**
- Consumes: `NativeNavigation`, `NativeScreen` (Task 1).
- Produces:

```kotlin
/** One screen of the app, with its theme and the messages over it. */
@Composable
fun VivScreen(
    route: Route,
    viewModelFactory: ViewModelProvider.Factory,
    messages: VivMessages,
    permission: NotificationPermission,
    onBack: () -> Unit,
)

class ComposeScreens(
    viewModelFactory: () -> ViewModelProvider.Factory,
    messages: VivMessages,
    permission: NotificationPermission,
    onBack: () -> Unit,
) {
    fun create(route: Route): NativeScreen
    fun onSettled()
}
```

- [ ] **Step 1: Move the app tests to `VivScreen`.** They keep every existing case and assertion. `open()` shows the `VivScreen` of the last command received from `navigator.commands`, starting at `Route.Start`, with one `VivMessages` and one `ViewModelStoreOwner` per route. Add:

| Test | Asserts |
|---|---|
| `givenRegistered_whenLoginOpens_thenTheMessageIsStillVisible` | after registering against `FakeBackend`, `registration_successful` with the username is displayed together with `login_username` |
| `givenScreenClosed_whenCleared_thenItsViewModelIsCleared` | `ComposeScreens.create(Route.Profile).onClosed()` clears the store of that screen and not the one of another screen. Expose the store as `internal` |

- [ ] **Step 2: Run them.** `./gradlew :shared:iosSimulatorArm64Test --tests '*VivScreensIosTest*'`. Expected: FAIL to compile, `VivScreen` is not defined.

- [ ] **Step 3: Implement `VivScreen`** from the body of `VivApp`: a `when(route)` instead of the `NavHost`. `Route.Start` keeps refreshing the permission before `resolveStartDestination()`.

- [ ] **Step 4: Implement `ComposeScreens`.** Each `create` makes a `ViewModelStoreOwner`, provided through `LocalViewModelStoreOwner` and cleared in `onClosed`. Do not add the accessibility fix yet: Task 3 needs to see it fail.

- [ ] **Step 5: Connect them in `VivIosApp`.** One `NativeNavigation` for the whole process, created lazily and returned by every `viewController()` call, because `commands` has a single collector. One `VivMessages` in the same `MainScope` that collects the commands.

- [ ] **Step 6: Remove what is no longer used:** `VivApp`, the JetBrains Navigation dependency and its version, `@Serializable` in `Route`, and in `shared/build.gradle` the serialization plugin and library (only `Route` used them).

- [ ] **Step 7: Run everything of the module.** `./gradlew :shared:iosSimulatorArm64Test :shared:testAndroidHostTest assembleDevelopmentDebug`. Expected: PASS, and `git grep -n "androidx.navigation\|VivApp\b\|ComposeNavigator" -- '*.kt' '*.gradle' '*.toml'` finds nothing in `shared` or the version catalog.

- [ ] **Step 8: Commit**: `Move the iOS app to UIKit navigation`

### Task 3: Right positions after moving, and the back swipe in E2E

**Files:**
- Create: `e2e/flows/back_swipe_ios.yaml`
- Modify: `shared/src/iosMain/.../ui/ComposeScreens.kt`

**Interfaces:**
- Consumes: `ComposeScreens.onSettled`, which `NativeNavigation` already calls.

- [ ] **Step 1: Write the flow**, tagged `ios` and `ios-only`, on the scenario `logged_in_contacts`, starting like `logout.yaml`:
  1. Tap `action_profile` and wait for `logout_button`.
  2. Swipe from `1%,50%` to `20%,50%` in 1500 ms, which abandons it. `logout_button` is still visible.
  3. Swipe from `1%,50%` to `85%,50%` in 400 ms. Wait for `search`, and `logout_button` is not visible.
  4. Tap `action_profile` **again**. `logout_button` appears. This tap uses the accessibility position.
  5. Go back with the button of the screen. `search` is visible.

- [ ] **Step 2: See it fail.** Build the E2E app, install it, start `e2e-backend` and run `maestro --device <UDID> test e2e/flows/back_swipe_ios.yaml`. Expected: FAIL at 4, because the tap lands to the left of the picture. If it passes, the flow does not protect the fix: find out why before going on.

- [ ] **Step 3: Implement `ComposeScreens.onSettled()`**: it increases a counter that every screen exposes on its root as a private `SemanticsPropertyKey<Int>`. The change makes Compose recalculate all the positions.

- [ ] **Step 4: Run all the iOS flows.** `maestro --device <UDID> test --include-tags ios e2e/`. Expected: 13/13 pass.

- [ ] **Step 5: Look at it on the simulator**, in light and dark mode: opening You, both swipes, logging out, the Add contact sheet, and rotating with You open. No blank frame, and no strip of another colour behind the moving screen. If a runtime older than iOS 26 is installed, open the app there and swipe from the edge; if not, say in the PR that it was not tested.

- [ ] **Step 6: Commit**: `Keep accessibility positions right after a transition on iOS`

### Task 4: How slow is the first keyboard, and because of whom

The first tap on a text field stopped the app for 0.8 to 1.4 s in three of the six recordings that include it. At least part of it is iOS loading the keyboard. Preparing it earlier is not free: it blocks the same main thread at another moment. So measure before changing anything.

**Files:**
- Modify: `docs/ios-fluidity.md`

- [ ] **Step 1: Build a control on a throwaway local branch**: a Release build that shows a plain `UITextField` instead of the app, with its own bundle id `dev.xlagunas.viv.perf.keyboard`. Installing it needs the owner's iPhone and their OK.
- [ ] **Step 2: Measure on the same iPhone**, three cold launches each: the control, and Viv with the contacts search field. Note the hang of the first focus.
- [ ] **Step 3: Decide with the median:**
  - **Viv is at most 250 ms slower than the control:** it is the price of iOS. Write it in `docs/ios-fluidity.md` and leave the first keyboard of each launch out of the "no hang over 250 ms" rule.
  - **Viv is slower than that:** open an issue with the trace, and link it from the document. It does not block this PR.
- [ ] **Step 4: Commit**: `Record the cost of the first keyboard on iOS`

### Task 5: Measure the final version and update the documents

**Files:**
- Modify: `docs/ios-fluidity.md`, `docs/superpowers/specs/2026-12-24-ios-app-design.md`, `CLAUDE.md`, `e2e/README.md` if it counts flows

- [ ] **Step 1: Measure** as `docs/ios-fluidity.md` says, on the owner's iPhone, every row of the table, three recordings each. For "pictures load", delete the app first: the pictures stay cached. The provisioning profile of the test app expires on 2026-12-31; building again renews it.
- [ ] **Step 2: Check the recordings are whole.** Two prototype recordings had 2 to 3 s without a single sample. Repeat a recording with such a gap, and ask the owner if the app froze at that moment.
- [ ] **Step 3: Compare with the pass criteria.** A row that fails is written as failed, with its cause, and the owner decides whether it blocks the merge.
- [ ] **Step 4: Update `CLAUDE.md`:** the `shared` row (`VivScreen`, `CommandNavigator`, `NativeNavigation`, `ComposeScreens`), and that a new iOS screen is a `Route` plus a branch in `VivScreen`. Mark the fluidity check of phase 1 in the spec with its real result.
- [ ] **Step 5: Run the full list of checks** in Global Constraints. Expected: all pass.
- [ ] **Step 6: Commit**: `Record the fluidity of the iOS app`
