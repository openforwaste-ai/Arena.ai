package ai.arena.app

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import java.util.Locale

/** A minimal full-screen WebView app for the Arena web experience. */
class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var root: FrameLayout
    private var backgroundColor = Color.WHITE
    private var hasCustomBackground = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
        hasCustomBackground = preferences.contains(KEY_BACKGROUND_COLOR)
        backgroundColor = preferences.getInt(KEY_BACKGROUND_COLOR, Color.WHITE)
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
        webView.webViewClient = ArenaWebViewClient { _, url ->
            if (isArenaUrl(url)) {
                applyBackgroundToWebPage()
            }
        }
        webView.webChromeClient = WebChromeClient()

        root = FrameLayout(this)
        root.setBackgroundColor(backgroundColor)
        if (hasCustomBackground) {
            webView.setBackgroundColor(backgroundColor)
            window.setBackgroundDrawable(ColorDrawable(backgroundColor))
        }
        root.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        setContentView(root)
        addColourButton()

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
        if (hasCustomBackground) {
            applyBackgroundToWebPage()
        }
    }

    private fun addColourButton() {
        val button = Button(this).apply {
            text = "Colour"
            textSize = 12f
            contentDescription = "Customise background colour"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.argb(230, 255, 255, 255))
            minimumWidth = 0
            minimumHeight = 0
            setOnClickListener { showColourPicker() }
        }
        val params = FrameLayout.LayoutParams(
            dp(76),
            dp(44),
            Gravity.TOP or Gravity.END,
        ).apply {
            topMargin = dp(12)
            rightMargin = dp(12)
        }
        root.addView(button, params)
    }

    private fun showColourPicker() {
        ColorPickerDialog(
            context = this,
            initialColor = backgroundColor,
            onApply = { saveBackgroundColor(it) },
            onReset = { resetBackgroundColor() },
        ).show()
    }

    private fun saveBackgroundColor(color: Int) {
        backgroundColor = color
        hasCustomBackground = true
        getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
            .edit()
            .putInt(KEY_BACKGROUND_COLOR, color)
            .apply()
        applyBackgroundToViews()
        applyBackgroundToWebPage()
    }

    private fun resetBackgroundColor() {
        getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
            .edit()
            .remove(KEY_BACKGROUND_COLOR)
            .apply()
        hasCustomBackground = false
        backgroundColor = Color.WHITE
        applyBackgroundToViews()
        removeBackgroundFromWebPage()
    }

    private fun applyBackgroundToViews() {
        if (!::root.isInitialized || !::webView.isInitialized) return
        root.setBackgroundColor(backgroundColor)
        webView.setBackgroundColor(backgroundColor)
        window.setBackgroundDrawable(ColorDrawable(backgroundColor))
    }

    private fun applyBackgroundToWebPage() {
        if (!hasCustomBackground || !::webView.isInitialized) return
        val hex = String.format(Locale.ROOT, "#%06X", backgroundColor and 0xFFFFFF)
        val script = """
            (function() {
              var id = 'arena-ai-custom-background';
              var style = document.getElementById(id);
              if (!style) {
                style = document.createElement('style');
                style.id = id;
                (document.head || document.documentElement).appendChild(style);
              }
              style.textContent = 'html, body, #root, #__next { background-color: $hex !important; }';
              return true;
            })();
        """.trimIndent()
        try {
            webView.evaluateJavascript(script, null)
        } catch (_: Exception) {
            // The page may still be loading; onPageFinished will retry.
        }
    }

    private fun removeBackgroundFromWebPage() {
        if (!::webView.isInitialized) return
        val script = """
            (function() {
              var style = document.getElementById('arena-ai-custom-background');
              if (style && style.parentNode) style.parentNode.removeChild(style);
              return true;
            })();
        """.trimIndent()
        try {
            webView.evaluateJavascript(script, null)
        } catch (_: Exception) {
            // Ignore a page that is no longer available.
        }
    }

    private fun isArenaUrl(url: String?): Boolean {
        val host = url?.let { Uri.parse(it).host }
            ?.lowercase(Locale.ROOT)
            ?.removeSuffix(".")
            ?: return false
        return host == "arena.ai" || host.endsWith(".arena.ai")
    }

    private fun dp(value: Int): Int =
        Math.round(value * resources.displayMetrics.density)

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
        private const val PREFERENCES_NAME = "arena_theme"
        private const val KEY_BACKGROUND_COLOR = "background_color"
    }
}
