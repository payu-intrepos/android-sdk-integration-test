Read this file only when SKILL.md tells you to. Do not open `templates/` or the copied Kotlin.

## 3. ANDROID MANIFEST

Add inside `<manifest>` (before `<application>`) if not already present:
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
<uses-permission android:name="android.permission.READ_PHONE_STATE" />
<uses-permission android:name="android.permission.RECEIVE_SMS" />
<uses-permission android:name="android.permission.SEND_SMS" />
```
- `RECEIVE_SMS` / `SEND_SMS` / `READ_PHONE_STATE` are used for OTP auto-read and SIM-based features. They are
  dangerous permissions. `AUTO_READ` is `true` by default, so the Activity requests them at runtime before
  starting the payment (added by default in 5.5b, explained in 5.6). If the user denies them, the flow still works (manual OTP entry).
- Play Store note (tell the client in the report): declaring `RECEIVE_SMS` / `SEND_SMS` triggers Google Play's SMS permission review.
  The client may remove it if `AUTO_READ` is set to `false` and the SDK does not need it (check the merged manifest).

**Manifest merge fix (REQUIRED).** Two SDK libraries declare the same `payu_sentry_package_name` meta-data
(`com.wibmo.threeds2.sdk` and `com.wibmo.tridentity.sdk`), so the manifest merger fails with:
```
Error: Attribute meta-data#payu_sentry_package_name@value value=(com.wibmo.threeds2.sdk) from [in.payu:threeds-helper-sdk:2.1.1] AndroidManifest.xml:41:13-51
  is also present at [in.payu:tridentity-sdk:2.1.2] AndroidManifest.xml:23:13-53 value=(com.wibmo.tridentity.sdk).
  Suggestion: add 'tools:replace="android:value"' to <meta-data> element at AndroidManifest.xml to override.
```
Fix: in the app's `AndroidManifest.xml`, add `xmlns:tools="http://schemas.android.com/tools"` to the `<manifest>` tag
(if missing) and add this inside `<application>`:
```xml
<meta-data
    android:name="payu_sentry_package_name"
    android:value="com.wibmo.threeds2.sdk"
    tools:replace="android:value" />
```
(This is needed for SDK 3.1.2. If the client uses another SDK version and the merge succeeds without it, skip it.)

Add this (MFA is always enabled):
```xml
<uses-permission android:name="android.permission.USE_BIOMETRIC" />
```

---
