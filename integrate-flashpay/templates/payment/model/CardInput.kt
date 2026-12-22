package com.yourcompany.yourapp.payment.model

/** Card data typed by the user. Never log it. */
data class CardInput(
    val cardNumber: String,
    val cvv: String,
    val expiryMonth: String,   // "MM"
    val expiryYear: String     // "YYYY"
)
