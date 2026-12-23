---
name: integrate-flashpay
description: >-
  Integrates the PayU 3DS2 Android SDK (decoupled UAT flow) into the open
  Android app, end to end. Use when the user invokes /integrate-flashpay or
  asks to integrate Flashpay or PayU 3DS2.
disable-model-invocation: true
---

# Integrate Flashpay (PayU 3DS2, decoupled, UAT)

Integrate the PayU 3DS2 Android SDK into the Android app open in the workspace. The payment Kotlin is copied from `templates/payment/` and the package name is rewritten by a script. The flow is unchanged: initialise, bin info, device details, Initiate Payment, challenge when `threeDSTransStatus` is `C`, then Authorize.

## Do not read the Kotlin

Do not Read, cat, head, or open anything under `templates/` or the copied `payment/**/*.kt` files. Do not retype those files. Do not open `PayU3DS2Integration-DeCoupled.md`.

Scripts (next to this skill, usually `~/.cursor/skills/integrate-flashpay/scripts/`):

- `copy-payment-sources.sh <source-root> <app.package>` copies the files. Their text still says `com.yourcompany.yourapp`.
- `rename-payment-packages.sh <payment-dir> <app.package>` rewrites that placeholder. Run it only after Gradle, the manifest, and the Activity are done. Its stdout is the check. If it prints `placeholder remaining: 0`, do not open the files.

Read only these, and only at the step named:

- [references/gradle.md](references/gradle.md) while editing Gradle
- [references/manifest.md](references/manifest.md) while editing the manifest
- [references/activity.md](references/activity.md) while choosing and wiring the one host screen
- [references/s2s.md](references/s2s.md) only when the user asks for Section 9 or S2S
- [references/sdk-api.md](references/sdk-api.md) only when the user reports a PayU SDK symbol error after they sync

## Rules

1. Work in the open Android application module (the one with the launcher Activity). If this workspace is not an Android app, stop.
2. If `PayU3DSFlow.kt` already exists under that module, stop and say Flashpay is already integrated. Continue only when the user asks to redo it.
3. Kotlin module required. If the module cannot compile Kotlin, stop and say so. Do not translate the templates into Java.
4. Do not remove or rewrite the app's existing code except the lines this skill names.
5. Leave every `ENTER_..._HERE` value as it is. Do not ask for the merchant key, salt, secret, or card, and do not type those into code.
6. Do not change a switch default in `PayUSettings` unless the user asked.
7. Wire exactly one host, using `activity.md`. If the user names a Fragment or an Activity, wire only that class and do not edit any other screen. If they do not name a Fragment or an Activity, and they name a call site (a file path, a composable, a button, or a pasted click to replace), wire that call site as `activity.md` describes. Do not create `PaymentActivity`. If they name nothing, do not edit `MainActivity`. Create `PaymentFragment` and `PaymentActivity` in the `payment` package instead. `MainActivity` is edited only when the user named `MainActivity`, or when the named call site is hosted by `MainActivity`.
8. The screen that starts payment must end up with a `FragmentActivity`. `PayUDefaultUi` needs an `AppCompatActivity`. The host constructs `LocalPaymentApi` and must not import SDK, hash, or `PaymentParams` classes.
9. `minSdk` must be 23 or higher. Raise it to 23 when it is lower. Do not raise `compileSdk`.
10. Add `in.payu:threeds-sdk:3.1.2` and the PayU maven repo as `gradle.md` describes. Add AppCompat only when it is missing. Do not add any other `in.payu` artifact. Shared edits outside the module are allowed only for that maven repo and for missing version-catalog entries.
11. Skip S2S unless the user asks. `LocalPaymentApi` stays wired.
12. Do not run Gradle. Do not run `./gradlew`, `gradlew.bat`, or any sync, refresh, assemble, install, lint, or test task. After the files are saved, tell the user to press **Sync Now** in Android Studio.

## Steps

1. Detect the app module and `<app.package>` from the module `namespace` (or the launcher Activity's `package` line). Do not edit the launcher. Detect `minSdk`, Kotlin, and whether dependencies use a version catalog. The source root is the `java` or `kotlin` directory that contains that package (for `com.acme.shop` under `app/src/main/java/...`, the source root is `app/src/main/java`). From the user message, decide the one host in `activity.md`: a named Fragment, a named Activity, a named call site that is not a Fragment or an Activity, or neither.
2. Run `copy-payment-sources.sh <source-root> <app.package>`. Expect 15 files. The destination ends in `/payment`.
3. Read `gradle.md` and apply it. Then read `manifest.md` and apply it. When no Fragment, Activity, or call site was named, also register `PaymentActivity` as `activity.md` describes. Do not add a second launcher.
4. Read `activity.md` and wire the one host. A named Fragment or Activity is edited in place. A named call site is wired on the Activity that shows it, and only the lines the user pointed at are replaced. When nothing was named, write `PaymentFragment.kt` and `PaymentActivity.kt` into the copied `payment/` directory with the placeholder package `com.yourcompany.yourapp`. Do not open the other copied Kotlin. The placeholder stays until the next step.
5. Run `rename-payment-packages.sh <payment-dir> <app.package>`. This is the package rewrite for every pasted file. Do not edit those files yourself.
6. Stop. Do not run Gradle. Tell the user to press **Sync Now** in Android Studio.

## When the user asks for S2S

Read `s2s.md` and follow it. You may open `api/s2s/S2SPaymentApi.kt` then. Do not invent server URLs or JSON. Do not delete `api/local/` while that file still contains `place your server response here`.

## Report

Reply with:

1. Files created or changed, the package you detected, and the one screen that hosts the flow. If you created `PaymentActivity`, say it is not the launcher and the existing screens were not modified. Include `startActivity(Intent(context, PaymentActivity::class.java))`. If you wired a named call site, name that click and the Activity that owns the flow. Do not include that `startActivity` line unless you created `PaymentActivity`.
2. Language, `minSdk`, and the module.
3. Any `TODO(CLIENT)` still open.
4. This sentence: Open `PayUSettings.kt` and replace every `ENTER_..._HERE` value (merchant key, merchant name, amount, UAT txn data, return URLs, UAT salt, UAT merchant secret key, UAT test card). Then run the app and tap the 'Pay with PayU (UAT)' button to test the full flow. The project compiles with the placeholders. The flow stops at runtime and lists any value you forgot.
5. This sentence: This build uses the local API (`LocalPaymentApi`) and works on UAT only. The UAT salt is in the app on purpose, for testing. `S2SPaymentApi.kt` is already in the project and is not wired yet. To move bin info, Initiate Payment, and Authorize to your server, follow Section 9 or the README section 'Switch from the local API to S2S'. Never ship a salt in the app.
6. This sentence: Press **Sync Now** in Android Studio. I did not run Gradle, and I did not install or run the app.
7. This sentence: Please review the changes once on your own as well.
