Read this file only when SKILL.md tells you to. Do not open `templates/` or the copied Kotlin.

## 9. SWITCH LOCAL API TO S2S (do this only when the client asks)

`LocalPaymentApi` runs bin info, Initiate Payment, and Authorize inside the app. That is UAT only.
`S2SPaymentApi` is those same three calls on the client's server. The app sends the inputs and places the responses.
`PayU3DSFlow`, `PayU3DS2Manager`, `PayUUiCustomisation`, and `PArsMapper` stay.
The README section "Switch from the local API to S2S" has the same steps, so a person can do this by hand or by asking you.

Do this only when the client asks. Do not invent their URLs or JSON.

### 9.1 Keep these

| File | Why it stays |
|---|---|
| `PayU3DSFlow.kt` | Runs the steps. Handles challenge, cancel, MFA and errors. |
| `sdk/PayU3DS2Manager.kt` | The 3 SDK calls. |
| `log/PayULog.kt` | The one log tag. |
| `ui/customisation/PayUUiCustomisation.kt` | Mandatory SDK screen styling. Not related to the backend. |
| `api/interfaces/` | `PaymentApi` and `PaymentApiCallback`. |
| `model/` | `Order`, `CardInput`, `BinResult`. |
| `mapper/PArsMapper.kt` | `PArsMapper.fromJson` (PayU `post_to_bank` JSON to `PArsResponse`). |
| `api/s2s/S2SPaymentApi.kt` | The file the client fills. |
| `config/PayUSettings.kt` | Merchant key, merchant name, switches. Delete the UAT block (9.3). |
| `ui/PayUDefaultUi.kt` | Optional. The client may pass their own `Listener`. |

### 9.2 Fill the plug

Open `api/s2s/S2SPaymentApi.kt`. Each method has a `SEND` comment and a `PLACE` line.

1. `binInfo`. Send `card.cardNumber` (or the first 6-8 digits if PayU confirms Bin Info accepts that). Place `callback.onSuccess(BinResult(cardType, messageVersion))`. `cardType` is `VISA` or `MAST`. `messageVersion` must start with `2.`.
2. `initiatePayment`. Send `order.txnId`, `order.amount`, the card fields, `bin.messageVersion`, and `pArq` fields `sdkAppID`, `sdkEncData`, `sdkTransID`, `sdkReferenceNumber`, `mfaVersion`, `crv`, `kty`, `x`, `y`. The server calls PayU `_payment` and returns the `post_to_bank` object with PayU's keys unchanged. Place `callback.onSuccess(PArsMapper.fromJson(postToBank))`.
3. `authorize`. Send `order.txnId`. The server calls Authorize Transaction once, with the key, txnId and amount it stored at initiate. Place `callback.onSuccess(rawResponseText)`.

Use the HTTP stack the app already has. Deliver `onSuccess` and `onError` on the main thread.
Delete the `place your server response here` line in each method you fill.
If a method is still a placeholder, stop this section and tell the client which method is empty. Do not delete `LocalPaymentApi` while a placeholder remains, or UAT and S2S both stop working.

Server rules (for the server, not for more app code):
- Salt and hashes never leave the server.
- The amount used at authorize is the amount stored with the order, not a new value from the app.
- The final order status comes from PayU (verify payment API or webhook).
- Do not log card number or CVV. Card data on the server is in PCI DSS scope.
- HTTPS only. Authenticate the app user.
- Hash rule, same as UAT: SHA-512 of `hashString + salt + postSalt` when `postSalt` is present. `lookup_api_hash` is HMAC-SHA1 of `hashString` with the merchant secret key.
- Device fields the server must send on `_payment`, same as `LocalPaymentApi.applyPArq`: `sdkInfo` (`sdkEncData`, `sdkAppID`, `sdkReferenceNumber`, `sdkTransID`, `sdkMaxTimeout`, `mfaVersion`), `sdkEphemPubKey` (`crv`, `kty`, `x`, `y`), `sdkInterface` `"03"`, `sdkUiType` `"05","01","02","03","04"`.

### 9.3 Point the Activity at S2S, then delete the local API

Do this only after 9.2 has no remaining placeholder.

In the Activity, change only the backend line, and its import (`com.yourcompany.yourapp.payment.api.local.LocalPaymentApi` becomes `com.yourcompany.yourapp.payment.api.s2s.S2SPaymentApi`):

```kotlin
backend = S2SPaymentApi()
```

Start a payment with the order the server created (delete the `= PayUSettings.newUatOrder()` default on `PayU3DSFlow.start`):

```kotlin
flow.start(yourCard, Order(txnId = txnId, amount = amount, requestId = requestId))   // import com.yourcompany.yourapp.payment.model.Order
```

Then delete:
- The whole `api/local/` folder (`LocalPaymentApi.kt` and `HashGenerationUtils.kt`)
- In `PayUSettings`: from `PRODUCT_INFO` through `UAT_TEST_CARD_EXPIRY_YEAR`, plus `newUatOrder()`, `uatTestCard()`, and those names inside `missingValues()`
- The `PayUDefaultUi.addTestPayButton(...)` line
- Change the Activity's `withPermissions { flow.start(PayUSettings.uatTestCard()) }` to `withPermissions { flow.start(yourCard, order) }` with the server's order. `uatTestCard()` no longer exists.

Set `IS_PRODUCTION = true` and `BLOCK_ON_HIGH_SEVERITY_WARNING = true` when the server talks to production PayU.
Check the app source: no salt, no `HashGenerationUtils`, no `PaymentParams`, no `payu.in` URL.
Test the same card on UAT through the server before going live.
