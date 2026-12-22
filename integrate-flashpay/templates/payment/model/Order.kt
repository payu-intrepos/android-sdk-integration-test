package com.yourcompany.yourapp.payment.model

/** One payment attempt. UAT mode: PayUSettings.newUatOrder(). S2S mode: created by the client's server. */
data class Order(val txnId: String, val amount: String, val requestId: String)
