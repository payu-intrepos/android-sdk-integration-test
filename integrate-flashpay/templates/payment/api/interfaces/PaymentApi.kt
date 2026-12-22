package com.yourcompany.yourapp.payment.api.interfaces

import com.payu.threedsbase.data.PArqResponse
import com.payu.threedsbase.data.apiResponse.PArsResponse
import com.yourcompany.yourapp.payment.model.BinResult
import com.yourcompany.yourapp.payment.model.CardInput
import com.yourcompany.yourapp.payment.model.Order

interface PaymentApi {
    /** A. Card Bin Info. Called after PayU3DS2.initialise succeeded. */
    fun binInfo(card: CardInput, callback: PaymentApiCallback<BinResult>)

    /** B. Initiate Payment (`_payment`). `pArq` = output of PayU3DS2.extractDeviceDetails. */
    fun initiatePayment(
        order: Order,
        card: CardInput,
        bin: BinResult,
        pArq: PArqResponse,
        callback: PaymentApiCallback<PArsResponse>
    )

    /** C. Authorize Transaction. Returns the raw response text. Call at most once per order. */
    fun authorize(order: Order, callback: PaymentApiCallback<String>)
}
