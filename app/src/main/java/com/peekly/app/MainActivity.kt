package com.peekly.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.PathInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.data.preferences.ThemePreference
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.navigation.DeepLinkAction
import com.peekly.app.ui.navigation.MainViewModel
import com.peekly.app.ui.navigation.PeeklyAppRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()
    private val pendingDeepLink = mutableStateOf<DeepLinkAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink.value = parseDeepLink(intent)

        // Hold native Android 12+ splash briefly until DataStore resolves (max 600ms safety cap)
        val launchTimeMs = SystemClock.elapsedRealtime()
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val ready = mainViewModel.userPreferences.value != null
                    val timedOut = SystemClock.elapsedRealtime() - launchTimeMs > 600L
                    return if (ready || timedOut) {
                        content.viewTreeObserver.removeOnPreDrawListener(this)
                        true
                    } else {
                        false
                    }
                }
            }
        )

        splashScreen.setOnExitAnimationListener { splashView ->
            val interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            val fadeOut = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f)
            val scaleX = ObjectAnimator.ofFloat(splashView, View.SCALE_X, 1f, 1.04f)
            val scaleY = ObjectAnimator.ofFloat(splashView, View.SCALE_Y, 1f, 1.04f)
            AnimatorSet().apply {
                duration = 260L
                this.interpolator = interpolator
                playTogether(fadeOut, scaleX, scaleY)
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        splashView.remove()
                    }
                })
                start()
            }
        }

        setContent {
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
