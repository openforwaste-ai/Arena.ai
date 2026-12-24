package ai.arena.app

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.util.Arrays
import java.util.Locale

/** WebView request filtering backed by the bundled comprehensive domain list. */
internal class ArenaWebViewClient : WebViewClient() {
    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        val url = request?.url?.toString() ?: return null
        if (!AdBlocker.shouldBlock(url)) return null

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

    /*
     * Store 64-bit hashes instead of retaining 90,000 strings. This keeps the
     * comprehensive list small in memory and avoids startup memory pressure.
     */
    @Volatile
    private var blockedHashes: LongArray = fallbackDomains
        .map { hashDomain(it) }
        .toLongArray()
        .also { Arrays.sort(it) }

    @Volatile
    private var loaded = false

    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        try {
            var hashes = LongArray(100_000)
            var count = 0
            context.assets.open("adblock_domains.txt").bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    val domain = line.trim()
                    if (domain.isNotEmpty() && !domain.startsWith("#")) {
                        if (count == hashes.size) {
                            hashes = hashes.copyOf(hashes.size * 2)
                        }
                        hashes[count] = hashDomain(domain)
                        count++
                    }
                }
            }
            if (count > 0) {
                val sorted = hashes.copyOf(count)
                Arrays.sort(sorted)
                blockedHashes = sorted
            }
        } catch (_: Exception) {
            // Keep the fallback hashes if the asset cannot be read.
        } catch (_: OutOfMemoryError) {
            // Keep the fallback hashes on low-memory devices.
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

        var candidate = host
        while (true) {
            if (containsHash(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
        }
    }

    private fun containsHash(domain: String): Boolean =
        Arrays.binarySearch(blockedHashes, hashDomain(domain)) >= 0

    private fun matchesAny(host: String, domains: Set<String>): Boolean {
        var candidate = host
        while (true) {
            if (domains.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
        }
    }

    /** FNV-1a 64-bit hash, computed consistently for list entries and requested hosts. */
    private fun hashDomain(domain: String): Long {
        var hash = 0xcbf29ce484222325uL.toLong()
        for (char in domain) {
            hash = (hash xor char.code.toLong()) * 0x100000001b3L
        }
        return hash
    }
}
