# Dependency injection with Metro

Date: 2026-12-22. Status: accepted. Issue: #183.

## Context

The app is moving to Kotlin Multiplatform (Android and iOS, UI in Compose Multiplatform).
Dependency injection is built on Dagger 2 with KSP, used in eight modules. Neither Dagger nor
`javax.inject` exists in `commonMain`, so no code that uses them can move there.

## Options considered

- **Metro.** A Kotlin compiler plugin with multiplatform support. The graph is validated at
  compile time and its model (graphs, factories, scopes, qualifiers, multibindings) is close
  to Dagger's, so the existing structure can be carried over.
- **Koin.** Multiplatform and widely used, but it resolves dependencies at run time: by default
  a missing binding shows up when the app runs rather than when it compiles, and the graph
  would have to be rewritten in its DSL.
- **kotlin-inject.** Multiplatform and checked at compile time, built on KSP. Further from the
  Dagger model (components are abstract classes, no direct equivalent of modules), so more of
  the graph would need redesigning.
- **Staying on Dagger.** No migration cost and the most mature tool, but the graph and every
  `@Inject` class would stay Android-only, which blocks the multiplatform work.

## Decision

Replace Dagger with Metro in every module, in one change, with native Metro annotations and no
Dagger interop, so that the two never coexist on the main branch.

## Consequences

- Injectable classes and the graph can move to `commonMain`.
- Metro is a compiler plugin and Kotlin's plugin API is not stable: **each Kotlin upgrade has to
  wait for a Metro release that supports it** (see the
  [compatibility table](https://github.com/ZacSweers/metro/blob/main/docs/compatibility.md)).
  Kotlin 2.5.0 needs Metro 1.6.0 or later.
- Metro is younger than Dagger and has a smaller maintainer base, which is a risk we accept.
- The app no longer depends on Dagger, KSP or `javax.inject` directly. The Dagger runtime stays
  on the runtime classpath through `firebase-perf`, so the size figures of both versions may
  include part of it.

## How the comparison is measured

The last commit using Dagger and the finished Metro commit are measured with the same scripts,
on the same machine, in the same checkout path, in one session
(see [`benchmarks/di/README.md`](../../benchmarks/di/README.md)):

- **Build:** gradle-profiler without the build cache: clean, no-op, implementation and API
  changes, and editing a ViewModel and running its test.
- **Runtime:** cold start and in-process graph timings of a non-debuggable, minified build on an
  emulator.
- **Size:** APK bytes, DEX counts, generated classes and generated source lines.

A difference in a timing counts only if the bootstrap 95% interval of the difference of medians
excludes zero. A build difference counts only if the 95% interval excludes zero and its size
exceeds the larger of the two same-version session gaps (each version is built in two sessions,
in ABBA order); otherwise it is inconclusive. In simulation this rule still reports a difference
between identical versions in about 20% of comparisons when sessions vary by 2%, so small build
differences are weak evidence.
