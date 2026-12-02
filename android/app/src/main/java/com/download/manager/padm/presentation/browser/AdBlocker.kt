package com.download.manager.padm.presentation.browser

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.webkit.WebResourceResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class BlockedHost(val host: String, val count: Int)

data class AdBlockStats(
    val pageCount: Int = 0,
    val totalCount: Int = 0,
    val hosts: List<BlockedHost> = emptyList()
)

/**
 * Dependency-free request blocker for the built-in browser.
 *
 * Two layers work together:
 *  - a curated list of Iranian/global ad networks (available immediately)
 *  - the EasyList "ad servers" domain list shipped in assets (~44k hosts),
 *    loaded once on a background thread
 *
 * Brave-style safety rules matter more than a huge blocklist:
 *  - the main document is never blocked,
 *  - resources that belong to the page's own site are never blocked,
 *  - the user can turn Shields off for a single site and the choice is
 *    remembered. This is what keeps login/API/payment pages working when a
 *    path rule happens to match a first-party script.
 */
object AdBlocker {

    private const val SITE_PREFS = "padm_adblock_sites"
    private const val KEY_ALLOWED_SITES = "allowed_sites"

    /** Host lookups repeat for every subresource, so cache the suffix scan. */
    private val hostCache = ConcurrentHashMap<String, Boolean>()
    private val loading = AtomicBoolean(false)
    private val blockedRequests = AtomicInteger(0)
    private val pageHostCounts = ConcurrentHashMap<String, AtomicInteger>()
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _stats = MutableStateFlow(AdBlockStats())
    val stats: StateFlow<AdBlockStats> = _stats.asStateFlow()

    /**
     * Incremented whenever the per-site allowlist changes so the browser can
     * recompose the shield icon without polling SharedPreferences.
     */
    private val _siteVersion = MutableStateFlow(0)
    val siteVersion: StateFlow<Int> = _siteVersion.asStateFlow()

    @Volatile
    private var listDomains: Set<String>? = null

    private var sitePrefs: SharedPreferences? = null
    private val allowedSites = Collections.synchronizedSet(HashSet<String>())

    val blockedCount: Int get() = blockedRequests.get()

    /** Brave-style counters are per page; the total stays for the session. */
    fun resetPageStats() {
        pageHostCounts.clear()
        publishStats()
    }

    private fun recordBlocked(host: String) {
        val safeHost = host.ifBlank { "unknown" }
        blockedRequests.incrementAndGet()
        pageHostCounts.computeIfAbsent(safeHost) { AtomicInteger(0) }.incrementAndGet()
        publishStats()
    }

    private fun publishStats() {
        val hosts = pageHostCounts.entries
            .sortedByDescending { it.value.get() }
            .take(30)
            .map { BlockedHost(it.key, it.value.get()) }
        _stats.value = AdBlockStats(
            pageCount = pageHostCounts.values.sumOf { it.get() },
            totalCount = blockedRequests.get(),
            hosts = hosts
        )
    }

    private val curatedDomains = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "google-analytics.com",
        "googletagmanager.com",
        "adservice.google.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "adsrvr.org",
        "applovin.com",
        "appnexus.com",
        "casalemedia.com",
        "chartboost.com",
        "criteo.com",
        "criteo.net",
        "inmobi.com",
        "ironsrc.com",
        "moatads.com",
        "mopub.com",
        "openx.net",
        "outbrain.com",
        "pubmatic.com",
        "rubiconproject.com",
        "scorecardresearch.com",
        "taboola.com",
        "tapjoy.com",
        "unityads.unity3d.com",
        "vungle.com",
        "adcolony.com",
        "startapp.com",
        "adsafeprotected.com",
        "quantserve.com",
        "quantcount.com",
        "hotjar.com",
        "mixpanel.com",
        "segment.io",
        "segment.com",
        "amplitude.com",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "kochava.com",
        "chartbeat.com",
        "connect.facebook.net",
        "app-measurement.com",
        "yektanet.com",
        "yektanet.ir",
        "tapsell.ir",
        "tapsell.com",
        "mediaad.org",
        "mediaad.ir",
        "sabavision.com",
        "adad.ir",
        "clickyab.com",
        "anetwork.ir",
        "adivery.com",
        "adrelax.ir",
        "parsads.com",
        "sahandads.com",
        "dornika.com",
        "adx.ir",
        "ads.ir",
        "onlineads.ir",
        "adnet.ir",
        "adserver.ir",
        "advertise.ir",
        "tabnakads.com",
        "khabaronlineads.com",
        "adsgostar.com",
        "adsgram.ir"
    )

    /** Sub-domains that are almost always dedicated ad/tracking servers. */
    private val blockedHostPrefixes = listOf(
        "ads.",
        "ad.",
        "adserver.",
        "adservice.",
        "banner.",
        "banners.",
        "track.",
        "tracking.",
        "analytics.",
        "telemetry.",
        "pixel.",
        "stats.",
        "metrics.",
        "promo.",
        "sponsor.",
        "sponsored."
    )

    /**
     * Path rules are only consulted for third-party requests. They used to run
     * for every host, which blocked first-party modules such as
     * `https://gofile.io/js/core/analytics.js` and left the whole page on its
     * loading spinner.
     */
    private val blockedPathSnippets = listOf(
        "/adserver",
        "/ads/",
        "/ads?",
        "/ad_banner",
        "/advert/",
        "/advertisement",
        "/adframe/",
        "/adsystem/",
        "/banners/",
        "/popunder",
        "/prebid",
        "/pagead/",
        "/adsbygoogle",
        "/gpt.js",
        "/pubads",
        "/analytics.js",
        "/gtag/js",
        "/tracking/",
        "/tracker/",
        "/telemetry/",
        "/beacon/",
        "/collect?v=",
        "/api/stats/ads",
        "/ptracking",
        "/impression/",
        "/pixel.gif",
        "/pixel.png"
    )

    /** Common multi-label public suffixes used for the per-site key. */
    private val secondLevelSuffixes = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk",
        "com.au", "net.au", "org.au",
        "co.jp", "co.kr", "com.br", "com.tr", "com.cn",
        "com.mx", "co.in", "co.nz", "co.za", "com.sg",
        "com.hk", "com.tw", "com.ar", "com.co", "com.pe"
    )

    /** Loads the larger EasyList host set and the saved site exceptions. */
    fun preload(context: Context) {
        if (sitePrefs == null) {
            sitePrefs = context.applicationContext
                .getSharedPreferences(SITE_PREFS, Context.MODE_PRIVATE)
            allowedSites.addAll(
                sitePrefs?.getStringSet(KEY_ALLOWED_SITES, emptySet()).orEmpty()
            )
        }
        if (listDomains != null || !loading.compareAndSet(false, true)) return
        preloadScope.launch {
            runCatching {
                val domains = HashSet<String>(50_000)
                context.assets.open("adblock_domains.txt").bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        val value = line.trim()
                        if (value.isNotEmpty()) domains.add(value)
                    }
                }
                listDomains = domains
                hostCache.clear()
            }
        }
    }

    /**
     * Returns the registrable-ish site key for a URL or host. It is used for
     * the "Shields off for this site" exception, so a setting made on
     * `www.example.com` also covers `cdn.example.com`.
     */
    fun siteHost(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val host = runCatching { Uri.parse(raw).host }.getOrNull()
            ?: raw.substringAfter("://").substringBefore('/').substringBefore(':')
        return host
            ?.lowercase()
            ?.trimEnd('.')
            ?.takeIf { it.isNotBlank() }
            ?.let(::siteKeyFromHost)
    }

    fun isSiteAllowed(url: String?): Boolean {
        val key = siteHost(url) ?: return false
        return allowedSites.contains(key)
    }

    /**
     * Stores/removes a per-site exception. Returns true when the state changed.
     */
    fun setSiteAllowed(url: String?, allowed: Boolean): Boolean {
        val key = siteHost(url) ?: return false
        val changed = if (allowed) allowedSites.add(key) else allowedSites.remove(key)
        if (!changed) return false
        sitePrefs?.edit()
            ?.putStringSet(KEY_ALLOWED_SITES, HashSet(allowedSites))
            ?.apply()
        _siteVersion.value += 1
        return true
    }

    fun shouldBlock(
        url: String,
        pageUrl: String? = null,
        isMainFrame: Boolean = false
    ): Boolean {
        // A main document must always load. Blocking it produces a blank page
        // with no way to recover from inside the browser.
        if (isMainFrame) return false
        if (isSiteAllowed(pageUrl)) return false

        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false

        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false

        // Never touch a page's own resources. A first-party module called
        // `analytics.js` is part of the site, not an ad network.
        if (isFirstPartyHost(pageUrl, host)) return false

        if (isBlockedHost(host)) {
            recordBlocked(host)
            return true
        }

        if (host == "facebook.com" || host.endsWith(".facebook.com")) {
            if (uri.path?.equals("/tr", ignoreCase = true) == true) {
                recordBlocked(host)
                return true
            }
        }

        val path = uri.encodedPath?.lowercase().orEmpty()
        val query = uri.query?.lowercase().orEmpty()
        if (blockedPathSnippets.any { path.contains(it) }) {
            recordBlocked(host)
            return true
        }
        if (query.contains("ad_type=") ||
            query.contains("adunit=") ||
            query.contains("adslot=") ||
            query.contains("ad_id=") ||
            query.contains("adzone=") ||
            query.contains("adnetwork=")
        ) {
            recordBlocked(host)
            return true
        }

        return false
    }

    /**
     * True when [host] is the page host or one of its subdomains. The site key
     * comparison also covers sibling subdomains such as a CDN or download
     * host that shares the same registrable domain.
     */
    fun isFirstPartyHost(pageUrl: String?, host: String): Boolean {
        val pageHost = pageUrl
            ?.let { runCatching { Uri.parse(it).host }.getOrNull() }
            ?.lowercase()
            ?.trimEnd('.')
            ?: return false
        if (host == pageHost) return true
        if (host.endsWith(".$pageHost") || pageHost.endsWith(".$host")) return true
        return siteKeyFromHost(host) == siteKeyFromHost(pageHost)
    }

    internal fun siteKeyFromHost(host: String): String {
        val clean = host.lowercase().trimEnd('.')
        if (clean.isEmpty()) return clean
        if (clean.contains(':') || clean.all { it.isDigit() || it == '.' }) return clean
        val parts = clean.split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return clean
        val lastTwo = parts.takeLast(2).joinToString(".")
        return if (lastTwo in secondLevelSuffixes) {
            parts.takeLast(3).joinToString(".")
        } else {
            lastTwo
        }
    }

    private fun isBlockedHost(host: String): Boolean {
        hostCache[host]?.let { return it }

        val domains = listDomains
        var blocked = curatedDomains.contains(host) || domains?.contains(host) == true

        if (!blocked) {
            var index = host.indexOf('.')
            while (index > 0 && index < host.length - 1) {
                val parent = host.substring(index + 1)
                if (curatedDomains.contains(parent) || domains?.contains(parent) == true) {
                    blocked = true
                    break
                }
                index = host.indexOf('.', index + 1)
            }
        }

        if (!blocked) {
            blocked = blockedHostPrefixes.any { host.startsWith(it) }
        }

        if (hostCache.size > 4_000) hostCache.clear()
        hostCache[host] = blocked
        return blocked
    }

    /**
     * A blocked resource still has to look like a valid (empty) resource. A
     * JavaScript module served as `text/plain` is rejected by strict module
     * loaders, so the MIME type is chosen from the URL.
     */
    fun emptyResponse(url: String = ""): WebResourceResponse {
        val path = runCatching { Uri.parse(url).path }.getOrNull()?.lowercase().orEmpty()
        val headers = mapOf(
            "Access-Control-Allow-Origin" to "*",
            "Cache-Control" to "no-store"
        )
        return when {
            path.endsWith(".js") || path.endsWith(".mjs") ->
                WebResourceResponse(
                    "application/javascript", "utf-8", 200, "OK", headers,
                    ByteArrayInputStream(ByteArray(0))
                )
            path.endsWith(".css") ->
                WebResourceResponse(
                    "text/css", "utf-8", 200, "OK", headers,
                    ByteArrayInputStream(ByteArray(0))
                )
            path.endsWith(".json") ->
                WebResourceResponse(
                    "application/json", "utf-8", 200, "OK", headers,
                    ByteArrayInputStream("{}".toByteArray())
                )
            path.endsWith(".png") || path.endsWith(".gif") ||
                path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                path.endsWith(".webp") ->
                WebResourceResponse(
                    "image/gif", null, 200, "OK", headers,
                    ByteArrayInputStream(TRANSPARENT_GIF)
                )
            else ->
                WebResourceResponse(
                    "text/plain", "utf-8", 200, "OK", headers,
                    ByteArrayInputStream(ByteArray(0))
                )
        }
    }

    /**
     * Cosmetic filtering. Broad substring selectors such as
     * `[class*="advert"]` were removed because they can hide legitimate page
     * sections; the request blocker handles the real ad hosts.
     */
    val cosmeticScript: String = """
        (function() {
            if (window.__padmAdBlock) return;
            window.__padmAdBlock = true;
            var css = [
                'ins.adsbygoogle,.adsbygoogle',
                '[id^="google_ads"],[id^="div-gpt-ad"],[id^="aswift_"]',
                'iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"]',
                'iframe[src*="adservice.google"],iframe[src*="amazon-adsystem"]',
                'iframe[src*="yektanet"],iframe[src*="tapsell"],iframe[src*="mediaad"]',
                '[id^="ad-slot"],[class^="ad-slot"],[class*=" ad-slot"]',
                '[id*="banner-ad"],[class*="banner-ad"]',
                '[class*="yektanet"],[id*="yektanet"]',
                '[class*="tapsell"],[id*="tapsell"]',
                '[class*="mediaad"],[id*="mediaad"]',
                '[id^="taboola"],[class*="taboola"]',
                '[id^="outbrain"],[class*="outbrain"]',
                'a[href*="clickyab.com"],a[href*="yektanet.com"],a[href*="tapsell.ir"]'
            ].join(',') + '{display:none!important;visibility:hidden!important}';
            var style = document.createElement('style');
            style.type = 'text/css';
            style.appendChild(document.createTextNode(css));
            (document.head || document.documentElement).appendChild(style);
        })();
    """.trimIndent()

    private val TRANSPARENT_GIF = byteArrayOf(
        0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00, 0x01, 0x00,
        0x80.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0x21, 0xF9.toByte(), 0x04, 0x01, 0x00, 0x00, 0x00, 0x00,
        0x2C, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00, 0x02, 0x02,
        0x44, 0x01, 0x00, 0x3B
    )
}
