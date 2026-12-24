package ai.arena.app

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.util.Locale

/** WebView request filtering backed by the bundled comprehensive domain list. */
internal class ArenaWebViewClient : WebViewClient() {
    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        val url = request?.url?.toString() ?: return null
        if (!AdBlocker.shouldBlock(url)) return null

        // Return an empty response for blocked requests without affecting Arena's own domains.
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            ByteArrayInputStream(ByteArray(0)),
        )
    }
}

internal object AdBlocker {
    private val fallbackDomains = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "adservice.google.com",
        "taboola.com",
        "outbrain.com",
        "adnxs.com",
        "pubmatic.com",
        "rubiconproject.com",
        "criteo.com",
        "crwdcntrl.net",
        "demdex.net",
        "scorecardresearch.com",
        "quantserve.com",
    )

    private val allowedDomains = setOf("arena.ai")

    @Volatile
    private var blockedDomains: Set<String> = fallbackDomains

    @Volatile
    private var loaded = false

    /** Loads the bundled list once. The small fallback list remains available if reading fails. */
    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        try {
            val domains = HashSet<String>(100_000)
            context.assets.open("adblock_domains.txt").bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    val domain = line.trim()
                    if (domain.isNotEmpty() && !domain.startsWith("#")) {
                        domains.add(domain)
                    }
                }
            }
            if (domains.isNotEmpty()) {
                blockedDomains = domains
            }
        } catch (_: Exception) {
            // Keep the fallback list rather than disabling filtering or crashing startup.
        } catch (_: OutOfMemoryError) {
            // The full list is optional; retain the small fallback on low-memory devices.
        }
        loaded = true
    }

    fun shouldBlock(url: String): Boolean {
        val host = Uri.parse(url).host
            ?.lowercase(Locale.ROOT)
            ?.removeSuffix(".")
            ?: return false

        // Never block Arena's own site or API subdomains.
        if (matchesAny(host, allowedDomains)) return false
        return matchesAny(host, blockedDomains)
    }

    /** Checks the exact host and each parent domain with hash lookups, not a linear scan. */
    private fun matchesAny(host: String, domains: Set<String>): Boolean {
        var candidate = host
        while (true) {
            if (domains.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
        }
    }
}
