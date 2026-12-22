Read this file only when SKILL.md tells you to. Do not open `templates/` or the copied Kotlin.

## 2. DEPENDENCIES

### 2.1 Repositories
`mavenCentral()` must be present. If the client uses `settings.gradle(.kts)` with
`dependencyResolutionManagement`, add it there. Otherwise add it to the root `build.gradle`
`allprojects { repositories { ... } }`. If `repositoriesMode` is `FAIL_ON_PROJECT_REPOS`, use settings.

```groovy
repositories {
    mavenCentral()
    maven { url = uri("https://payu-intrepos.github.io/payu-android-package-manager/") }
}
```
(Also keep `google()`.) The PayU `maven { ... }` line is REQUIRED: without it the PayU artifacts do not resolve.
Kotlin DSL: `maven { url = uri("https://payu-intrepos.github.io/payu-android-package-manager/") }` (same line).

### 2.2 Dependencies: check first, then add (follow EVERY step)
Needed in the module's `build.gradle(.kts)`:

| Dependency | Coordinates | Add when |
|---|---|---|
| PayU 3DS2 SDK | `in.payu:threeds-sdk:3.1.2` | Always, if not already present (exact version `3.1.2`) |
| AppCompat | `androidx.appcompat:appcompat` | Only if the module has no appcompat dependency yet |

This is the ONLY SDK dependency. Do not add any other `in.payu:*` artifact and do not add an AAR.
The SDK brings the PayU payment-param helper, the UI and its other libraries transitively.
Do not add other AndroidX libraries "just in case". Never change the version of an existing dependency.

**Step 1. Find out how the project declares dependencies.** Read the module `build.gradle(.kts)` and look for:
- **Literal strings:** `implementation("androidx.appcompat:appcompat:1.6.1")` / `implementation 'androidx...'`.
- **Version catalog references:** `implementation(libs.androidx.appcompat)` or `implementation libs.androidx.appcompat`.
  The catalog is `gradle/libs.versions.toml` by default. Check `settings.gradle(.kts)` for `versionCatalogs { create("...") { from(files("...")) } }`,
  which can use another name or path. Use the file that is really declared there.
- **No catalog file** at all: use literal strings only. Do NOT create a catalog file and do NOT convert the project to one.
- Groovy (`build.gradle`) vs Kotlin DSL (`build.gradle.kts`): use the matching syntax.
- **Both styles mixed:** follow the style already used for the nearest similar dependency.

**Step 2. Check if the dependency already exists. Search all of these places:**
1. The module `build.gradle(.kts)` `dependencies { }` block (any configuration: `implementation`, `api`, `compileOnly`).
2. The version catalog `[libraries]` section: match on `module = "androidx.appcompat:appcompat"` or `group = ".." name = ".."`,
   NOT on the alias name. The alias can be anything (`appcompat`, `androidx-appcompat`, `androidx_appcompat`, `support-appcompat`, ...).
3. A `[bundles]` entry that already includes it.
4. A `platform(...)`/BOM that already controls it.
5. Another module the app module already depends on with `api` (rare: then it is available, do not add it again).

**Step 3. Decide per case.**

| Situation | What to do |
|---|---|
| Already in the module `build.gradle(.kts)` (literal or `libs.` reference), and the alias exists in the catalog | Do nothing. Do not add it twice. |
| In the catalog `[libraries]` under any alias, but NOT used in the module | Reuse that alias. Add only the `implementation(libs.<accessor>)` line to the module. Do NOT add a second catalog entry. |
| NOT in the catalog, project uses a catalog | Add the catalog entry first (Step 4), then the module line using the new alias. Both are required. |
| NOT anywhere, project has NO catalog | Add one literal line to the module `dependencies { }`. |
| Module already has a literal line, project uses a catalog | Keep the literal line. Do not migrate it. |
| Already present with a different version | Keep the client's version. Do not downgrade/upgrade. Only for the SDK: if `threeds-sdk` exists with another version, keep it and list it in the final report. |
| Module `build.gradle(.kts)` has a `libs.` reference but the catalog has NO such alias (the build is already broken) | Add the missing catalog entry for it (Step 4) with the version the module expects, or fix the reference to an alias that exists. Do not leave it unresolved. |

**Step 4. Add to the version catalog (only when the table says so).** Edit `libs.versions.toml` carefully:
- Keep all existing content. Do not reorder, reformat or delete anything. Add lines at the end of the right section only.
- Create a missing section header (`[versions]`, `[libraries]`) only if it does not exist yet. Keep TOML syntax valid.
- **Pick a unique alias.** Check that the alias (and its accessor) is not used by another entry. Alias `appcompat` and `androidx-appcompat`
  both become accessors (`libs.appcompat`, `libs.androidx.appcompat`). Dashes, underscores and dots all become dots in the accessor.
  An alias can also clash with a group: `androidx` and `androidx-appcompat` together can break the build. If a clash is possible, pick another alias.
- Prefer a version reference. If a `[versions]` key for the same library already exists (for example `appcompat = "1.6.1"`), reuse it
  with `version.ref`. Otherwise add a new key.

Example (names can differ, but keep this shape):
```toml
[versions]
appcompat = "1.6.1"
payuThreeds = "3.1.2"

[libraries]
androidx-appcompat = { group = "androidx.appcompat", name = "appcompat", version.ref = "appcompat" }
payu-threeds-sdk = { group = "in.payu", name = "threeds-sdk", version.ref = "payuThreeds" }
```
Module `build.gradle.kts`:
```kotlin
dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.payu.threeds.sdk)
}
```
Module `build.gradle` (Groovy): `implementation libs.androidx.appcompat` and `implementation libs.payu.threeds.sdk`.
If the project has NO catalog:
```kotlin
implementation("androidx.appcompat:appcompat:1.6.1")
implementation("in.payu:threeds-sdk:3.1.2")
```
```groovy
implementation 'androidx.appcompat:appcompat:1.6.1'
implementation 'in.payu:threeds-sdk:3.1.2'
```
- **AppCompat version when you must pick one:** `1.6.1` if `compileSdk >= 33`; `1.4.2` if `compileSdk` is lower (do not raise `compileSdk`).
- A version catalog under a custom name (for example `create("deps")`) means the accessor prefix is `deps.`, not `libs.`. Use the real prefix.

**Step 5. Verify by reading.** Do not run Gradle. The client presses **Sync Now** in Android Studio.
- Every `libs.xxx` you wrote in the module exists in the catalog `[libraries]`, spelled as the accessor expects.
- No dependency appears twice (module block or catalog).
- Every `version.ref` points to an existing `[versions]` key.
- The catalog still has valid TOML (quotes, `=`, braces).
- List in the final report each catalog and Gradle line you added.

### 2.3 Build settings to verify (edit if wrong; the client syncs in Android Studio)
- `minSdk` must be **23 or higher**.
- Java/Kotlin target `1.8` or higher (`compileOptions` and `kotlinOptions { jvmTarget }`).
- The activity that calls the SDK must extend `FragmentActivity` (`AppCompatActivity` is fine and is the usual case). The app theme must be an
  AppCompat/Material theme (`Theme.AppCompat.*` or `Theme.MaterialComponents.*`).

---
