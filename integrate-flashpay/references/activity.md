Read this file only when SKILL.md tells you to. Do not open `templates/` or the copied Kotlin.

The copied payment files still contain `com.yourcompany.yourapp` until `rename-payment-packages.sh` runs. New files you write under `payment/` must use that same placeholder package so the script rewrites them. Do not use the app's real package in those new files.

## Choose one host

Read the user's message before editing any screen.

1. The user named a Fragment or an Activity (a class name, or a screen such as "cart" that matches `CartFragment` or `CartActivity`). Search the app module for that class.
   - Found a Fragment: wire **only** that Fragment. Use the Fragment section below.
   - Found an Activity: wire **only** that Activity. Use the Activity section below.
   - Not found: stop. Say the class was not found. Do not create a screen and do not edit `MainActivity`.
2. The user did not name a Fragment or an Activity, and they did name a call site: a file path, a composable, a button, or a pasted click they said to replace. Search the app module for that code.
   - Do not create `PaymentActivity` or `PaymentFragment`. Do not register an Activity.
   - `registerForActivityResult` is a property initialiser, so it cannot live in a composable. Find the `AppCompatActivity` that shows that UI. Put `flow`, `permissionLauncher`, `withPermissions`, and `flow.release()` in `onDestroy` on that Activity, using the members in the Activity section below. Do not add `PayUDefaultUi.addTestPayButton`.
   - If that Activity is not an `AppCompatActivity`, change only its superclass to `AppCompatActivity`.
   - Replace only the lines they pointed at with the start call. When those lines are inside a composable, the click calls a method on that Activity which runs `withPermissions { flow.start(PayUSettings.uatTestCard()) }`. Leave every other click in the file alone.
   - Edit `MainActivity` only when that call site is hosted by `MainActivity`.
   - Not found: stop. Say the call site was not found. Do not create a screen.
3. The user named no screen and no call site. Do **not** edit `MainActivity` or any existing screen. Create `PaymentFragment` and `PaymentActivity` in the `payment` package. Use the Default section below.

Never wire a second screen. `MainActivity` is edited only when the user named `MainActivity`, or when the named call site is hosted by `MainActivity`.

The SDK needs a `FragmentActivity`. `PayUDefaultUi` needs an `AppCompatActivity`. A Fragment's host Activity must already be an `AppCompatActivity`. If it is not, change only that Activity's superclass to `AppCompatActivity`. Do not put the payment flow in that Activity.

`registerForActivityResult` is a property initialiser on the class that hosts the flow. Always start payment with `withPermissions { flow.start(...) }`.

## Activity the user named

Merge these members into that Activity. Keep its name, existing code, and `setContentView`. Add the test button inside the existing `onCreate`. Call `flow.release()` inside the existing `onDestroy`.

```kotlin
import com.yourcompany.yourapp.payment.PayU3DSFlow
import com.yourcompany.yourapp.payment.api.local.LocalPaymentApi
import com.yourcompany.yourapp.payment.config.PayUSettings
import com.yourcompany.yourapp.payment.ui.PayUDefaultUi

private val flow by lazy {
    PayU3DSFlow(
        activity = this,
        // Local API (UAT). Section 9: change ONLY this line to S2SPaymentApi()
        backend = LocalPaymentApi(packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"),
        listener = PayUDefaultUi(this)
    )
}

private var afterPermissions: (() -> Unit)? = null
private val permissionLauncher =
    registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
        afterPermissions?.invoke()
        afterPermissions = null
    }

private fun withPermissions(action: () -> Unit) {
    val missing = arrayOf(android.Manifest.permission.RECEIVE_SMS, android.Manifest.permission.READ_PHONE_STATE)
        .filter { androidx.core.content.ContextCompat.checkSelfPermission(this, it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
    if (!PayUSettings.AUTO_READ || missing.isEmpty()) action()
    else { afterPermissions = action; permissionLauncher.launch(missing.toTypedArray()) }
}

// inside existing onCreate, after setContentView:
// TODO(CLIENT): call withPermissions { flow.start(yourCard) } from your own Pay button and delete this line.
PayUDefaultUi.addTestPayButton(this) { withPermissions { flow.start(PayUSettings.uatTestCard()) } }

// inside existing onDestroy, before super.onDestroy():
flow.release()
```

## Fragment the user named

Merge these members into that Fragment only. Keep its layout and UI. The host Activity is `requireActivity() as AppCompatActivity`.

```kotlin
import com.yourcompany.yourapp.payment.PayU3DSFlow
import com.yourcompany.yourapp.payment.api.local.LocalPaymentApi
import com.yourcompany.yourapp.payment.config.PayUSettings
import com.yourcompany.yourapp.payment.ui.PayUDefaultUi

private val flow by lazy {
    val host = requireActivity() as androidx.appcompat.app.AppCompatActivity
    PayU3DSFlow(
        activity = host,
        backend = LocalPaymentApi(host.packageManager.getPackageInfo(host.packageName, 0).versionName ?: "1.0"),
        listener = PayUDefaultUi(host)
    )
}

private var afterPermissions: (() -> Unit)? = null
private val permissionLauncher =
    registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
        afterPermissions?.invoke()
        afterPermissions = null
    }

private fun withPermissions(action: () -> Unit) {
    val host = requireActivity()
    val missing = arrayOf(android.Manifest.permission.RECEIVE_SMS, android.Manifest.permission.READ_PHONE_STATE)
        .filter { androidx.core.content.ContextCompat.checkSelfPermission(host, it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
    if (!PayUSettings.AUTO_READ || missing.isEmpty()) action()
    else { afterPermissions = action; permissionLauncher.launch(missing.toTypedArray()) }
}

// inside existing onViewCreated:
// TODO(CLIENT): call withPermissions { flow.start(yourCard) } from your own Pay button and delete this line.
PayUDefaultUi.addTestPayButton(requireActivity() as androidx.appcompat.app.AppCompatActivity) {
    withPermissions { flow.start(PayUSettings.uatTestCard()) }
}

// inside existing onDestroy, before super.onDestroy():
flow.release()
```

## Default: no screen was named

Create these two files under the copied `payment/` directory. Do not edit `MainActivity`. Register `PaymentActivity` in the manifest with the full class name `<app.package>.payment.PaymentActivity`. Do not add `MAIN` / `LAUNCHER`.

`payment/PaymentFragment.kt`:

```kotlin
package com.yourcompany.yourapp.payment

import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import com.yourcompany.yourapp.payment.api.local.LocalPaymentApi
import com.yourcompany.yourapp.payment.config.PayUSettings
import com.yourcompany.yourapp.payment.ui.PayUDefaultUi

class PaymentFragment : Fragment() {

    private val flow by lazy {
        val host = requireActivity() as androidx.appcompat.app.AppCompatActivity
        PayU3DSFlow(
            activity = host,
            backend = LocalPaymentApi(host.packageManager.getPackageInfo(host.packageName, 0).versionName ?: "1.0"),
            listener = PayUDefaultUi(host)
        )
    }

    private var afterPermissions: (() -> Unit)? = null
    private val permissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
            afterPermissions?.invoke()
            afterPermissions = null
        }

    private fun withPermissions(action: () -> Unit) {
        val host = requireActivity()
        val missing = arrayOf(android.Manifest.permission.RECEIVE_SMS, android.Manifest.permission.READ_PHONE_STATE)
            .filter { androidx.core.content.ContextCompat.checkSelfPermission(host, it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (!PayUSettings.AUTO_READ || missing.isEmpty()) action()
        else { afterPermissions = action; permissionLauncher.launch(missing.toTypedArray()) }
    }

    override fun onCreateView(inflater: android.view.LayoutInflater, container: android.view.ViewGroup?, savedInstanceState: Bundle?): View {
        return FrameLayout(requireContext())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // TODO(CLIENT): call withPermissions { flow.start(yourCard) } from your own Pay button and delete this line.
        PayUDefaultUi.addTestPayButton(requireActivity() as androidx.appcompat.app.AppCompatActivity) {
            withPermissions { flow.start(PayUSettings.uatTestCard()) }
        }
    }

    override fun onDestroy() {
        flow.release()
        super.onDestroy()
    }
}
```

`payment/PaymentActivity.kt`:

```kotlin
package com.yourcompany.yourapp.payment

import android.os.Bundle
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

class PaymentActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { id = CONTAINER_ID }
        setContentView(root)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(CONTAINER_ID, PaymentFragment())
                .commit()
        }
    }

    private companion object {
        const val CONTAINER_ID = 0x0A710001
    }
}
```

The Pay button is on `PaymentActivity`. The app's existing launcher is unchanged. Tell the user to open it with `startActivity(Intent(context, PaymentActivity::class.java))`.
