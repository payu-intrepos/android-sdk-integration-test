package com.yourcompany.yourapp.payment.ui

import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.Toast
import android.app.ProgressDialog
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.yourcompany.yourapp.payment.PayU3DSFlow
import com.yourcompany.yourapp.payment.log.PayULog

class PayUDefaultUi(private val activity: AppCompatActivity) : PayU3DSFlow.Listener {

    private var loader: ProgressDialog? = null

    override fun onLoading(show: Boolean) {
        PayULog.d("[PayUDefaultUi] loader show=$show")
        if (!show) {
            loader?.dismiss()
            loader = null
            return
        }
        if (loader?.isShowing == true || activity.isFinishing || activity.isDestroyed) return
        loader = ProgressDialog(activity)
        loader?.setMessage("Please wait...")
        loader?.setCancelable(false)
        loader?.show()
    }

    override fun onMessage(message: String) {
        PayULog.d("[PayUDefaultUi] message: $message")
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }

    override fun onFailure(message: String) {
        PayULog.d("[PayUDefaultUi] failure: $message")
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }

    // TODO(CLIENT): parse `status` from the response and show your own success/failure screen.
    // UAT shows the raw text on purpose, for debugging.
    override fun onResult(response: String) {
        PayULog.d("[PayUDefaultUi] result shown (length ${response.length})")
        if (activity.isFinishing || activity.isDestroyed) return
        AlertDialog.Builder(activity)
            .setTitle("Payment result")
            .setMessage(response)
            .setPositiveButton("OK", null)
            .show()
    }

    companion object {
        /**
         * Test entry for UAT: a floating "Pay with PayU (UAT)" button added in code, so no layout edit is needed.
         * TODO(CLIENT): when you have your own Pay button, call flow.start(card) from it and stop using this.
         */
        fun addTestPayButton(activity: AppCompatActivity, onClick: () -> Unit) {
            val button = Button(activity).apply {
                text = "Pay with PayU (UAT)"
                setOnClickListener { onClick() }
            }
            activity.addContentView(
                button,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ).apply { bottomMargin = 96 }
            )
        }
    }
}
