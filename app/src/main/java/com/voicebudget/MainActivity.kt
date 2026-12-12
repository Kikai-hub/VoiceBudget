package com.voicebudget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.lifecycleScope
import com.voicebudget.domain.repository.SecurityRepository
import com.voicebudget.domain.model.ThemeMode
import com.voicebudget.presentation.AppRootViewModel
import com.voicebudget.presentation.navigation.VoiceBudgetNavHost
import com.voicebudget.presentation.onboarding.OnboardingFlow
import com.voicebudget.presentation.security.AppLockState
import com.voicebudget.presentation.security.LockScreen
import com.voicebudget.presentation.theme.AppThemeViewModel
import com.voicebudget.presentation.theme.VoiceBudgetTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var appLockState: AppLockState

    @Inject
    lateinit var securityRepository: SecurityRepository

    private val startVoiceEntryRequested = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge without androidx enableEdgeToEdge(): see res/values/themes.xml for why.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        handleIntent(intent)
        protectContentWhilePinIsSet()
        setContent {
            val themeViewModel: AppThemeViewModel = hiltViewModel()
            val themeMode by themeViewModel.themeMode.collectAsState()
            val useDarkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val context = LocalContext.current
            val notificationPermissionLauncher =
                rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            // Bar icons follow the app theme, which can differ from the system one. API 28 keeps
            // light (white) navigation icons: its bar gets a dark scrim from the theme.
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !useDarkTheme
                    isAppearanceLightNavigationBars =
                        !useDarkTheme && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                }
            }

            VoiceBudgetTheme(darkTheme = useDarkTheme) {
                val appRootViewModel: AppRootViewModel = hiltViewModel()
                val hasWallet by appRootViewModel.hasWallet.collectAsState()
                val isLocked by appLockState.isLocked.collectAsState()
                when {
                    hasWallet == null || isLocked == null -> Box(modifier = Modifier.fillMaxSize())
                    hasWallet == false -> OnboardingFlow()
                    isLocked == true -> LockScreen()
                    else -> VoiceBudgetNavHost(
                        startVoiceEntry = startVoiceEntryRequested.value,
                        onStartVoiceEntryConsumed = { startVoiceEntryRequested.value = false },
                    )
                }
            }
        }
    }

    /**
     * While a PIN is set, mark the window secure: blocks screenshots/screen recording and blanks
     * the app's preview in the recent-apps switcher, so balances aren't visible without the PIN.
     * The flag lands a moment after onCreate (DataStore read), but until the PIN check resolves
     * the UI shows only a blank frame, so no financial data is exposed in between.
     */
    private fun protectContentWhilePinIsSet() {
        lifecycleScope.launch {
            securityRepository.isPinSet().distinctUntilChanged().collect { pinSet ->
                if (pinSet) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_START_VOICE_ENTRY, false)) {
            startVoiceEntryRequested.value = true
        }
    }

    companion object {
        const val EXTRA_START_VOICE_ENTRY = "start_voice_entry"
    }
}
