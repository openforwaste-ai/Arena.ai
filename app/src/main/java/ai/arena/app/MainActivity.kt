package ai.arena.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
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
    private var themeMode = ThemePreferences.MODE_CURRENT
    private var customColor = Color.WHITE

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadThemePreferences()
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
        webView.webViewClient = ArenaWebViewClient { view, url ->
            try {
                if (themeMode != ThemePreferences.MODE_CURRENT && isArenaUrl(url)) {
                    // Defer optional page styling until the WebView callback is complete.
                    view?.post { applyThemeToWebPage() }
                }
            } catch (_: Exception) {
                // Theming must never interrupt Arena page loading.
            }
        }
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
        addSettingsButton()
        applyThemeToViews()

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

    /** A small overflow/settings entry; the old floating Colour button is removed. */
    @Suppress("DEPRECATION")
    private fun addSettingsButton() {
        val button = Button(this).apply {
            text = "\u22EE"
            textSize = 20f
            contentDescription = "Settings"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.argb(180, 255, 255, 255))
            minimumWidth = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            setOnClickListener {
                startActivityForResult(
                    Intent(this@MainActivity, SettingsActivity::class.java),
                    REQUEST_SETTINGS,
                )
            }
        }
        val params = FrameLayout.LayoutParams(
            dp(44),
            dp(44),
            Gravity.TOP or Gravity.END,
        ).apply {
            topMargin = dp(12)
            rightMargin = dp(12)
        }
        root.addView(button, params)
    }

    private fun loadThemePreferences() {
        themeMode = ThemePreferences.mode(this)
        customColor = ThemePreferences.customColor(this)
    }

    private fun resolvedColor(): Int {
        return when (themeMode) {
            ThemePreferences.MODE_SYSTEM -> {
                if (isSystemDark()) Color.rgb(17, 24, 39) else Color.WHITE
            }
            ThemePreferences.MODE_LIGHT -> Color.WHITE
            ThemePreferences.MODE_DARK -> Color.rgb(17, 24, 39)
            ThemePreferences.MODE_CUSTOM -> customColor
            else -> Color.WHITE
        }
    }

    private fun isSystemDark(): Boolean {
        val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightMode == Configuration.UI_MODE_NIGHT_YES
    }

    private fun applyThemeToViews() {
        if (!::root.isInitialized || !::webView.isInitialized) return
        val color = resolvedColor()
        try {
            root.setBackgroundColor(color)
            webView.setBackgroundColor(color)
            window.setBackgroundDrawable(ColorDrawable(color))
        } catch (_: Exception) {
            // Optional theming must not prevent the WebView from opening.
        }
    }

    private fun applyThemeToWebPage() {
        if (!::webView.isInitialized) return
        try {
            val script = if (themeMode == ThemePreferences.MODE_CURRENT) {
                """
                (function() {
                  var style = document.getElementById('arena-ai-custom-background');
                  if (style && style.parentNode) style.parentNode.removeChild(style);
                  return true;
                })();
                """.trimIndent()
            } else {
                val hex = ThemePreferences.formatHex(resolvedColor())
                """
                (function() {
                  var id = 'arena-ai-custom-background';
                  var style = document.getElementById(id);
                  if (!style) {
                    style = document.createElement('style');
                    style.id = id;
                    var parent = document.head || document.documentElement;
                    if (parent) parent.appendChild(style);
                  }
                  if (style.parentNode) {
                    style.textContent = 'html, body, #root, #__next { background-color: $hex !important; }';
                  }
                  return true;
                })();
                """.trimIndent()
            }
            webView.evaluateJavascript(script, null)
        } catch (_: Exception) {
            // The page may still be loading; onPageFinished will retry.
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

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SETTINGS && resultCode == RESULT_OK) {
            loadThemePreferences()
            applyThemeToViews()
            if (::webView.isInitialized) {
                webView.post { applyThemeToWebPage() }
            }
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
        private const val REQUEST_SETTINGS = 1001
    }
}
