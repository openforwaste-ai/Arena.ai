package ai.arena.app

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.util.Arrays
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** WebView request filtering backed by the bundled comprehensive domain list. */
internal class ArenaWebViewClient(
    private val onPageFinished: (WebView?, String?) -> Unit = { _, _ -> },
) : WebViewClient() {
    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onPageFinished(view, url)
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        val uri = request?.url ?: return null
        if (!AdBlocker.shouldBlock(uri)) return null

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

    /*
     * Store 64-bit hashes instead of retaining 90,000 strings. The asset is
     * pre-sorted at build time, so loading does not parse or sort the list.
     */
    @Volatile
    private var blockedHashes: LongArray = fallbackDomains
        .map { hashDomain(it) }
        .toLongArray()
        .also { Arrays.sort(it) }

    @Volatile
    private var loaded = false

    /* Cache only after loading completes, so fallback decisions cannot become stale. */
    private val hostCache = ConcurrentHashMap<String, Boolean>()
    private const val MAX_CACHED_HOSTS = 4096
    private const val MAX_INDEX_ENTRIES = 200_000

    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        try {
            val hashes = context.assets.open("adblock_hashes.bin").use { input ->
                DataInputStream(input).use { data ->
                    val count = data.readInt()
                    require(count in 1..MAX_INDEX_ENTRIES) { "Invalid adblock index" }
                    val values = LongArray(count)
                    for (index in values.indices) {
                        values[index] = data.readLong()
                    }
                    values
                }
            }
            blockedHashes = hashes
        } catch (_: Exception) {
            // Keep the fallback hashes if the asset cannot be read.
        } catch (_: OutOfMemoryError) {
            // Keep the fallback hashes on low-memory devices.
        }
        loaded = true
    }

    fun shouldBlock(uri: Uri): Boolean {
        val host = uri.host
            ?.lowercase(Locale.ROOT)
            ?.removeSuffix(".")
            ?: return false

        // The index is immutable after loaded becomes true.
        val cacheEnabled = loaded
        if (cacheEnabled) {
            val cached = hostCache[host]
            if (cached != null) return cached
        }

        val blocked = shouldBlockHost(host)
        if (cacheEnabled) {
            if (hostCache.size >= MAX_CACHED_HOSTS) hostCache.clear()
            hostCache[host] = blocked
        }
        return blocked
    }

    private fun shouldBlockHost(host: String): Boolean {
        // Never block Arena's own site or API subdomains.
        if (host == "arena.ai" || host.endsWith(".arena.ai")) return false

        var candidate = host
        while (true) {
            if (containsHash(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
        }
    }

    private fun containsHash(domain: String): Boolean {
        val hashes = blockedHashes
        return Arrays.binarySearch(hashes, hashDomain(domain)) >= 0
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
