package com.yourcompany.yourapp.payment.api.local

import android.os.Handler
import android.os.Looper
import com.payu.paymentparamhelper.HashCommand
import com.payu.paymentparamhelper.HashStringHelper
import com.payu.paymentparamhelper.PaymentParams
import com.payu.paymentparamhelper.PaymentPostParams
import com.payu.paymentparamhelper.PayuConstants
import com.payu.paymentparamhelper.PostData
import com.payu.paymentparamhelper.threeDS2Params.SDKDeviceRenderOptions
import com.payu.paymentparamhelper.threeDS2Params.SDKEphemParams
import com.payu.paymentparamhelper.threeDS2Params.SDKInfo
import com.payu.threeDS2.PayU3DS2
import com.payu.threeDS2.constants.PayU3DS2Constants
import com.payu.threedsbase.constants.APIConstants
import com.payu.threedsbase.constants.PayU3DS2ErrorConstants
import com.payu.threedsbase.data.PArqResponse
import com.payu.threedsbase.data.apiRequest.CardBinInfoRequest
import com.payu.threedsbase.data.apiResponse.BinInfoResponse
import com.payu.threedsbase.data.apiResponse.PArsResponse
import com.payu.threedsbase.interfaces.listeners.PayU3DS2Callback
import com.payu.threedsbase.interfaces.listeners.PayUHashGeneratedListener
import com.yourcompany.yourapp.payment.api.interfaces.PaymentApi
import com.yourcompany.yourapp.payment.api.interfaces.PaymentApiCallback
import com.yourcompany.yourapp.payment.config.PayUSettings
import com.yourcompany.yourapp.payment.log.PayULog
import com.yourcompany.yourapp.payment.mapper.PArsMapper
import com.yourcompany.yourapp.payment.model.BinResult
import com.yourcompany.yourapp.payment.model.CardInput
import com.yourcompany.yourapp.payment.model.Order
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * LOCAL API. UAT ONLY.
 * Bin info, Initiate Payment, and Authorize run in the app. The UAT salt is in the app.
 * Not for production. Section 9 switches the Activity to S2SPaymentApi so those three calls run on the client's server.
 * `appVersionName` = the app's versionName (sent as SDK platform data). Get it with
 * packageManager.getPackageInfo(packageName, 0).versionName.
 */
class LocalPaymentApi(private val appVersionName: String) : PaymentApi {

    init {
        check(!PayUSettings.IS_PRODUCTION) {
            "LocalPaymentApi is UAT only. Use S2SPaymentApi so bin info, Initiate Payment, and Authorize run on your server (Section 9)."
        }
    }

    private val io = Executors.newCachedThreadPool()
    private val main = Handler(Looper.getMainLooper())

    /** The same PaymentParams must be used for Initiate Payment and Authorize (same key, txnId, amount). */
    private var lastParams: PaymentParams? = null

    private fun <T> PaymentApiCallback<T>.ok(r: T) { main.post { onSuccess(r) } }
    private fun <T> PaymentApiCallback<T>.fail(code: Int, msg: String) {
        PayULog.e("[LocalPaymentApi] error $code: $msg")
        main.post { onError(code, msg) }
    }

    // ------------------------------------------------------------ A. Card Bin Info (SDK does the HTTP call)
    override fun binInfo(card: CardInput, callback: PaymentApiCallback<BinResult>) {
        PayULog.d("[LocalPaymentApi] binInfo start")
        PayU3DS2.cardBinInfo(CardBinInfoRequest(card.cardNumber, PayUSettings.IS_SI), object : PayU3DS2Callback {
            override fun generateHash(
                map: HashMap<String, String>,
                hashGenerationListener: PayUHashGeneratedListener
            ) {
                val hashName = map[HASH_NAME]
                val hashString = map[HASH_STRING]
                if (hashName == null || hashString == null) {
                    callback.fail(PayU3DS2ErrorConstants.HASH_NULL_ERROR_CODE, PayU3DS2ErrorConstants.HASH_NULL_ERROR_MESSAGE)
                    return
                }
                io.execute {
                    val hash = uatHash(hashName, hashString, map[POST_SALT])
                    if (hash.isNullOrEmpty()) {
                        callback.fail(PayU3DS2ErrorConstants.HASH_NULL_ERROR_CODE, PayU3DS2ErrorConstants.HASH_NULL_ERROR_MESSAGE)
                    } else {
                        main.post { hashGenerationListener.onHashGenerated(hashMapOf(hashName to hash)) }
                    }
                }
            }

            override fun onSuccess(response: Any) {
                val bin = response as BinInfoResponse
                PayULog.d("[LocalPaymentApi] binInfo ok")
                callback.ok(BinResult(bin.cardType, bin.messageVersion))
            }

            override fun onError(errorCode: Int, errorMessage: String) = callback.fail(errorCode, errorMessage)
        })
    }

    // ------------------------------------------------------------ B. Initiate Payment API
    override fun initiatePayment(
        order: Order,
        card: CardInput,
        bin: BinResult,
        pArq: PArqResponse,
        callback: PaymentApiCallback<PArsResponse>
    ) {
        PayULog.d("[LocalPaymentApi] initiatePayment start")
        io.execute {
            try {
                val params = buildParams(order, card, bin, pArq)
                lastParams = params
                val hash = hashFor(HashCommand.PaymentHash, params)
                if (hash.isNullOrEmpty()) {
                    callback.fail(PayU3DS2ErrorConstants.HASH_NULL_ERROR_CODE, PayU3DS2ErrorConstants.HASH_NULL_ERROR_MESSAGE)
                    return@execute
                }
                params.hash = hash
                val postData = PaymentPostParams(params, PayuConstants.CC).paymentPostParams as PostData
                if (postData.status.equals(PayU3DS2Constants.ERROR, ignoreCase = true)) {
                    callback.fail(postData.code, postData.result)
                    return@execute
                }
                val body = "${postData.result}&${APIConstants.TXN_S2S_FLOW}=${APIConstants.TXN_S2S_FLOW_VALUE}&" +
                        "${APIConstants.AUTH_ONLY}=${APIConstants.AUTH_WITH_PAYU}&" +
                        "${APIConstants.TERM_URL}=${APIConstants.TERM_URL_VALUE}"
                val json = JSONObject(httpPost(APIConstants.UAT_SECURE_URL, body))
                val postToBank = json.optJSONObject(APIConstants.PAYMENT_API_RESULT)
                    ?.optJSONObject(APIConstants.PAYMENT_API_POST_TO_BANK)
                if (postToBank != null) {
                    PayULog.d("[LocalPaymentApi] initiatePayment ok")
                    callback.ok(PArsMapper.fromJson(postToBank))
                    return@execute
                }
                val error = json.optString(APIConstants.ERROR)
                if (!error.isNullOrEmpty()) {
                    if (error == APIConstants.HASH_ERROR_CODE) {
                        callback.fail(PayU3DS2ErrorConstants.HASH_ISSUE_ERROR_CODE, PayU3DS2ErrorConstants.HASH_ISSUE_ERROR_MESSAGE)
                    } else {
                        callback.fail(PayU3DS2ErrorConstants.SDK_RESPONSE_STATUS_CODE_1, json.optString(APIConstants.PAYMENT_API_ERROR_MESSAGE))
                    }
                } else {
                    val meta = json.optJSONObject(APIConstants.PAYMENT_API_META_DATA)
                    callback.fail(
                        PayU3DS2ErrorConstants.SDK_RESPONSE_STATUS_CODE_1,
                        meta?.optString(APIConstants.PAYMENT_API_ERROR_MESSAGE)
                            ?: PayU3DS2ErrorConstants.SOMETHING_WENT_WRONG_ERROR_MESSAGE
                    )
                }
            } catch (e: Exception) {
                PayULog.e("[LocalPaymentApi] initiatePayment exception", e)
                callback.fail(PayU3DS2ErrorConstants.SDK_RESPONSE_STATUS_CODE_1, e.message ?: PayU3DS2ErrorConstants.SOMETHING_WENT_WRONG_ERROR_MESSAGE)
            }
        }
    }

    // ------------------------------------------------------------ C. Authorize Transaction API
    override fun authorize(order: Order, callback: PaymentApiCallback<String>) {
        PayULog.d("[LocalPaymentApi] authorize start")
        io.execute {
            try {
                val params = lastParams
                if (params == null || params.txnId != order.txnId) {
                    callback.fail(PayU3DS2ErrorConstants.TXN_ID_ERROR_CODE, "Authorize called before Initiate Payment for this order")
                    return@execute
                }
                val hash = hashFor(HashCommand.AuthorizePaymentHash, params)
                if (hash.isNullOrEmpty()) {
                    callback.fail(PayU3DS2ErrorConstants.HASH_NULL_ERROR_CODE, PayU3DS2ErrorConstants.HASH_NULL_ERROR_MESSAGE)
                    return@execute
                }
                val body = "${PayU3DS2Constants.KEY}=${enc(params.key)}&" +
                        "${PayU3DS2Constants.TXN_ID}=${enc(params.txnId)}&" +
                        "${PayU3DS2Constants.AMOUNT}=${enc(params.amount)}&" +
                        "${PayU3DS2Constants.HASH}=${enc(hash)}&" +
                        "${APIConstants.AUTHENTICATION_INFO}=${APIConstants.AUTHENTICATION_INFO_VALUE}"
                val result = httpPost(APIConstants.UAT_AUTHORIZATION_PAYMENT_URL, body)
                PayULog.d("[LocalPaymentApi] authorize ok")
                callback.ok(result)
            } catch (e: Exception) {
                PayULog.e("[LocalPaymentApi] authorize exception", e)
                callback.fail(PayU3DS2ErrorConstants.SDK_RESPONSE_STATUS_CODE_1, e.message ?: PayU3DS2ErrorConstants.SOMETHING_WENT_WRONG_ERROR_MESSAGE)
            }
        }
    }

    // ------------------------------------------------------------ PaymentParams (what a server builds in S2S)
    private fun buildParams(order: Order, card: CardInput, bin: BinResult, pArq: PArqResponse): PaymentParams {
        val p = PaymentParams()
        p.key = PayUSettings.MERCHANT_KEY
        p.amount = order.amount
        p.txnId = order.txnId
        p.cardNumber = card.cardNumber
        p.cvv = card.cvv
        p.expiryMonth = card.expiryMonth
        p.expiryYear = card.expiryYear
        p.productInfo = PayUSettings.PRODUCT_INFO
        p.firstName = PayUSettings.FIRST_NAME
        p.email = PayUSettings.EMAIL
        p.surl = PayUSettings.SUCCESS_URL
        p.furl = PayUSettings.FAILURE_URL
        // TODO(CLIENT): add other fields the client's PayU account needs (udf1..udf5, phone, userCredentials,
        // storeCard, siParams, bankCode, pg ...). Whatever is added here is part of the PayU hash.
        p.threeDSVersion = bin.messageVersion
        p.isEncryptData = true
        applyPArq(pArq, p)
        return p
    }

    /** Adds the SDK/device data (sdkInfo) from the PArq to the PaymentParams. */
    private fun applyPArq(pArq: PArqResponse, paymentParams: PaymentParams) {
        val sdkInfo = SDKInfo()
        sdkInfo.sdkEncData = pArq.sdkEncData
        sdkInfo.sdkAppID = pArq.sdkAppID
        sdkInfo.sdkReferenceNumber = pArq.sdkReferenceNumber
        sdkInfo.sdkTransID = pArq.sdkTransID
        sdkInfo.sdkMaxTimeout = APIConstants.WIBMO_SDK_MAX_TIMEOUT
        sdkInfo.mfaVersion = pArq.mfaVersion

        val sdkEphemParams = SDKEphemParams()
        sdkEphemParams.crv = pArq.crv
        sdkEphemParams.kty = pArq.kty
        sdkEphemParams.x = pArq.x
        sdkEphemParams.y = pArq.y
        sdkInfo.sdkEphemPubKey = sdkEphemParams

        val sdkDeviceRenderOptions = SDKDeviceRenderOptions()
        sdkDeviceRenderOptions.sdkInterface = "03"
        sdkDeviceRenderOptions.sdkUiType = mutableListOf("05", "01", "02", "03", "04")
        sdkInfo.sdkDeviceRenderOptions = sdkDeviceRenderOptions

        paymentParams.sdkInfo = sdkInfo

        // Blank strings for null optional fields
        if (paymentParams.udf1 == null) paymentParams.udf1 = ""
        if (paymentParams.udf2 == null) paymentParams.udf2 = ""
        if (paymentParams.udf3 == null) paymentParams.udf3 = ""
        if (paymentParams.udf4 == null) paymentParams.udf4 = ""
        if (paymentParams.udf5 == null) paymentParams.udf5 = ""
        if (paymentParams.userCredentials == null) paymentParams.userCredentials = ""

        // SDK platform data, sent for analytics filtering. Call this ONCE per PaymentParams (it appends).
        paymentParams.sdkPlatformData = analyticsString(paymentParams.sdkPlatformData)
    }

    private fun analyticsString(sdkPlatformData: String?): String {
        var jsonArray = JSONArray()
        val jsonObject = JSONObject()
        try {
            jsonArray = if (sdkPlatformData == null) JSONArray() else JSONArray(sdkPlatformData)
            jsonObject.put("platform", "Android")
            jsonObject.put("name", "ThreeDS")
            jsonObject.put("version", appVersionName)
            jsonArray.put(jsonObject)
        } catch (e: JSONException) {
            PayULog.e("[LocalPaymentApi] Error creating analytics string: ${e.message}", e)
        }
        return jsonArray.toString()
    }

    // ------------------------------------------------------------ helpers
    /** Blocking. Call only off the main thread. */
    private fun hashFor(command: HashCommand, params: PaymentParams): String? {
        val map = HashStringHelper().getHashString(command, params)
        val hashName = map[HASH_NAME] ?: command.hashName
        val hashString = map[HASH_STRING] ?: return null
        return uatHash(hashName, hashString, map[POST_SALT])
    }

    /**
     * UAT ONLY. Salt rule: SHA-512(hashString + salt + postSalt), postSalt only when present.
     * `lookup_api_hash` is the exception: HMAC-SHA1 of hashString with the merchant secret key.
     */
    private fun uatHash(hashName: String, hashString: String, postSalt: String?): String? =
        if (hashName.equals(LOOKUP_API_HASH, ignoreCase = true)) {
            HashGenerationUtils.generateHashFromSDK(hashString, PayUSettings.UAT_SALT, PayUSettings.UAT_MERCHANT_SECRET_KEY)
        } else {
            HashGenerationUtils.generateHashFromSDK(hashString, PayUSettings.UAT_SALT + (postSalt ?: ""))
        }

    private fun enc(value: String?): String = URLEncoder.encode(value ?: "", "UTF-8")

    /** Blocking form POST. Returns the response body. */
    private fun httpPost(url: String, body: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", APIConstants.APPLICATION_FORM_URL_ENCODED)
            conn.setRequestProperty(APIConstants.HEADER_ACCEPT, APIConstants.APPLICATION_JSON)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            PayULog.d("[LocalPaymentApi] POST ${url.substringBefore('?')} -> HTTP $code")
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            return stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val HASH_NAME = "hashName"
        const val HASH_STRING = "hashString"
        const val POST_SALT = "postSalt"
        const val LOOKUP_API_HASH = "lookup_api_hash"
    }
}
