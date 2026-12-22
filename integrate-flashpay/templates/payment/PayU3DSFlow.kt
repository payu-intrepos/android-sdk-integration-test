package com.yourcompany.yourapp.payment

import androidx.fragment.app.FragmentActivity
import com.payu.threedsbase.data.apiResponse.PArsResponse
import com.yourcompany.yourapp.payment.api.interfaces.PaymentApi
import com.yourcompany.yourapp.payment.api.interfaces.PaymentApiCallback
import com.yourcompany.yourapp.payment.config.PayUSettings
import com.yourcompany.yourapp.payment.log.PayULog
import com.yourcompany.yourapp.payment.model.BinResult
import com.yourcompany.yourapp.payment.model.CardInput
import com.yourcompany.yourapp.payment.model.Order
import com.yourcompany.yourapp.payment.sdk.PayU3DS2Manager

/**
 * The whole decoupled flow: initialise -> bin info -> device details -> initiate payment -> (challenge) -> authorize.
 * Create it once per Activity. Call start() for each payment attempt and release() in onDestroy.
 * All Listener methods run on the MAIN thread.
 */
class PayU3DSFlow(
    private val activity: FragmentActivity,
    private val backend: PaymentApi,
    private val listener: Listener
) {

    interface Listener {
        /** Show or hide your loader. Hidden while the SDK challenge UI is on screen. */
        fun onLoading(show: Boolean)
        /** Info only (for example the MFA registration outcome). The flow continues. */
        fun onMessage(message: String)
        /** The attempt ended without a result (error, cancel, not authenticated). */
        fun onFailure(message: String)
        /** The Authorize API answered. `response` = raw response text. Parse `status` yourself. */
        fun onResult(response: String)
    }

    // Progress log through the common tag. Filter logcat on "PayU3DS2". Never log card data, hashes or raw responses.
    private fun log(msg: String) = PayULog.d("[PayU3DSFlow] $msg")

    // State. Read and written on the MAIN thread only.
    private var released = false
    private var inProgress = false
    private var authorizeStarted = false
    private var mfaPending = false
    private var authResult: String? = null
    private var resultShown = false

    /**
     * Start one payment attempt.
     * @param order UAT mode: the default (PayUSettings.newUatOrder()). S2S mode: the order your server created.
     */
    fun start(card: CardInput, order: Order = PayUSettings.newUatOrder()) {
        if (released || inProgress) return   // ignores a double tap
        val missing = PayUSettings.missingValues()
        if (missing.isNotEmpty()) {
            log("[start] blocked, unfilled PayUSettings values: ${missing.joinToString()}")
            listener.onFailure("Fill these values in PayUSettings first: ${missing.joinToString()}")
            return
        }
        inProgress = true
        authorizeStarted = false
        mfaPending = false
        authResult = null
        resultShown = false
        listener.onLoading(true)
        log("[start] txnId=${order.txnId}")

        // [1] SDK: initialise
        val initError = PayU3DS2Manager.initialise(activity, order)
        if (initError != null) {
            fail(initError)
            return
        }
        log("[1] initialise ok")

        // [2] BACKEND: bin info
        backend.binInfo(card, object : PaymentApiCallback<BinResult> {
            override fun onSuccess(result: BinResult) {
                log("[2] binInfo ok cardType=${result.cardType} messageVersion=${result.messageVersion}")
                onBinInfo(order, card, result)
            }
            override fun onError(code: Int, message: String) = fail("cardBinInfo $code: $message")
        })
    }

    /** Call from the Activity's onDestroy. Stops all further callbacks to the listener. */
    fun release() {
        released = true
        listener.onLoading(false)
    }

    private fun onBinInfo(order: Order, card: CardInput, bin: BinResult) {
        if (!alive()) return
        if (bin.messageVersion?.startsWith("2.") != true) {
            fail("Card is not supported on 3DS 2.0 (version: ${bin.messageVersion})")
            return
        }
        try {
            // [3] SDK: device details (PArq)
            val pArq = PayU3DS2Manager.extractDeviceDetails(bin)
            log("[3] extractDeviceDetails ok")

            // [4] BACKEND: Initiate Payment
            backend.initiatePayment(order, card, bin, pArq, object : PaymentApiCallback<PArsResponse> {
                override fun onSuccess(result: PArsResponse) {
                    log("[4] initiatePayment ok threeDSTransStatus=${result.threeDSTransStatus} reason=${result.threeDSTransStatusReason}")
                    handlePArs(order, result)
                }
                override fun onError(code: Int, message: String) = fail("InitiatePayment $code: $message")
            })
        } catch (e: Exception) {
            fail(e.message ?: "Payment failed")
        }
    }

    // [5] challenge decision
    private fun handlePArs(order: Order, pArs: PArsResponse) {
        if (!alive()) return
        when (pArs.threeDSTransStatus) {
            "C" -> {
                listener.onLoading(false)   // the SDK shows its own UI; our loader must not cover it
                PayU3DS2Manager.startChallenge(activity, pArs) { r ->
                    activity.runOnUiThread { handleChallengeResult(order, r) }   // SDK callbacks can be off the UI thread
                }
            }
            "Y", "A" -> authorize(order)   // frictionless: no challenge
            else -> fail("Authentication failed. Status: ${pArs.threeDSTransStatus}")
        }
    }

    private fun handleChallengeResult(order: Order, r: PayU3DS2Manager.ChallengeResult) {
        log("[5] challenge result: ${r.javaClass.simpleName}")
        if (!alive()) return
        when (r) {
            is PayU3DS2Manager.ChallengeResult.Authenticated -> authorize(order)
            is PayU3DS2Manager.ChallengeResult.NotAuthenticated -> fail("Challenge not successful: ${r.raw}")
            is PayU3DS2Manager.ChallengeResult.Error ->
                if (r.code == 5) fail("Payment cancelled") else fail("Challenge error ${r.code}: ${r.message}")
            is PayU3DS2Manager.ChallengeResult.MfaRegistrationInitiated -> {
                mfaPending = true
                authorize(order)   // no-op if authorize already started
            }
            is PayU3DS2Manager.ChallengeResult.MfaFinished -> {
                mfaPending = false
                val what = if (r.isRegistration) "registration" else "deregistration"
                listener.onMessage(
                    if (r.success) "Biometric $what successful" else "Biometric $what failed: ${r.message ?: ""}"
                )
                finishIfReady()   // show the payment result even when MFA failed: the payment already went through
            }
        }
    }

    // [6] BACKEND: Authorize Transaction. Runs at most once per attempt.
    private fun authorize(order: Order) {
        if (authorizeStarted) return
        authorizeStarted = true
        log("[6] authorize start")
//        listener.onLoading(true)
        backend.authorize(order, object : PaymentApiCallback<String> {
            override fun onSuccess(result: String) {
                log("[6] authorize ok (response length ${result.length})")
                if (!alive()) return
                authResult = result
                finishIfReady()   // waits while MFA registration is still running
            }
            override fun onError(code: Int, message: String) = fail("Authorize $code: $message")
        })
    }

    private fun finishIfReady() {
        val result = authResult ?: return
        if (mfaPending || resultShown) return
        resultShown = true
        inProgress = false
        listener.onLoading(false)
        listener.onResult(result)
    }

    private fun fail(message: String) {
        log("[fail] $message")
        if (!alive()) return
        inProgress = false
        listener.onLoading(false)
        listener.onFailure(message)
    }

    private fun alive() = !released && !activity.isFinishing && !activity.isDestroyed
}
