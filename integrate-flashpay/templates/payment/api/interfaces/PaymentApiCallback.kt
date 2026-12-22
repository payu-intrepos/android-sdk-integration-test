package com.yourcompany.yourapp.payment.api.interfaces

/** Result callback of every backend call. ALWAYS delivered on the MAIN thread. */
interface PaymentApiCallback<T> {
    fun onSuccess(result: T)
    fun onError(code: Int, message: String)
}
