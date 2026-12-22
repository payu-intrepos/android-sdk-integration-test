package com.yourcompany.yourapp.payment.mapper

import com.payu.threedsbase.constants.APIConstants
import com.payu.threedsbase.data.apiResponse.PArsResponse
import com.payu.threedsbase.data.apiResponse.PayU3DS2MFAParam
import com.yourcompany.yourapp.payment.log.PayULog
import org.json.JSONObject

/**
 * Turns the PayU `post_to_bank` JSON object into a PArsResponse.
 * UAT mode: the object comes straight from the `_payment` response.
 * S2S mode: the client's server relays the same object (same keys), so this mapper is reused.
 */
object PArsMapper {
    fun fromJson(obj: JSONObject): PArsResponse {
        val response = PArsResponse()
        response.cavv = obj.optString(APIConstants.CAVV)
        response.eci = obj.optString(APIConstants.ECI)
        response.threeDSTransID = obj.optString(APIConstants.THREE_DS_TRANS_ID)
        response.threeDSTransStatus = obj.optString(APIConstants.THREE_DS_TRANS_STATUS)
        response.threeDSVersion = obj.optString(APIConstants.THREE_DS_VERSION)
        response.threeDSTransStatusReason = obj.optString(APIConstants.THREE_DS_TRANS_STATUS_REASON)
        response.threeDSServerTransID = obj.optString(APIConstants.THREE_DS_SERVER_TRANS_ID)
        response.acsSignedContent = obj.optString(APIConstants.ACS_SIGNED_CONTENT)
        response.acsReferenceNumber = obj.optString(APIConstants.ACS_REFERENCE_NUMBER)
        response.acsTransID = obj.optString(APIConstants.ACS_TRANS_ID)
        // MFA params (only present when the card can use / register for MFA)
        obj.optJSONObject(APIConstants.RBA_MFA_PARAMS)?.let { m ->
            response.payU3DS2MfaParam = PayU3DS2MFAParam().apply {
                messageType = m.str(APIConstants.RBA_MESSAGE_TYPE)
                name = m.str(APIConstants.RBA_MFA_NAME)
                id = m.str(APIConstants.RBA_MFA_ID)
                criticalityIndicator = m.optBoolean(APIConstants.RBA_CRITICALITY_INDICATOR)
                status = m.str(APIConstants.RBA_MFA_STATUS)
                issuerImage = m.str(APIConstants.RBA_ISSUER_IMAGE)
                psImage = m.str(APIConstants.RBA_PS_IMAGE)
                tdyClientId = m.str(APIConstants.RBA_TDY_CLIENT_ID)
                tdyCardId = m.str(APIConstants.RBA_TDY_CARD_ID)
                data = m.str(APIConstants.RBA_MFA_DATA)
            }
        }
        PayULog.d("[PArsMapper] threeDSTransStatus=${response.threeDSTransStatus} mfaParam=${response.payU3DS2MfaParam != null}")
        return response
    }

    private fun JSONObject.str(key: String): String? {
        val v = optString(key)
        return if (v.isNullOrEmpty() || v == "null") null else v
    }
}
