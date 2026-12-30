package com.peekly.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.data.preferences.ThemePreference
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.navigation.DeepLinkAction
import com.peekly.app.ui.navigation.MainViewModel
import com.peekly.app.ui.navigation.PeeklyAppRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val pendingDeepLink = mutableStateOf<DeepLinkAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink.value = parseDeepLink(intent)

        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val prefs by mainViewModel.userPreferences.collectAsStateWithLifecycle()
            PeeklyTheme(
                themePreference = prefs?.themePreference ?: ThemePreference.SYSTEM
            ) {
                PeeklyAppRoot(
                    viewModel = mainViewModel,
                    deepLinkAction = pendingDeepLink.value,
                    onDeepLinkConsumed = { pendingDeepLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink.value = parseDeepLink(intent)
    }

    private fun parseDeepLink(intent: Intent?): DeepLinkAction? {
        if (intent == null) return null
        return when {
            intent.getBooleanExtra(EXTRA_OPEN_VOICE, false) -> DeepLinkAction.OpenVoice
            intent.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false) -> DeepLinkAction.OpenQuickAdd
            intent.hasExtra(EXTRA_OPEN_ITEM_ID) -> {
                val id = intent.getLongExtra(EXTRA_OPEN_ITEM_ID, -1L)
                if (id > 0L) DeepLinkAction.OpenItem(id) else null
            }
            else -> null
        }
    }

    companion object {
        const val EXTRA_OPEN_QUICK_ADD = "extra_open_quick_add"
        const val EXTRA_OPEN_VOICE = "extra_open_voice"
        const val EXTRA_OPEN_ITEM_ID = "extra_open_item_id"
    }
}
