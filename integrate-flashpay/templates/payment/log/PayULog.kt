package com.yourcompany.yourapp.payment.log

import android.util.Log

/**
 * The ONLY logger of this integration. Filter logcat on "PayU3DS2".
 * Start each message with the class name in brackets, e.g. PayULog.d("[PayU3DS2Manager] initialise start").
 * NEVER log card number, CVV, expiry, salt, hashes, tokens, or raw / signed responses.
 */
object PayULog {
    const val TAG = "PayU3DS2"

    fun d(msg: String) { Log.d(TAG, msg) }
    fun w(msg: String) { Log.w(TAG, msg) }
    fun e(msg: String, t: Throwable? = null) { Log.e(TAG, msg, t) }
}
