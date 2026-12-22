Read this file only when SKILL.md tells you to. Do not open `templates/` or the copied Kotlin.

## 6. SDK API REFERENCE (exact signatures)

```kotlin
object PayU3DS2 {
    @JvmStatic fun initialise(key: String, requestId: String, activity: Activity, config: PayU3DS2Config): PayU3DS2Response
    @JvmStatic fun cardBinInfo(cardBinInfoRequest: CardBinInfoRequest, callback: PayU3DS2Callback)   // UAT mode only (LocalPaymentApi)
    @JvmStatic fun extractDeviceDetails(cardData: CardData): PayU3DS2Response
    @JvmStatic fun initiateChallenge(activity: Activity, challengeParameter: ChallengeParameter, listener: PayU3DS2BaseCallback)
    @JvmStatic fun initiateChallengeWithMFA(activity: Activity, challengeParameter: ChallengeParameter, callback: PayU3DS2MFACallback)
}
data class PayU3DS2Response(val status: Int, val errorMessage: String?, val result: Any?)   // status 0 = OK, else error
// initialise: result = list of PayU3DS2DeviceWarning (id, message, severity LOW/MEDIUM/HIGH)
data class PArqResponse(sdkAppID, sdkEncData, crv, kty, x, y, sdkTransID, sdkReferenceNumber, mfaVersion: String)
enum class CardScheme { VISA, MASTERCARD }
data class CardData(cardScheme: CardScheme, threeDSVersion: String?)
data class CardBinInfoRequest(cardDetails: String, isSI: Boolean)       // cardDetails = card number or token
class BinInfoResponse { issuingBank, bin, category, cardType, isDomestic, isAtmPinCard, isSiSupported, isOtpOnTheFly, messageVersion, oobEligible }
data class ChallengeParameter(acsSignedContent, acsRefNumber, acsTransactionID, threeDSServerTransactionID: String, payU3DS2MfaParam: PayU3DS2MFAParam? = null)
interface PayU3DS2BaseCallback { fun onSuccess(response: Any); fun onError(errorCode: Int, errorMessage: String); fun onStatusUpdate(response: JSONObject) /* default no-op */ }
interface PayU3DS2MFACallback : PayU3DS2BaseCallback { fun mfaRegistrationStatus(response: Any?) }
interface PayU3DS2Callback : PayU3DS2BaseCallback { fun generateHash(map: HashMap<String, String>, hashGenerationListener: PayUHashGeneratedListener) }
data class PayU3DS2MFAResponse(type: PayU3DS2MFARequestType, status: PayU3DS2MFAStatus, message: String?, timeout: Int?, deregistrationType: PayU3DSDeregisterType?)
enum class PayU3DS2MFARequestType { REGISTRATION, DEREGISTRATION }
enum class PayU3DS2MFAStatus { INITIATED, SUCCESS, FAILED }
```
Rules:
- `initialise` first, for every payment attempt, with a fresh `requestId`. Calling the other methods before it returns the error
  "SDK not initialized, please call initialise method first".
- `initialise` returns status 1 when `key` or `requestId` is empty.
- `extractDeviceDetails` returns status 1 when scheme or version is null, or the scheme is not VISA/MASTERCARD.
  Call it after the bin info result and after `initialise` (the device details belong to one transaction).
- `initiateChallenge*` must be called with an `Activity` (not Application context), and it must be a `FragmentActivity` (an `AppCompatActivity` is one).
- Challenge success: the callback `response` is a `HashMap<String, Any>`; `response["transactionStatus"] == "Y"` means success.
  For MFA, registration status arrives in `mfaRegistrationStatus` (`PayU3DS2MFAResponse`).
- `messageVersion`: starts with `2.` -> 3DS2; starts with `1.` -> 3DS1.
- 3DS device warnings in `initialise` result: `SW01` rooted device (High), `SW02` SDK integrity tampered (High),
  `SW03` emulator / untrusted environment (High), `SW04` debuggable app with debugger (Medium), `SW05` OS not supported (High).
  `PayU3DS2Manager` logs them, and blocks on High severity when `PayUSettings.BLOCK_ON_HIGH_SEVERITY_WARNING = true` (set it for production).

SDK status and error codes:

| Public function | Codes | Meaning |
|---|---|---|
| `initialise` | `0`, `1` | `0` = Success. `1` = Fail / invalid params. |
| `extractDeviceDetails` | `0`, `1` | `0` = Success. `1` = Fail / invalid params (card scheme, version, input or runtime issues). Also: "Error while creating transaction to generate device details, please try again". |
| `cardBinInfo` (`onError`) | `1`, `101`, `102`, `105`, `106`, `108`, `109`, `500`, `504` | `1` = Fail / invalid params. `101` = Card details null or empty. `102` = Merchant key null or empty. `105` = Hash is null. `106` = Card not supported on 3DS 2.0 flow. `108` = Hash incorrect. `109` = Invalid ACS UI type. `500` = Something went wrong. `504` = Gateway timeout. |
| `initiateChallenge` / `initiateChallengeWithMFA` (`onError`) | `1`, `2`, `3`, `4`, `5`, `6`, `33` | `1` = Fail / invalid params. `2` = Error while creating transaction to generate device details, please try again. `3` = Timeout. `4` = Challenge protocol error. `5` = User cancelled the transaction. `6` = Runtime error. `33` = MFA transaction error. |
| MFA registration | n/a | `status = FAILED` with a dynamic `message` (e.g. "MFA Registration failed", "Client Id cannot be null", "Registration cancelled by the user"). |
| MFA deregistration | n/a | `status = SUCCESS/FAILED` with a message, e.g. "Device deregistered due to sim movement detection", "...Malware Detection", "...Device Rooting(JailBreak) detection", "Biometric authentication disabled by user. Please re-register to continue payments without OTP". |

Show the error message to the user and let them retry (restart from `initialise`). Code `5` is a user cancel, not a bug.

---

### Reading the logs
Filter logcat on **`PayU3DS2`** (the one tag of the whole integration, `PayULog.TAG`). Every line starts with the class name in brackets, for example `[PayU3DSFlow]`. The flow prints one line per step, never any card data:
```
[start] txnId=...
[1] initialise ok
[2] binInfo ok cardType=... messageVersion=...
[3] extractDeviceDetails ok
[4] initiatePayment ok threeDSTransStatus=... reason=...
[5] challenge result: Authenticated | NotAuthenticated | Error | MfaRegistrationInitiated | MfaFinished
[6] authorize start / authorize ok (response length N)
[fail] <message>
```
The last `[n]` line shows where a run stopped. `[4]` shows `threeDSTransStatus`: `C` means a challenge is expected.
The other classes log under the same tag with their own prefix: `[PayU3DS2Manager]` (initialise / extractDeviceDetails / challenge status, `3DS warning ...`), `[LocalPaymentApi]` (each API call and its HTTP status), `[S2SPaymentApi]`, `[PArsMapper]` and `[PayUDefaultUi]`.
To see only this integration: `adb logcat -s PayU3DS2`.

**SDK log lines that are NOT errors (ignore them).** They come from inside the SDK, not from this guide's code, and appear on every run, even before any payment:
- `TAG ... getKeys:Exception ... cannot be cast to ... KeyStore.SecretKeyEntry`, `TAG ... createKey:Exception Not initialized` and `EncryptionUtils ... Empty encrypted data`: the SDK's local key storage finds no key and logs it.
- `kibana log onResponse true`: the SDK's analytics upload.
- `okhttp.OkHttpClient ... A connection to https://info.payu.in/ was leaked`: the SDK's own HTTP client does not close a response. It is a warning. Report it to the SDK team, the app cannot fix it.
- `PaymentPostParams ... PaymenMode =CC`: the SDK helper building the `_payment` request. It shows step [4] started.
- `WindowOnBackDispatcher`, `InsetsController`, `ImeTracker`: Android window and keyboard messages.
- `Installing profile for <package>`: Android installing the baseline profile.

Treat a line as a real problem only when it is a `PayU3DSFlow` `[fail]` line, a `challenge error` line, or a message the app shows to the user.
Exception: if biometric registration (MFA) fails and the key-storage lines are the only clue, send the full log to the SDK team.

---
