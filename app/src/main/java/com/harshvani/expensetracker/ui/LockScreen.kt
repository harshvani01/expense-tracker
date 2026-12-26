package com.harshvani.expensetracker.ui

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Covers the app until the user has shown that the phone is theirs. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    val credentials = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) onUnlock()
    }
    val unlock = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.askWhoItIs(onUnlock)
        } else {
            @Suppress("DEPRECATION") // Its replacement can't ask for the PIN on these versions.
            val intent = activity.getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent(TITLE, null)
            // There is no intent if the phone has no lock any more.
            if (intent == null) onUnlock() else credentials.launch(intent)
        }
    }

    // Asks by itself only once. After that, someone who cancelled has to tap the button.
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (!hasAsked) {
            hasAsked = true
            unlock()
        }
        onPauseOrDispose {}
    }

    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Expense Tracker is locked", style = MaterialTheme.typography.titleLarge)
            Button(unlock) { Text("Unlock") }
        }
    }
}

private const val TITLE = "Unlock Expense Tracker"

@RequiresApi(Build.VERSION_CODES.R)
private fun Activity.askWhoItIs(onSuccess: () -> Unit) {
    BiometricPrompt.Builder(this)
        .setTitle(TITLE)
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(
            CancellationSignal(),
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
}
