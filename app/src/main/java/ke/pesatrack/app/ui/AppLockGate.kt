package ke.pesatrack.app.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ke.pesatrack.app.R
import ke.pesatrack.app.data.security.AppLockAuthenticator
import ke.pesatrack.app.data.security.AppLockState

/**
 * BiometricPrompt gate that covers the app on cold start and after returning from the
 * background. Device PIN, pattern or password is always offered as a fallback. If no
 * secure screen lock exists on the device, the gate steps aside so the user is never
 * locked out of their local ledger.
 */
@Composable
fun AppLockGate(
    appLockState: AppLockState,
    content: @Composable () -> Unit
) {
    val appLockEnabled by appLockState.enabled.collectAsState(initial = null)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var authenticatorAvailable by remember {
        mutableStateOf(AppLockAuthenticator.canAuthenticate(context))
    }
    var unlocked by remember { mutableStateOf(false) }
    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var autoPromptDone by remember { mutableStateOf(false) }
    var authenticating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<Int?>(null) }

    val active = authenticatorAvailable && appLockEnabled == true
    val promptTitle = stringResource(R.string.app_lock_prompt_title)
    val promptSubtitle = stringResource(R.string.app_lock_prompt_subtitle)

    val promptInfo = remember(context, promptTitle, promptSubtitle) {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(promptTitle)
            .setSubtitle(promptSubtitle)
            .setAllowedAuthenticators(AppLockAuthenticator.allowedAuthenticators())
            .setConfirmationRequired(false)
            .build()
    }

    fun launchPrompt() {
        if (authenticating) return
        val activity = context.findFragmentActivity()
        if (activity == null) {
            errorMessage = R.string.app_lock_failed
            autoPromptDone = true
            return
        }
        authenticating = true
        errorMessage = null
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authenticating = false
                // Device credential runs in its own activity, which stops and restarts this
                // activity. Unlock as soon as the system confirms success; otherwise that
                // own stop would immediately lock the app again in a loop.
                unlocked = true
                errorMessage = null
                autoPromptDone = true
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                authenticating = false
                errorMessage = when (errorCode) {
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_CANCELED -> R.string.app_lock_canceled
                    else -> R.string.app_lock_failed
                }
                // Stay on the dedicated lock screen with an Unlock button. Never relaunch the
                // prompt in a tight loop after a cancellation or lockout.
                autoPromptDone = true
            }

            override fun onAuthenticationFailed() {
                // The system prompt stays open after a non-matching fingerprint/face.
            }
        }
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            callback
        ).authenticate(promptInfo)
    }

    DisposableEffect(lifecycleOwner, active) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    resumed = true
                    authenticatorAvailable = AppLockAuthenticator.canAuthenticate(context)
                }
                Lifecycle.Event.ON_STOP -> {
                    resumed = false
                    // Only re-arm the lock when the app was actually showing content.
                    // A system biometric prompt may briefly stop the activity while a
                    // device credential screen is displayed.
                    if (active && unlocked) {
                        unlocked = false
                        autoPromptDone = false
                        errorMessage = null
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(active, resumed, unlocked, autoPromptDone) {
        if (active && resumed && !unlocked && !autoPromptDone) {
            autoPromptDone = true
            launchPrompt()
        }
    }

    when {
        appLockEnabled == false -> content()
        !authenticatorAvailable -> content()
        appLockEnabled == null -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        unlocked -> content()
        else -> AppLockScreen(
            errorMessage = errorMessage,
            onUnlock = {
                errorMessage = null
                autoPromptDone = false
            }
        )
    }
}

@Composable
private fun AppLockScreen(
    errorMessage: Int?,
    onUnlock: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_pesatraq_logo),
                contentDescription = null,
                modifier = Modifier.size(88.dp)
            )
            Text(
                text = stringResource(R.string.app_lock_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.app_lock_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            errorMessage?.let { message ->
                Text(
                    text = stringResource(message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
            Button(onClick = onUnlock) {
                Text(stringResource(R.string.app_lock_unlock))
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
