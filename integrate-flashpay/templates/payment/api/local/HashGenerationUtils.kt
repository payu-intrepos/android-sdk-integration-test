package com.yourcompany.yourapp.payment.api.local

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/*
 UAT / local testing ONLY. Do not use this in production.
 Hashes must be generated on the server side. Do not keep the salt anywhere in a production app.
*/
object HashGenerationUtils {

    /**
     * @param hashData the hash string PayU gives (plus postSalt handling done by the caller: pass salt + postSalt as `salt`)
     * @param merchantSecretKey only for `lookup_api_hash`: then the result is HMAC-SHA1(hashData, merchantSecretKey)
     * @return hex string, or null when it could not be created
     */
    fun generateHashFromSDK(
        hashData: String,
        salt: String?,
        merchantSecretKey: String? = null
    ): String? {
        return if (merchantSecretKey.isNullOrEmpty()) calculateHash("$hashData$salt")
        else calculateHmacSha1(hashData, merchantSecretKey)
    }

    /** SHA-512, hex. */
    private fun calculateHash(hashString: String): String {
        val messageDigest = MessageDigest.getInstance("SHA-512")
        messageDigest.update(hashString.toByteArray())
        return getHexString(messageDigest.digest())
    }

    private fun calculateHmacSha1(hashString: String, key: String): String? {
        return try {
            val type = "HmacSHA1"
            val secret = SecretKeySpec(key.toByteArray(), type)
            val mac: Mac = Mac.getInstance(type)
            mac.init(secret)
            getHexString(mac.doFinal(hashString.toByteArray()))
        } catch (e: Exception) {
            null
        }
    }

    private fun getHexString(data: ByteArray): String {
        val hexString = StringBuilder()
        for (b in data) {
            var h = Integer.toHexString(0xFF and b.toInt())
            while (h.length < 2) h = "0$h"
            hexString.append(h)
        }
        return hexString.toString()
    }
}
