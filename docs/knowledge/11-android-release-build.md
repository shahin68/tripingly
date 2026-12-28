# Android release build: R8

Read this before adding a library, code that looks things up by name, or a keep rule. Checked against Google's guides on 2026-12-28.

## What R8 does here

Only release builds run it (`isMinifyEnabled`, `isShrinkResources`); debug builds and iOS don't. AGP 9.1 uses R8's **full mode** and optimized resource shrinking by itself.

| Step | What it means | What it can break |
|---|---|---|
| Shrinking | Code and resources nobody calls are removed | A class, constructor or resource only reached by its name |
| Optimization | Methods are inlined, classes merged, `private` can become `public` | Reflection on members, code that compares classes |
| Obfuscation | Classes, methods and fields get short names | A name used as text: a key, a log, stored data |

Google Play wants at least 25% on each from 2027-02-15 for apps with more than 10 MB of code ([requirement](https://support.google.com/googleplay/android-developer/answer/18852573#Dex)). Ours are 98.5 / 98.2 / 98.4. **Never add `-dontobfuscate`, `-dontoptimize` or `-dontshrink`**: we'd fall below. With `-dontoptimize -dontobfuscate` the APK was 16.0 MB, with all three 12.2 (28.6 without R8).

## Our keep rules (`androidApp/proguard-rules.pro`)

A keep rule tells R8 what it must not touch. Libraries ship their own, and nothing of ours is looked up by name, so our only line is `-keepattributes SourceFile,LineNumberTable`, which Crashlytics needs to show our lines.

No rule needed, checked:
- **Koin:** keys are the class's name at runtime, which stays the same inside one build ([Koin's page](https://insert-koin.io/docs/reference/koin-android/r8-proguard)). Pairs like `single<PhotoRepository> { get<DefaultPhotoRepository>() }` stay two classes, checked in the built app.
- **kotlinx.serialization:** DTOs use generated serializers and field names as text. The library's rules cover the rest.
- **Navigation 3:** our routes are registered with their serializers in `NavConfig`, and their stored names are fixed when compiling.
- **Ktor, Ktorfit, Room, Coil, CameraX, Firebase, RevenueCat, Credential Manager:** bring their own rules.
- **Saved screen state** (`rememberSaveable`, the back stack): Android reads it back by class name, and names change with every build. An update normally clears it (checked on Android 11), but [apps have crashed](https://stackoverflow.com/questions/32564217/is-the-android-activity-instancestate-cleaned-during-app-upgrade) on state from the version before. Rules for each class would never be complete (Compose saves its own enums too), so `MainActivity` drops state that was saved before the last install. The app then starts fresh. After a rotation or a killed process it's restored as always.
- **Enum names stored as text** (`it.name` in DataStore): R8 doesn't change what `name` returns.

## When you write code

- No behaviour, key or stored value from `::class.simpleName`, `qualifiedName` or `javaClass.name`: they are short names in release builds.
- No reflection of our own. JSON through `@Serializable`, objects through Koin.
- Resources by reference (`R.…`), never by a name put together as text.

## When you add a library

1. Look for its R8 or ProGuard page. A good library ships its rules inside; one that asks to copy `-keep class com.lib.** { *; }` is a warning sign, look for another first.
2. Make a release build and use the feature on a phone.
3. If it breaks, read the crash, find the one class or member that is looked up by name and keep only that: `-keepclassmembers` before `-keep`, `-keepnames` when only the name matters, never a whole package.
4. Say in the rule's comment what breaks without it.

## Check it

- **CI builds only debug.** R8 problems show only in a release build, so click through one before every store upload (list in the `release-checklist` skill).
- **Scores and rules that keep too much:** Google's R8 Configuration Analyzer. AGP 9.3+ has the task `analyzeReleaseR8Config`; until then add R8 9.3.7 or newer to `settings.gradle.kts` for one build only and run with `-Dcom.android.tools.r8.dumpkeepradiushtmltodirectory=<folder>` ([guide](https://developer.android.com/topic/performance/app-optimization/r8-configuration-analyzer)). Don't commit that line.
- **What happened to a class:** `androidApp/build/outputs/mapping/release/mapping.txt` (old name → new name), `usage.txt` (what was removed), `configuration.txt` (all rules, with the library each came from).

## Crash reports

R8 changes names and lines, `mapping.txt` turns them back. The Crashlytics plugin uploads it with every release build, which needs `androidApp/google-services.json` (Firebase console → project settings → the Android app `com.pindover.app`; never committed). The same file starts Firebase. Without it the build still succeeds and only prints "File google-services.json is missing", and that app has no push and no crash reports: check for the line before a store upload. The Play Console gets its own copy inside the app bundle. Logcat in Android Studio turns the names back by itself.

## Compiled at install

`androidApp/src/main/baseline-prof.txt` lists the code of Explore, the people sheet and the maps by package, with our real names (the build translates them). Android compiles it when the app is installed, so the first opens don't skip frames. A new module that must open smoothly gets its own two lines.

## Google's guides

[Enable R8](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization) · [Keep rules](https://developer.android.com/topic/performance/app-optimization/add-keep-rules) · [Best practices](https://developer.android.com/topic/performance/app-optimization/keep-rules-best-practices) · [Full mode](https://developer.android.com/topic/performance/app-optimization/full-mode) · [Readable crash reports](https://firebase.google.com/docs/crashlytics/android/get-deobfuscated-reports)
