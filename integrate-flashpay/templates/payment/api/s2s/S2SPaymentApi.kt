package com.yourcompany.yourapp.payment.api.s2s

import com.payu.threedsbase.data.PArqResponse
import com.payu.threedsbase.data.apiResponse.PArsResponse
import com.yourcompany.yourapp.payment.api.interfaces.PaymentApi
import com.yourcompany.yourapp.payment.api.interfaces.PaymentApiCallback
import com.yourcompany.yourapp.payment.log.PayULog
import com.yourcompany.yourapp.payment.mapper.PArsMapper
import com.yourcompany.yourapp.payment.model.BinResult
import com.yourcompany.yourapp.payment.model.CardInput
import com.yourcompany.yourapp.payment.model.Order

/**
 * S2S API for bin info, Initiate Payment, and Authorize.
 * Those three calls run on the client's server. This class sends the inputs and places the responses.
 *
 * Not wired until Section 9. The Activity uses LocalPaymentApi until then.
 *
 * To switch (same steps as the README):
 * 1. In each method, call your server with the inputs named in the comment.
 * 2. Delete the onError placeholder and place the response with the onSuccess line.
 * 3. In the Activity, change `backend = LocalPaymentApi(...)` to `backend = S2SPaymentApi()`.
 * 4. Delete the api/local folder (LocalPaymentApi.kt and HashGenerationUtils.kt) (Section 9).
 *
 * Do not edit PayU3DSFlow or PayU3DS2Manager. They already consume these responses.
 * Deliver onSuccess and onError on the main thread.
 */
class S2SPaymentApi : PaymentApi {

    override fun binInfo(card: CardInput, callback: PaymentApiCallback<BinResult>) {
        // SEND to your server: card.cardNumber
        //   Ask PayU if the first 6-8 digits are enough. Send only those if they are.
        // PLACE the response:
        //   callback.onSuccess(BinResult(cardType = "VISA", messageVersion = "2.2.0"))
        // cardType is "VISA" or "MAST". messageVersion must start with "2.".
        PayULog.d("[S2SPaymentApi] binInfo called (placeholder)")
        callback.onError(-1, "S2SPaymentApi.binInfo: place your server response here")
    }

    override fun initiatePayment(
        order: Order,
        card: CardInput,
        bin: BinResult,
        pArq: PArqResponse,
        callback: PaymentApiCallback<PArsResponse>
    ) {
        // SEND to your server:
        //   order.txnId, order.amount
        //   card.cardNumber, card.cvv, card.expiryMonth, card.expiryYear
        //   bin.messageVersion
        //   pArq.sdkAppID, pArq.sdkEncData, pArq.sdkTransID, pArq.sdkReferenceNumber, pArq.mfaVersion
        //   pArq.crv, pArq.kty, pArq.x, pArq.y
        // Your server calls PayU Initiate Payment. Salt and hash stay on the server.
        // It returns the post_to_bank JSON object. PayU's keys stay unchanged.
        // PLACE the response:
        //   callback.onSuccess(PArsMapper.fromJson(org.json.JSONObject(serverBody)))
        PayULog.d("[S2SPaymentApi] initiatePayment called (placeholder)")
        callback.onError(-1, "S2SPaymentApi.initiatePayment: place your server response here")
    }

    override fun authorize(order: Order, callback: PaymentApiCallback<String>) {
        // SEND to your server: order.txnId
        //   The server stored key, amount and salt at initiate. It calls Authorize once for this txnId.
        // PLACE the response (raw Authorize body, as text):
        //   callback.onSuccess(rawResponse)
        PayULog.d("[S2SPaymentApi] authorize called (placeholder)")
        callback.onError(-1, "S2SPaymentApi.authorize: place your server response here")
    }
}
