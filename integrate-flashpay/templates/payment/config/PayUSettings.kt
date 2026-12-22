package com.yourcompany.yourapp.payment.config

import com.yourcompany.yourapp.payment.model.CardInput
import com.yourcompany.yourapp.payment.model.Order
import java.util.UUID

/** Every client value in ONE place. */
object PayUSettings {

    // ---- TODO(CLIENT): fill these. Strings that still start with "ENTER_" stop the flow at runtime. ----
    const val MERCHANT_KEY = "ENTER_MERCHANT_KEY_HERE"
    const val MERCHANT_NAME = "ENTER_MERCHANT_NAME_HERE"      // shown on the challenge screen
    const val AMOUNT = "ENTER_AMOUNT_HERE"                    // e.g. "10.00"

    // ---- UAT MODE ONLY (LocalPaymentApi). Delete this block when you move to S2S (Section 9). ----
    const val PRODUCT_INFO = "ENTER_PRODUCT_INFO_HERE"
    const val FIRST_NAME = "ENTER_FIRST_NAME_HERE"
    const val EMAIL = "ENTER_EMAIL_HERE"
    const val SUCCESS_URL = "ENTER_SUCCESS_URL_HERE"
    const val FAILURE_URL = "ENTER_FAILURE_URL_HERE"
    /** UAT salt. NEVER put a production salt in the app. */
    const val UAT_SALT = "ENTER_UAT_SALT_HERE"
    /** Merchant secret key, used only for the `lookup_api_hash` (HMAC-SHA1). UAT only. */
    const val UAT_MERCHANT_SECRET_KEY = "ENTER_UAT_MERCHANT_SECRET_KEY_HERE"
    /** UAT test card, used by the test Pay button when the client has no card form yet. Use a card PayU gave you for UAT. */
    const val UAT_TEST_CARD_NUMBER = "ENTER_UAT_TEST_CARD_NUMBER_HERE"
    const val UAT_TEST_CARD_CVV = "ENTER_UAT_TEST_CARD_CVV_HERE"
    const val UAT_TEST_CARD_EXPIRY_MONTH = "ENTER_UAT_TEST_CARD_EXPIRY_MONTH_HERE"   // "MM"
    const val UAT_TEST_CARD_EXPIRY_YEAR = "ENTER_UAT_TEST_CARD_EXPIRY_YEAR_HERE"     // "YYYY"

    // ---- Switches with safe UAT defaults. Not placeholders. ----
    const val IS_PRODUCTION = false            // false = UAT/sandbox. LocalPaymentApi refuses to run when true.
    const val IS_SI = false                    // true for SI (standing instruction) cards
    const val FALLBACK_3DS1 = false
    const val AUTHENTICATE_ONLY = false
    const val AUTO_READ = true                 // OTP auto-read. Needs the runtime permissions in 5.5b (added by default)
    const val AUTO_SUBMIT = false              // Keep false: the user can read the details on the challenge page before submitting
    const val ENABLE_CUSTOMIZED_OTP_UI_FLOW = true   // true: the challenge page uses the texts from ACSContentConfig (5.2)
    const val ENABLE_TXN_TIMEOUT_TIMER = false // true: shows the timer on the challenge page
    const val HIDE_INITIAL_LOADER = false
    /** Optional, e.g. arrayListOf("04") for OTP only. null = SDK default. */
    val SUPPORTED_UI_MODE: ArrayList<String>? = null
    /**
     * Device security warnings (SW01 rooted, SW03 emulator, ...). UAT: false (emulators are normal in UAT).
     * PRODUCTION: set true, or apply the client's own risk policy.
     */
    const val BLOCK_ON_HIGH_SEVERITY_WARNING = false

    /** What the Order is in UAT mode. In S2S mode the order (txnId, amount, requestId) comes from the client's server. */
    fun newUatOrder() = Order(
        txnId = System.currentTimeMillis().toString(),   // unique per attempt
        amount = AMOUNT,
        requestId = UUID.randomUUID().toString()          // non-empty, unique per attempt
    )

    fun uatTestCard() = CardInput(UAT_TEST_CARD_NUMBER, UAT_TEST_CARD_CVV, UAT_TEST_CARD_EXPIRY_MONTH, UAT_TEST_CARD_EXPIRY_YEAR)

    /** Names of values that still hold an "ENTER_..._HERE" placeholder. Empty = ready. */
    fun missingValues(): List<String> = listOf(
        "MERCHANT_KEY" to MERCHANT_KEY, "MERCHANT_NAME" to MERCHANT_NAME, "AMOUNT" to AMOUNT,
        "PRODUCT_INFO" to PRODUCT_INFO, "FIRST_NAME" to FIRST_NAME, "EMAIL" to EMAIL,
        "SUCCESS_URL" to SUCCESS_URL, "FAILURE_URL" to FAILURE_URL,
        "UAT_SALT" to UAT_SALT, "UAT_MERCHANT_SECRET_KEY" to UAT_MERCHANT_SECRET_KEY,
        "UAT_TEST_CARD_NUMBER" to UAT_TEST_CARD_NUMBER, "UAT_TEST_CARD_CVV" to UAT_TEST_CARD_CVV,
        "UAT_TEST_CARD_EXPIRY_MONTH" to UAT_TEST_CARD_EXPIRY_MONTH, "UAT_TEST_CARD_EXPIRY_YEAR" to UAT_TEST_CARD_EXPIRY_YEAR
    ).filter { it.second.startsWith("ENTER_") }.map { it.first }
}
