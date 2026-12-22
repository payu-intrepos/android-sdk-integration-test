package com.yourcompany.yourapp.payment.ui.customisation

import com.payu.threeDS2.config.PayU3DS2Config
import com.payu.threedsui.uiCustomisation.*
import com.payu.threedsui.uiCustomisation.enums.ButtonTextCaseType
import com.payu.threedsui.uiCustomisation.enums.FontName

/**
 * The ONLY place that styles the PayU SDK screens (challenge, toolbar, MFA / OTP bottom sheet, loader).
 * Called by PayU3DS2Manager.initialise() before PayU3DS2.initialise(). Do not call it from anywhere else.
 */
object PayUUiCustomisation {

    /** Sets the look on [config]. Colours are #RRGGBB strings. */
    fun apply(config: PayU3DS2Config) {
        val ui = UICustomisation.Builder()
            // Buttons (Submit, Continue, Resend)
            .setButtonCustomisation(
                ButtonCustomisation.Builder()
                    .setBackgroundColor("#0D47A1")
                    .setTextFontColor("#FFFFFF")
                    .setResendTextFontColor("#0D47A1")
                    .setCornerRadius(8)
                    .setTextFontSize(16)
                    // .setTextCaseType(ButtonTextCaseType.UPPER_CASE)
                    .build()
            )
            // Toolbar
            .setToolbarCustomisation(
                ToolbarCustomisation.Builder()
                    .setBackgroundColor("#0D47A1")
                    .setTextColor("#FFFFFF")
                    .setHeaderText("Secure Payment")
                    .setButtonText("Cancel")
                    .setTextFontName(FontName.ROBOTO_MEDIUM)
                    .setTextFontSize(18)
                    .build()
            )
            // MFA / OTP bottom sheet
            .setBottomSheetCustomisation(
                BottomSheetCustomisation.Builder()
                    .setButtonBackgroundColor("#25272C")
                    .setTextFontColor("#FFFFFF")
                    .setResendTextFontColor("#FFFFFF")
                    .setCornerRadius(12)
                    .setTextFontSize(14)
                    .setLabelTextFontSize(14)
                    .setHeadingTextFontSize(18)
                    .build()
            )
            // Labels (headings and body text on the challenge screen)
            .setLabelCustomisation(
                LabelCustomisation.Builder()
                    .setHeadingTextColor("#000000")
                    .setTextColor("#333333")
                    .setHeadingTextFontName(FontName.ROBOTO_MEDIUM)
                    .setTextFontName(FontName.ROBOTO_REGULAR)
                    .setHeadingTextFontSize(18)
                    .setTextFontSize(14)
                    .build()
            )
            // Text boxes (OTP / password input)
            .setTextBoxCustomisation(
                TextBoxCustomisation.Builder()
                    .setTextColor("#000000")
                    .setBorderColor("#0D47A1")
                    .setBorderWidth(1)
                    .setCornerRadius(6)
                    .setTextFontName(FontName.ROBOTO_REGULAR)
                    .setTextFontSize(14)
                    .build()
            )
            // Custom font files from the app assets folder. Uncomment only when the .ttf files exist.
            // .setFontFamilyCustomisation(
            //     FontFamilyCustomisation.Builder()
            //         .setHeaderFontFamily("fonts/your_header_font.ttf")
            //         .setSubTextFontFamily("fonts/your_sub_text_font.ttf")
            //         .build()
            // )
            .build()
        config.uiCustomisation = ui

        // Logos. Each value is a drawable id or null. Uncomment only when the drawables exist
        // and your SDK version provides LogoCustomization.
        // config.logoCustomization = LogoCustomization(
        //     merchant = R.drawable.your_merchant_logo,
        //     mfaBiometric = R.drawable.your_mfa_biometric,
        //     mfaMessaging = R.drawable.your_mfa_messaging,
        //     mfaTick = R.drawable.your_mfa_tick,
        //     mfaBiometricEnabled = R.drawable.your_mfa_biometric_enabled
        // )

        // Loader: true = SDK default progress loader, with its colour.
        config.setDefaultProgressLoader(true, "#33CCCC")
    }
}
