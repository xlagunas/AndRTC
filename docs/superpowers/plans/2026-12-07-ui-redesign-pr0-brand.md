# UI redesign PR 0 — brand on today's UI — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give today's View-based app the Viv brand (Tinta palette, rec red, new icon, splash) without changing any layout or behaviour, so the app looks coherent while screens migrate to Compose.

**Architecture:** Resource-only change in `core` (palette, themes, mark) and `app` (launcher icon, splash wiring). The XML theme moves from `Theme.MaterialComponents.Light.DarkActionBar` to `Theme.Material3.DayNight` with fixed brand colours (no dynamic colour), and the splash moves to the AndroidX SplashScreen API.

**Tech Stack:** Android resources (XML), Material Components 1.14 (`Theme.Material3.*`), `androidx.core:core-splashscreen`.

**Spec:** `docs/superpowers/specs/2026-12-07-ui-redesign-design.md` (sections "Brand" and "Delivery order", step 1).

This is the first of several plans. The spec's later steps get their own plans, each written when the previous one has landed: (2) design-system module in Compose, (3) one plan per screen group, (4) the call-lifecycle changes (ringing timeout, 1:1 auto-close, caller identity in the incoming notification, which also needs the backend change).

## Global Constraints

- Brand base **Tinta `#141A2E`**; **rec red `#E5253A`**, used only for "live" things (call, badges, FAB, destructive). Not the default button colour.
- Dark: background `#141A2E`, surfaces `#1D2540` / `#27304F`, outline `#313B5C`, text `#EEF1F8`, muted `#9AA3BD`.
- Light: background `#F6F7FB`, surfaces `#FFFFFF` / `#E6EAF4`, outline `#D5DAE8`, text `#141A2E`, muted `#5B6480`.
- Theme mode follows the system (light and dark). **Dynamic colour is off.**
- Primary buttons: inverted text colour (Tinta pill in light mode, `#EEF1F8` pill in dark mode).
- No layout structure changes, no behaviour changes, no new strings. View ids stay (Maestro flows use them).
- Versions only in `gradle/libs.versions.toml`.
- Definition of done (CLAUDE.md): `spotlessApply`, `assembleDevelopmentDebug`, `testDevelopmentDebugUnitTest`, `checkDomainPurity`, `:app:checkE2eIsolation :app:testE2eDebugUnitTest` all pass. Work on a `feature/…` branch from `main`, PR against `main`.

## Review Focus

1. **Dark mode toolbar:** the toolbar today is `?attr/colorPrimary` with a dark ActionBar overlay. In dark mode `colorPrimary` becomes light, so white title text would vanish. Expect a readable title and menu icons in both modes (Task 1 changes the toolbar to surface colours).
2. **Dialogs, snackbars and text fields in dark mode:** the call confirmation dialog, `displayMessage` snackbars and `TextInputLayout` outlines must stay readable (Task 1 checklist).
3. **API 24–25 launchers** use the legacy PNG mipmaps, not the adaptive icon. Expect the new mark there too, not the old purple icon (Task 2).
4. **Themed icons (Android 13+):** with themed icons on, the launcher must show the monochrome mark, not a blank or the full-colour icon (Task 2).
5. **Cold start from a push or deep link:** `MainActivity` is the launcher and the deep-link target. The splash must not leave the app stuck on the splash theme (no `postSplashScreenTheme`) or crash before `super.onCreate` (Task 3).

---

### Task 1: Brand palette and Material 3 DayNight theme

**Files:**
- Modify: `core/src/main/res/values/colors.xml` (replace contents)
- Create: `core/src/main/res/values-night/colors.xml`
- Modify: `core/src/main/res/values/styles.xml`
- Modify: `core/src/main/res/drawable/profile_placeholder.xml` (`@color/colorPrimary` → `@color/viv_tinta`)
- Modify: `app/src/main/res/layout/activity_main.xml` (toolbar colours only)

**Interfaces:**
- Produces: colour resources `viv_tinta` (`#141A2E`), `viv_rec` (`#E5253A`), plus the theme colour resources below; `AppTheme` and `AppTheme.NoActionBar` keep their names (used by both manifests and `MainActivity`).

- [ ] **Step 1: Write the palette.** `values/colors.xml` holds the light values and `values-night/colors.xml` the dark values, under the same names:

| Resource | Light | Dark | Theme attribute |
|---|---|---|---|
| `viv_primary` | `#141A2E` | `#EEF1F8` | `colorPrimary` |
| `viv_on_primary` | `#FFFFFF` | `#141A2E` | `colorOnPrimary` |
| `viv_secondary` | `#E5253A` | `#E5253A` | `colorSecondary` |
| `viv_on_secondary` | `#FFFFFF` | `#FFFFFF` | `colorOnSecondary` |
| `viv_background` | `#F6F7FB` | `#141A2E` | `android:colorBackground`, `colorSurface` |
| `viv_on_background` | `#141A2E` | `#EEF1F8` | `colorOnBackground`, `colorOnSurface` |
| `viv_surface_container` | `#FFFFFF` | `#1D2540` | `colorSurfaceContainer` (+ `Low`/`High` same value) |
| `viv_surface_variant` | `#E6EAF4` | `#27304F` | `colorSurfaceVariant`, `colorSecondaryContainer` |
| `viv_on_surface_variant` | `#5B6480` | `#9AA3BD` | `colorOnSurfaceVariant`, `colorOnSecondaryContainer` |
| `viv_outline` | `#D5DAE8` | `#313B5C` | `colorOutline`, `colorOutlineVariant` |

`viv_tinta` and `viv_rec` are defined once in `values/colors.xml`. Remove `colorPrimary`, `colorPrimaryDark`, `colorAccent`; keep `ic_launcher_background` but set it to `#141A2E` (Task 2 and the launcher use it).

- [ ] **Step 2: Rewrite `AppTheme`** in `values/styles.xml`: parent `Theme.Material3.DayNight`, mapping every attribute in the table, plus `android:statusBarColor`/`android:navigationBarColor` left to the platform default (targetSdk is edge-to-edge). `AppTheme.NoActionBar` keeps `windowActionBar=false`, `windowNoTitle=true`. Drop `AppTheme.AppBarOverlay`, `AppTheme.PopupOverlay` and `AppTheme.SplashTheme` from here (Task 3 recreates the splash theme). Do not apply `DynamicColors`.

- [ ] **Step 3: Toolbar in `activity_main.xml`:** remove `android:theme="@style/AppTheme.AppBarOverlay"` from `AppBarLayout` and `app:popupTheme` from the `Toolbar`; set the toolbar background to `?attr/colorSurface` and `app:titleTextColor="?attr/colorOnSurface"`. Ids and structure unchanged.

- [ ] **Step 4: Fix every remaining reference** to the removed resources: `grep -rn "colorPrimaryDark\|colorAccent\|@color/colorPrimary\|AppBarOverlay\|PopupOverlay" --include='*.xml' --include='*.kt' app core user contact call conference push` must return nothing outside `build/`.

- [ ] **Step 5: Build.** Run `./gradlew assembleDevelopmentDebug`. Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Visual check, light and dark** (emulator, `adb shell cmd uimode night yes|no`): contacts, login, register, profile, call confirmation dialog, a snackbar (log in with a wrong password against the e2e backend). Checklist: toolbar title and icons readable; text fields' outline and hint readable; buttons are Tinta (light) / `#EEF1F8` (dark); no default purple anywhere. Save screenshots for the PR.

- [ ] **Step 7: Commit**

```bash
git add core/src/main/res app/src/main/res/layout/activity_main.xml
git commit -m "Switch the theme to the Viv palette with Material 3 DayNight"
```

### Task 2: New mark and launcher icon

**Files:**
- Modify: `core/src/main/res/drawable/ic_launcher_foreground.xml` (replace)
- Delete: `core/src/main/res/drawable-v24/ic_launcher_foreground.xml` (the old v24 copy would win on every device)
- Delete: `core/src/main/res/drawable/ic_launcher_background.xml` (unused teal grid)
- Create: `core/src/main/res/drawable/ic_launcher_monochrome.xml`
- Create: `core/src/main/res/drawable/ic_viv_mark.xml` (24dp, for later in-app use)
- Modify: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`
- Replace: `app/src/main/res/mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher*.png`

**Interfaces:**
- Consumes: `@color/ic_launcher_background` (`#141A2E`), `@color/viv_rec` from Task 1.
- Produces: `@drawable/ic_viv_mark` (mark tinted by `?attr/colorOnSurface`, rec dot fixed `viv_rec`), used by later plans.

- [ ] **Step 1: Draw the mark.** The mark's geometry, in a 40×40 box (from the approved mockups; this is the design, use it verbatim):

```
brackets  : path "M9 6H4v28h5M31 6h5v28h-5"   stroke 2.4, no fill, square caps
V         : path "M13.5 13l6.5 15 6.5-15"     stroke 3.4, round caps and joins
rec dot   : circle cx=9.5 cy=10.5 r=2.6       fill #E5253A
```

`ic_launcher_foreground.xml`: 108dp×108dp, `viewportWidth/Height="108"`, a `<group>` with `scaleX=scaleY=1.4` and `translateX=translateY=26` (the mark becomes 56dp, inside the 66dp safe zone), brackets and V in `#FFFFFF`, dot in `@color/viv_rec`. Vector drawables have no `<circle>`: write the dot as a path (two arcs).

`ic_launcher_monochrome.xml`: same geometry, everything (including the dot) in `#FFFFFF`.

`ic_viv_mark.xml`: 24dp, viewport 40, no group transform, brackets and V `?attr/colorOnSurface`, dot `@color/viv_rec`.

Also save the master as `docs/brand/viv-mark.svg` (40×40 viewBox, the geometry above, brackets and V in `currentColor`). The iOS icon (light, dark, tinted) is generated from it when the iOS app exists.

- [ ] **Step 2: Adaptive icons.** Both `mipmap-anydpi-v26` files: background `@color/ic_launcher_background`, foreground `@drawable/ic_launcher_foreground`, and add `<monochrome android:drawable="@drawable/ic_launcher_monochrome" />`.

- [ ] **Step 3: Legacy PNGs** (API 24–25). Regenerate `ic_launcher.png` (square, 12% corner radius) and `ic_launcher_round.png` (circle) at 48/72/96/144/192 px from the new foreground on `#141A2E`, e.g. with Android Studio's Image Asset tool (Launcher Icons (Adaptive and Legacy), source = `ic_launcher_foreground.xml`). Keep the existing file names. If the tool also writes `*_foreground.png`/`*.webp`, delete those and keep only the names that exist today.

- [ ] **Step 4: Build and check.** `./gradlew assembleDevelopmentDebug`, install, and check the launcher: (a) normal icon on Android 14+, (b) themed icons on (Settings → Wallpaper & style → Themed icons) shows the monochrome mark, (c) an API 24 or 25 emulator shows the new PNG. Save screenshots for the PR.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/res app/src/main/res
git commit -m "Redraw the Viv mark and the launcher icon on Tinta"
```

### Task 3: Splash with the AndroidX SplashScreen API

**Files:**
- Modify: `gradle/libs.versions.toml` (add `androidx-core-splashscreen`, latest stable)
- Modify: `app/build.gradle` (`implementation libs.androidx.core.splashscreen`)
- Modify: `core/src/main/res/values/styles.xml` (add `AppTheme.SplashTheme`)
- Delete: `core/src/main/res/values-v26/styles.xml`, `core/src/main/res/drawable/background_splash.xml`, `core/src/main/res/drawable-v23/background_splash.xml`
- Modify: `app/src/main/java/cat/xlagunas/viv/home/MainActivity.kt` (`onCreate` only)

**Interfaces:**
- Consumes: `AppTheme.NoActionBar` (Task 1), `@drawable/ic_launcher_foreground` (Task 2).

- [ ] **Step 1: Splash theme.** `AppTheme.SplashTheme` with parent `Theme.SplashScreen`: `windowSplashScreenBackground` = `@color/viv_background` (so it follows light/dark), `windowSplashScreenAnimatedIcon` = `@drawable/ic_launcher_foreground`, `windowSplashScreenIconBackgroundColor` = `@color/viv_tinta` (the mark is white, so it sits on a Tinta disc in light mode), `postSplashScreenTheme` = `@style/AppTheme.NoActionBar`. The manifest keeps `android:theme="@style/AppTheme.SplashTheme"` on `MainActivity`.

- [ ] **Step 2: `MainActivity.onCreate`:** replace `setTheme(R.style.AppTheme_NoActionBar)` with `installSplashScreen()` as the first statement, before `super.onCreate(savedInstanceState)`. No keep-on-screen condition.

- [ ] **Step 3: Remove the old splash resources** listed above and check nothing references them: `grep -rn "background_splash\|windowSplashscreenContent" app core` returns nothing outside `build/`.

- [ ] **Step 4: Check cold starts:** from the launcher, from a deep link (`adb shell am start -a android.intent.action.VIEW -d https://viv.xlagunas.dev/<a valid path from the manifest>`), and in light and dark mode. Expected: mark on the theme background, then the contacts screen with the Material 3 theme (not stuck on the splash theme).

- [ ] **Step 5: Commit**

```bash
git add gradle/libs.versions.toml app/build.gradle app/src/main/java/cat/xlagunas/viv/home/MainActivity.kt core/src/main/res
git commit -m "Move the splash to the AndroidX SplashScreen API"
```

### Task 4: Definition of done and PR

- [ ] **Step 1: Format and checks.** Run, in order, and expect each to pass:

```bash
./gradlew spotlessApply
./gradlew assembleDevelopmentDebug testDevelopmentDebugUnitTest checkDomainPurity
./gradlew :app:checkE2eIsolation :app:testE2eDebugUnitTest
```

- [ ] **Step 2: E2E.** With an emulator up: `./gradlew :app:assembleE2eDebug`, install it, `./gradlew :e2e-backend:run` in the background, then `maestro test e2e/`. Expected: all flows pass unchanged (ids and texts did not change; Material 3 buttons no longer upper-case their labels, which Maestro matches on the label text, so `tapOn: Login` still works). If a flow fails, fix the cause in resources; do not edit the flow unless the label text itself changed.

- [ ] **Step 3: Open the PR** against `main` from a `feature/ui-brand-pr0` branch. Body: what changed (palette, theme, icon, splash), light/dark screenshots and launcher screenshots from Tasks 1–3, "No behaviour change; no tests added (resources only)", link to the spec, and the Kover comment's coverage change (expected unchanged).
