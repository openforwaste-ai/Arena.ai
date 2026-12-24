package ai.arena.app

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout

/** A minimal full-screen WebView app for the Arena web experience. */
class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var root: FrameLayout

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                window.setDecorFitsSystemWindows(false)
            } catch (_: Exception) {
                // Keep the normal window if the device rejects edge-to-edge mode.
            }
        }
        enterFullScreen()

        webView = WebView(this)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = false
        }
        webView.webViewClient = ArenaWebViewClient()
        webView.webChromeClient = WebChromeClient()

        root = FrameLayout(this)
        root.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        setContentView(root)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener { view, insets ->
                val statusBarsVisible = insets.isVisible(WindowInsets.Type.statusBars())
                val navigationBarsVisible = insets.isVisible(WindowInsets.Type.navigationBars())
                val keyboardVisible = insets.isVisible(WindowInsets.Type.ime())

                val topInset = if (statusBarsVisible) {
                    insets.getInsets(WindowInsets.Type.statusBars()).top
                } else {
                    0
                }
                val navigationBottom = if (navigationBarsVisible) {
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                } else {
                    0
                }
                val keyboardBottom = if (keyboardVisible) {
                    insets.getInsets(WindowInsets.Type.ime()).bottom
                } else {
                    0
                }

                // Keep the Arena input above the keyboard instead of behind it.
                // Avoid a redundant layout pass when the insets have not changed.
                val bottomInset = maxOf(navigationBottom, keyboardBottom)
                if (view.paddingTop != topInset || view.paddingBottom != bottomInset) {
                    view.setPadding(0, topInset, 0, bottomInset)
                }
                insets
            }
            root.requestApplyInsets()
        }

        // Load the comprehensive blocklist off the UI thread so startup is not blocked.
        Thread { AdBlocker.load(applicationContext) }.start()

        val restored = try {
            savedInstanceState?.let { webView.restoreState(it) }
        } catch (_: Exception) {
            null
        }
        if (restored == null) {
            webView.loadUrl(ARENA_URL)
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::webView.isInitialized) {
            webView.saveState(outState)
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enterFullScreen()
            if (::root.isInitialized && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    root.requestApplyInsets()
                } catch (_: Exception) {
                    // Ignore inset refresh failures on device-specific builds.
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun enterFullScreen() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.apply {
                    hide(WindowInsets.Type.systemBars())
                    systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
                // Avoid layout flags here so adjustResize can move the web content
                // when the keyboard opens on older Android versions.
                window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    )
            }
        } catch (_: Exception) {
            // Immersive mode is optional; keep the normal window if it fails.
        }
    }

    companion object {
        private const val ARENA_URL = "https://arena.ai"
    }
}
