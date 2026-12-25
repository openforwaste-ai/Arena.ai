package ai.arena.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/** A minimal full-screen WebView app for the Arena web experience. */
class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var root: LinearLayout
    private lateinit var settingsHeader: FrameLayout
    private lateinit var settingsButton: TextView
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

        // The settings pill gets its own header instead of covering Arena content.
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        settingsHeader = FrameLayout(this)
        root.addView(
            settingsHeader,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52),
            ),
        )
        root.addView(
            webView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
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

        // Always start a fresh Arena page. Restoring old WebView state can crash
        // after an app update or when the saved page belongs to another client.
        webView.loadUrl(ARENA_URL)
    }

    /** A circular, theme-matched settings pill in a dedicated non-overlapping header. */
    @Suppress("DEPRECATION")
    private fun addSettingsButton() {
        settingsButton = TextView(this).apply {
            text = "\u22EE"
            textSize = 20f
            gravity = Gravity.CENTER
            contentDescription = "Settings"
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                dp(40),
                dp(40),
                Gravity.END or Gravity.CENTER_VERTICAL,
            ).apply {
                rightMargin = dp(12)
            }
            setOnClickListener {
                startActivityForResult(
                    Intent(this@MainActivity, SettingsActivity::class.java),
                    REQUEST_SETTINGS,
                )
            }
        }
        settingsHeader.addView(settingsButton)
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
        val headerColor = if (themeMode == ThemePreferences.MODE_CURRENT) {
            if (isSystemDark()) Color.rgb(17, 24, 39) else Color.WHITE
        } else {
            color
        }
        try {
            root.setBackgroundColor(headerColor)
            if (::settingsHeader.isInitialized) settingsHeader.setBackgroundColor(headerColor)
            webView.setBackgroundColor(if (themeMode == ThemePreferences.MODE_CURRENT) Color.WHITE else color)
            window.setBackgroundDrawable(ColorDrawable(headerColor))
            updateSettingsButton(headerColor)
        } catch (_: Exception) {
            // Optional theming must not prevent the WebView from opening.
        }
    }

    private fun updateSettingsButton(background: Int) {
        if (!::settingsButton.isInitialized) return
        val dark = isDark(background)
        val pillColor = if (dark) Color.rgb(45, 55, 72) else Color.rgb(239, 246, 255)
        settingsButton.setTextColor(if (dark) Color.WHITE else Color.BLACK)
        settingsButton.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            setColor(pillColor)
        }
    }

    private fun isDark(color: Int): Boolean {
        val luminance = (
            0.299 * Color.red(color) +
                0.587 * Color.green(color) +
                0.114 * Color.blue(color)
            ) / 255.0
        return luminance < 0.5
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
