package com.voicebudget.presentation.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.voicebudget.R

@Composable
fun LockScreen(viewModel: AppLockViewModel = hiltViewModel()) {
    val pin by viewModel.pin.collectAsState()
    val error by viewModel.error.collectAsState()
    val lockoutSecondsLeft by viewModel.lockoutSecondsLeft.collectAsState()
    val lockedOut = lockoutSecondsLeft > 0
    val biometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    val biometricAvailable = remember(biometricEnabled) {
        biometricEnabled && BiometricKeyManager.isStrongBiometricAvailable(context)
    }
    // Shown under the PIN field: system error text, or "biometrics changed, use PIN".
    var biometricMessage by remember { mutableStateOf<String?>(null) }

    fun launchBiometricPrompt() {
        val fragmentActivity = activity ?: return
        val cipher = when (val result = BiometricKeyManager.createCipher()) {
            is BiometricKeyManager.CipherResult.Ready -> result.cipher
            BiometricKeyManager.CipherResult.Invalidated -> {
                viewModel.onBiometricInvalidated()
                biometricMessage = context.getString(R.string.security_biometric_invalidated)
                return
            }
            BiometricKeyManager.CipherResult.Unavailable -> return // fall back to PIN silently
        }
        val prompt = BiometricPrompt(
            fragmentActivity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    // Only a real biometric check makes the Keystore key usable.
                    if (BiometricKeyManager.verifyAuthenticatedCipher(result.cryptoObject?.cipher)) {
                        viewModel.onBiometricSuccess()
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // Cancel / "use PIN" are the user's choice — no message; anything else
                    // (lockout after too many attempts, hardware error) is explained.
                    biometricMessage = when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED,
                        -> null
                        else -> errString.toString()
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(R.string.security_enter_pin_title))
            .setNegativeButtonText(context.getString(R.string.security_use_pin_button))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        biometricMessage = null
        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }

    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) launchBiometricPrompt()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.Lock,
            contentDescription = null,
            modifier = Modifier.padding(bottom = 16.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(R.string.security_enter_pin_title), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = pin,
            onValueChange = viewModel::onPinChange,
            singleLine = true,
            isError = error,
            enabled = !lockedOut,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .padding(top = 24.dp, bottom = 8.dp),
        )
        if (lockedOut) {
            Text(
                stringResource(R.string.security_pin_locked_out, formatLockout(lockoutSecondsLeft)),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        } else if (error) {
            Text(
                stringResource(R.string.security_wrong_pin),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        biometricMessage?.let { message ->
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (biometricAvailable) {
            OutlinedButton(onClick = ::launchBiometricPrompt, modifier = Modifier.padding(top = 24.dp)) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.security_use_biometric_button))
            }
        }
    }
}

private fun formatLockout(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)
