package com.yourcompany.yourapp.payment.sdk

import android.app.Activity
import androidx.fragment.app.FragmentActivity
import com.payu.threeDS2.PayU3DS2
import com.payu.threeDS2.config.PayU3DS2Config
import com.payu.threedsbase.config.PayU3DS2MFAResponse
import com.payu.threedsbase.constants.APIConstants
import com.payu.threedsbase.data.CardData
import com.payu.threedsbase.data.ChallengeParameter
import com.payu.threedsbase.data.PArqResponse
import com.payu.threedsbase.data.PayU3DS2DeviceWarning
import com.payu.threedsbase.data.apiResponse.PArsResponse
import com.payu.threedsbase.enums.CardScheme
import com.payu.threedsbase.enums.PayU3DS2MFARequestType
import com.payu.threedsbase.enums.PayU3DS2MFAStatus
import com.payu.threedsbase.interfaces.listeners.PayU3DS2MFACallback
import com.yourcompany.yourapp.payment.config.PayUSettings
import com.yourcompany.yourapp.payment.log.PayULog
import com.yourcompany.yourapp.payment.ui.customisation.PayUUiCustomisation
import com.yourcompany.yourapp.payment.model.BinResult
import com.yourcompany.yourapp.payment.model.Order

/**
 * Wraps the 3 SDK entry points of the decoupled flow:
 * initialise() -> extractDeviceDetails() -> startChallenge().
 * Bin info, Initiate Payment and Authorize are NOT here: they are in PaymentApi.
 */
object PayU3DS2Manager {

    /** Result of a challenge, delivered to the caller. */
    sealed class ChallengeResult {
        /** Challenge finished and the transaction status is "Y". Continue to authorize. */
        object Authenticated : ChallengeResult()
        /** Challenge finished but the status is not "Y". */
        data class NotAuthenticated(val raw: String) : ChallengeResult()
        /** Code 5 = the user cancelled. Not a bug. */
        data class Error(val code: Int, val message: String) : ChallengeResult()
        /** Biometric registration started. Authorize can proceed. */
        object MfaRegistrationInitiated : ChallengeResult()
        /** Biometric registration or deregistration finished (success or failure). */
        data class MfaFinished(val isRegistration: Boolean, val success: Boolean, val message: String?) : ChallengeResult()
    }

    // ---------------------------------------------------------------- 1. INITIALISE
    /**
     * Call at the start of EVERY payment attempt.
     * @return null when OK, otherwise the error message to show.
     */
    fun initialise(activity: Activity, order: Order): String? {
        // The SDK needs a FragmentActivity (AppCompatActivity is one). Check first to avoid a crash.
        PayULog.d("[PayU3DS2Manager] initialise start, isProduction=${PayUSettings.IS_PRODUCTION}")
        if (activity !is FragmentActivity) {
            PayULog.e("[PayU3DS2Manager] initialise stopped: activity is not a FragmentActivity")
            return "Pass a FragmentActivity/AppCompatActivity to the PayU 3DS2 SDK, got ${activity.javaClass.name}"
        }
        val config = PayU3DS2Config().apply {
            isProduction = PayUSettings.IS_PRODUCTION
            fallback3DS1 = PayUSettings.FALLBACK_3DS1
            authenticateOnly = PayUSettings.AUTHENTICATE_ONLY
            autoRead = PayUSettings.AUTO_READ
            autoSubmit = PayUSettings.AUTO_SUBMIT
            PayUSettings.SUPPORTED_UI_MODE?.let { supportedUIMode = it }
            enableMFAViaBiometric = true   // MFA is always enabled: keep true
            merchantName = PayUSettings.MERCHANT_NAME
            amount = order.amount
            enableCustomizedOtpUIFlow = PayUSettings.ENABLE_CUSTOMIZED_OTP_UI_FLOW
            enableTxnTimeoutTimer = PayUSettings.ENABLE_TXN_TIMEOUT_TIMER
            hideInitialLoader = PayUSettings.HIDE_INITIAL_LOADER
            // Optional (leave commented unless the client asks):
            // bgGradientColor = "#FF5733"
            // continueButtonTitle = "Continue"
            // merchantAutoInvokeBiometricTime = 10.0
            // ENABLE_CUSTOMIZED_OTP_UI_FLOW = true by default, so this block is active. Change the texts to the client's wording.
            // If the client sets that switch to false, comment this block out.
            acsContentConfig = com.payu.threeDS2.config.ACSContentConfig().apply {
                otpContent = "Enter the OTP sent to your phone"
                submitButtonTitle = "Submit"
                resendButtonTitle = "Resend OTP"
                resendInfoContent = "Did not get the OTP?"
                maxResendInfoContent = "Maximum resend attempts reached"
            }
        }
        // MANDATORY. Styling lives in PayUUiCustomisation.kt (5.2a, Section 7). Never put styling code in this file.
        PayUUiCustomisation.apply(config)
        val response = PayU3DS2.initialise(PayUSettings.MERCHANT_KEY, order.requestId, activity, config)
        PayULog.d("[PayU3DS2Manager] initialise status=${response.status}")
        if (response.status != 0) {
            PayULog.e("[PayU3DS2Manager] initialise failed: ${response.errorMessage}")
            return response.errorMessage ?: "SDK initialisation failed"
        }
        // Security warnings (rooted device, emulator, debuggable app, ...).
        val warnings = (response.result as? List<*>)?.filterIsInstance<PayU3DS2DeviceWarning>().orEmpty()
        warnings.forEach { PayULog.w("[PayU3DS2Manager] 3DS warning ${it.id}: ${it.message} (${it.severity})") }
        if (PayUSettings.BLOCK_ON_HIGH_SEVERITY_WARNING) {
            warnings.firstOrNull { it.severity.toString().equals("HIGH", ignoreCase = true) }?.let {
                PayULog.e("[PayU3DS2Manager] blocked by high severity warning ${it.id}")
                return "Device not allowed (${it.id}): ${it.message}"
            }
        }
        return null
    }

    // ---------------------------------------------------------------- 2. DEVICE DETAILS (PArq data)
    /**
     * Call AFTER initialise and AFTER bin info succeeded, BEFORE Initiate Payment.
     * @return the PArq data, or throws IllegalStateException with the message to show.
     */
    fun extractDeviceDetails(bin: BinResult): PArqResponse {
        val scheme = when (bin.cardType) {
            "VISA" -> CardScheme.VISA
            "MAST" -> CardScheme.MASTERCARD
            else -> throw IllegalStateException("Card type ${bin.cardType} is not supported (only VISA and MASTERCARD)")
        }
        PayULog.d("[PayU3DS2Manager] extractDeviceDetails scheme=$scheme messageVersion=${bin.messageVersion}")
        val response = PayU3DS2.extractDeviceDetails(CardData(scheme, bin.messageVersion))
        PayULog.d("[PayU3DS2Manager] extractDeviceDetails status=${response.status}")
        if (response.status != 0 || response.result !is PArqResponse) {
            PayULog.e("[PayU3DS2Manager] extractDeviceDetails failed: ${response.errorMessage}")
            throw IllegalStateException(response.errorMessage ?: "Could not extract device details")
        }
        return response.result as PArqResponse
    }

    // ---------------------------------------------------------------- 3. CHALLENGE
    /**
     * Call ONLY when PArsResponse.threeDSTransStatus is "C".
     * MFA is always on; the MFA param is taken from the PArsResponse automatically.
     * `onResult` can run on a non-UI thread: the caller must switch to the UI thread.
     */
    fun startChallenge(activity: Activity, pArs: PArsResponse, onResult: (ChallengeResult) -> Unit) {
        val missing = listOf(
            "acsSignedContent" to pArs.acsSignedContent,
            "acsReferenceNumber" to pArs.acsReferenceNumber,
            "acsTransID" to pArs.acsTransID,
            "threeDSServerTransID" to pArs.threeDSServerTransID
        ).filter { it.second.isNullOrEmpty() }.map { it.first }
        if (missing.isNotEmpty()) {
            PayULog.e("[PayU3DS2Manager] startChallenge stopped, missing: ${missing.joinToString()}")
            onResult(ChallengeResult.Error(-1, "Initiate Payment response misses: ${missing.joinToString()}"))
            return
        }
        val challengeParameter = ChallengeParameter(
            pArs.acsSignedContent!!,
            pArs.acsReferenceNumber!!,
            pArs.acsTransID!!,
            pArs.threeDSServerTransID!!,
            pArs.payU3DS2MfaParam
        )

        PayULog.d("[PayU3DS2Manager] startChallenge, mfaParam=${pArs.payU3DS2MfaParam != null}")
        PayU3DS2.initiateChallengeWithMFA(activity, challengeParameter, object : PayU3DS2MFACallback {
            override fun onSuccess(response: Any) {
                PayULog.d("[PayU3DS2Manager] challenge onSuccess")
                onResult(mapSuccess(response))
            }

            override fun onError(errorCode: Int, errorMessage: String) {
                PayULog.e("[PayU3DS2Manager] challenge error $errorCode $errorMessage")
                onResult(ChallengeResult.Error(errorCode, errorMessage))
            }

            override fun mfaRegistrationStatus(response: Any?) {
                val mfa = response as? PayU3DS2MFAResponse ?: return
                val isRegistration = mfa.type == PayU3DS2MFARequestType.REGISTRATION
                PayULog.d("[PayU3DS2Manager] mfa ${mfa.type} status=${mfa.status}")
                when (mfa.status) {
                    PayU3DS2MFAStatus.INITIATED ->
                        if (isRegistration) onResult(ChallengeResult.MfaRegistrationInitiated)
                        else PayULog.d("[PayU3DS2Manager] deregistration initiated")
                    PayU3DS2MFAStatus.SUCCESS ->
                        onResult(ChallengeResult.MfaFinished(isRegistration, true, mfa.message))
                    PayU3DS2MFAStatus.FAILED ->
                        onResult(ChallengeResult.MfaFinished(isRegistration, false, mfa.message))
                }
            }
        })
    }

    /** The SDK returns a HashMap; the key "transactionStatus" holds "Y" when authentication passed. */
    private fun mapSuccess(response: Any): ChallengeResult {
        val status = (response as? HashMap<*, *>)?.get(APIConstants.TRANSACTION_STATUS) as? String
        return if (status == "Y") ChallengeResult.Authenticated
        else ChallengeResult.NotAuthenticated(response.toString())
    }
}
