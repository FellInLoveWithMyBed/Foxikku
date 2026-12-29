package eu.kanade.tachiyomi.ui.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import androidx.biometric.BiometricPrompt
import androidx.core.content.getSystemService
import androidx.fragment.app.FragmentActivity
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.startAuthentication
import eu.kanade.tachiyomi.util.view.setSecureScreen
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.app_name
import tachiyomi.i18n.unlock_app_title

/**
 * Blank activity with a BiometricPrompt.
 */
class UnlockActivity : BaseActivity() {

    private var credentialFallbackStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSecureScreen(true)
        if (savedInstanceState == null) {
            startAuthenticationPrompt()
        }
    }

    private fun startAuthenticationPrompt() {
        startAuthentication(
            stringResource(MR.strings.unlock_app_title, stringResource(MR.strings.app_name)),
            confirmationRequired = false,
            callback = object : AuthenticatorUtil.AuthenticationCallback() {
                override fun onAuthenticationError(
                    activity: FragmentActivity?,
                    errorCode: Int,
                    errString: CharSequence,
                ) {
                    super.onAuthenticationError(activity, errorCode, errString)
                    logcat(LogPriority.ERROR) { errString.toString() }
                    fallbackToDeviceCredential()
                }

                override fun onAuthenticationSucceeded(
                    activity: FragmentActivity?,
                    result: BiometricPrompt.AuthenticationResult,
                ) {
                    super.onAuthenticationSucceeded(activity, result)
                    SecureActivityDelegate.unlock()
                    finish()
                }
            },
        )
    }

    @Suppress("DEPRECATION")
    private fun fallbackToDeviceCredential() {
        if (credentialFallbackStarted) return
        val keyguard = getSystemService<KeyguardManager>()
        val intent = keyguard?.createConfirmDeviceCredentialIntent(
            stringResource(MR.strings.unlock_app_title, stringResource(MR.strings.app_name)),
            null,
        )
        if (intent != null) {
            credentialFallbackStarted = true
            startActivityForResult(intent, REQUEST_DEVICE_CREDENTIAL)
        } else {
            finishAffinity()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_DEVICE_CREDENTIAL) return

        if (resultCode == Activity.RESULT_OK) {
            SecureActivityDelegate.unlock()
            finish()
        } else {
            finishAffinity()
        }
    }

    companion object {
        private const val REQUEST_DEVICE_CREDENTIAL = 4201
    }
}
