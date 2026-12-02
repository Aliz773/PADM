package com.download.manager.padm.presentation.browser

import org.json.JSONObject
import java.net.URI
import java.util.Locale

/**
 * In-page video discovery.
 *
 * The old implementation only looked at network URLs ending in .mp4. That
 * catches ad creatives (they are usually plain MP4 files) but misses the real
 * player, which is normally a <video> element fed by MSE/blob or an HLS
 * manifest. This detector follows what dedicated video downloaders do:
 *
 *  - watch every <video> element (including shadow DOM),
 *  - report its current source, <source> renditions and quality labels,
 *  - update the report on play/pause/metadata changes,
 *  - ignore tiny players and short ad creatives,
 *  - leave the network sniffer as a fallback for HLS manifests.
 */
object VideoDetector {

    private val AD_HOST_SUFFIXES = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "adsrvr.org",
        "exoclick.com",
        "exoclick.net",
        "juicyads.com",
        "trafficjunky.net",
        "trafficjunky.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "hilltopads.net",
        "clickadu.com",
        "adcash.com",
        "adnium.com",
        "royalads.net",
        "yektanet.com",
        "tapsell.ir",
        "mediaad.org"
    )

    private val AD_PATH_TOKENS = listOf(
        "/ads/", "/ad/", "/advert", "/advertisement", "/preroll", "/pre-roll",
        "/vast", "/vpaid", "/popunder", "/pop-up", "/popup", "/banner/",
        "/sponsor/", "/sponsored/", "/promo/", "/promotion/", "/trafficjunky",
        "/exoclick", "/juicyads", "/propellerads", "/adsterra", "/hilltopads",
        "/clickadu", "/adcash", "/adnium", "/royalads", "/adserver", "/adframe"
    )

    private val MEDIA_EXTENSIONS = setOf(
        "mp4", "m4v", "webm", "ogv", "mov", "mkv", "flv", "avi"
    )

    private val STREAM_EXTENSIONS = setOf("m3u8")

    fun isMediaUrl(url: String): Boolean {
        val extension = extensionOf(url)
        return extension in MEDIA_EXTENSIONS || extension in STREAM_EXTENSIONS
    }

    fun isStreamUrl(url: String): Boolean = extensionOf(url) in STREAM_EXTENSIONS

    fun isDirectVideoUrl(url: String): Boolean = extensionOf(url) in MEDIA_EXTENSIONS

    fun isAdLike(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        if (AD_HOST_SUFFIXES.any { host == it || host.endsWith(".$it") }) return true
        val path = uri.rawPath?.lowercase(Locale.ROOT).orEmpty()
        val query = uri.rawQuery?.lowercase(Locale.ROOT).orEmpty()
        return AD_PATH_TOKENS.any { path.contains(it) || query.contains(it) }
    }

    /**
     * Direct MP4s are only promoted when they look like the page's own media.
     * Third-party ad clips are usually served from unrelated hosts.
     */
    fun looksLikeMainDirectMedia(url: String, pageUrl: String): Boolean {
        if (!isDirectVideoUrl(url) || isAdLike(url)) return false
        val mediaUri = runCatching { URI(url) }.getOrNull() ?: return false
        val pageUri = runCatching { URI(pageUrl) }.getOrNull() ?: return true
        val mediaHost = mediaUri.host?.lowercase(Locale.ROOT).orEmpty()
        val pageHost = pageUri.host?.lowercase(Locale.ROOT).orEmpty()
        if (mediaHost.isBlank() || pageHost.isBlank()) return true
        if (mediaHost == pageHost || registrableDomain(mediaHost) == registrableDomain(pageHost)) {
            return true
        }
        val path = mediaUri.rawPath?.lowercase(Locale.ROOT).orEmpty()
        val file = path.substringAfterLast('/')
        val looksLikeVideo = listOf(
            "video", "media", "stream", "download", "original", "full",
            "1080", "720", "480", "360", "2160", "1440"
        ).any { path.contains(it) }
        val looksLikeAd = listOf("preview", "sample", "trailer", "thumb", "teaser")
            .any { file.contains(it) }
        return looksLikeVideo && !looksLikeAd
    }

    fun parseReport(json: String): VideoReport? {
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val sources = mutableListOf<VideoVariant>()
        val seen = HashSet<String>()

        fun addSource(
            rawUrl: String,
            label: String,
            width: Int,
            height: Int,
            bitrate: Long,
            format: String
        ) {
            val url = rawUrl.trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) return
            if (url.length > 2048 || !seen.add(url)) return
            sources += VideoVariant(
                url = url,
                label = label.trim().take(40),
                width = width.coerceAtLeast(0),
                height = height.coerceAtLeast(0),
                bitrate = bitrate.coerceAtLeast(0),
                format = format.trim().take(40),
                isStream = isStreamUrl(url)
            )
        }

        val mainUrl = obj.optString("url")
        val width = obj.optInt("width", 0)
        val height = obj.optInt("height", 0)

        obj.optJSONArray("sources")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val sourceWidth = item.optInt("width", 0)
                val sourceHeight = item.optInt("height", 0)
                val label = item.optString("label").ifBlank {
                    qualityLabel(sourceWidth, sourceHeight)
                }
                addSource(
                    item.optString("url"),
                    label,
                    sourceWidth,
                    sourceHeight,
                    item.optLong("bitrate", 0),
                    item.optString("type")
                )
            }
        }

        if (mainUrl.startsWith("http")) {
            addSource(
                mainUrl,
                qualityLabel(width, height),
                width,
                height,
                0,
                ""
            )
        }

        if (sources.isEmpty()) return null

        val key = obj.optString("key").ifBlank { sources.first().url }
        val duration = obj.optDouble("duration", 0.0)
        return VideoReport(
            key = key.take(120),
            url = sources.first().url,
            pageUrl = obj.optString("pageUrl"),
            title = obj.optString("title").trim().take(180),
            durationSeconds = if (duration.isFinite() && duration > 0) duration else 0.0,
            width = width,
            height = height,
            playing = obj.optBoolean("playing", false),
            poster = obj.optString("poster").takeIf { it.startsWith("http") }.orEmpty(),
            blob = obj.optBoolean("blob", false),
            sources = sources.take(12)
        )
    }

    private fun extensionOf(url: String): String {
        val clean = url.substringBefore('#').substringBefore('?')
        return clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
    }

    private fun registrableDomain(host: String): String {
        val parts = host.split('.').filter { it.isNotBlank() }
        return when {
            parts.size >= 3 && parts[parts.size - 2].length <= 3 -> parts.takeLast(3).joinToString(".")
            parts.size >= 2 -> parts.takeLast(2).joinToString(".")
            else -> host
        }
    }

    val SCRIPT: String = """
        (function () {
            if (window.__padmVideoDetector) {
                try { window.__padmVideoDetector.scan(); } catch (e) {}
                return;
            }
            var bridge = window.PadmVideo;
            if (!bridge || typeof bridge.onReport !== 'function') return;

            var seq = 0;
            var lastSignature = {};
            var lastSentAt = {};
            var adSelector = [
                'ins.adsbygoogle', '[id*="google_ads"]', '[class*="adsbygoogle"]',
                '[class*="advert"]', '[id*="advert"]', '[class*="preroll"]',
                '[id*="preroll"]', '[class*="pre-roll"]', '[class*="vast-ad"]',
                '[class*="ima-ad"]', '[class*="ad-container"]', '[class*="ad-wrapper"]',
                '[class*="adWrapper"]', '[data-ad]'
            ].join(',');

            function absolute(value) {
                if (!value) return '';
                try { return new URL(value, location.href).href; } catch (e) { return ''; }
            }

            function quality(w, h) {
                if (h >= 2160) return '4K';
                if (h >= 1440) return '2K';
                if (h >= 1080) return '1080p';
                if (h >= 720) return '720p';
                if (h >= 480) return '480p';
                if (h >= 360) return '360p';
                return h > 0 ? (h + 'p') : '';
            }

            function labelFor(el, w, h) {
                var raw = el.getAttribute('label') || el.getAttribute('data-quality') ||
                    el.getAttribute('data-res') || el.getAttribute('title') || '';
                if (raw) return String(raw).substring(0, 40);
                var size = el.getAttribute('size') || el.getAttribute('data-size') || '';
                var match = /([0-9]+)\s*[x×]\s*([0-9]+)/i.exec(size);
                if (match) return quality(parseInt(match[1], 10), parseInt(match[2], 10));
                var res = el.getAttribute('res') || '';
                if (res) {
                    var resMatch = /([0-9]+)\s*[x×]\s*([0-9]+)/i.exec(res);
                    if (resMatch) return quality(parseInt(resMatch[1], 10), parseInt(resMatch[2], 10));
                    if (/^[0-9]+$/.test(res)) return res + 'p';
                }
                return quality(w, h);
            }

            function isAd(v) {
                try {
                    if (v.closest(adSelector)) return true;
                } catch (e) {}
                return false;
            }

            function collect(v) {
                if (!v || v.tagName !== 'VIDEO' || isAd(v)) return;

                var w = v.videoWidth || 0;
                var h = v.videoHeight || 0;
                var rect;
                try { rect = v.getBoundingClientRect(); } catch (e) {
                    rect = { width: v.clientWidth || 0, height: v.clientHeight || 0,
                        top: 0, left: 0, bottom: 0, right: 0 };
                }
                var cw = rect.width || v.clientWidth || 0;
                var ch = rect.height || v.clientHeight || 0;
                var vw = Math.max(document.documentElement.clientWidth || 0, window.innerWidth || 0);
                var vh = Math.max(document.documentElement.clientHeight || 0, window.innerHeight || 0);
                var screenArea = Math.max(1, vw * vh);
                var area = cw * ch;
                var onScreen = rect.bottom > 0 && rect.top < vh && rect.right > 0 && rect.left < vw;
                var duration = isFinite(v.duration) && v.duration > 0 ? v.duration : 0;
                var playing = !v.paused && !v.ended && v.readyState >= 2;
                var big = area >= screenArea * 0.055 || w >= 640 || h >= 360;

                if (w > 0 && (w < 240 || h < 120)) return;
                if (cw > 0 && cw < 200) return;
                if (duration > 0 && duration < 6) return;
                if (duration > 0 && duration < 10 && !big) return;
                if (!big && !playing) return;
                if (!onScreen && !playing) return;

                var sources = [];
                function add(raw, label, sw, sh, type) {
                    var url = absolute(raw);
                    if (!url || url.indexOf('http') !== 0 || url.length > 2048) return;
                    for (var i = 0; i < sources.length; i++) {
                        if (sources[i].url === url) return;
                    }
                    sources.push({
                        url: url,
                        label: label || '',
                        width: sw || 0,
                        height: sh || 0,
                        type: type || ''
                    });
                }

                var main = absolute(v.currentSrc || v.src || '');
                add(main, labelFor(v, w, h), w, h, v.getAttribute('type') || '');

                var list = v.querySelectorAll('source');
                for (var i = 0; i < list.length; i++) {
                    var s = list[i];
                    var sw = parseInt(s.getAttribute('data-width') || s.getAttribute('width') || '0', 10) || 0;
                    var sh = parseInt(s.getAttribute('data-height') || s.getAttribute('height') || '0', 10) || 0;
                    add(s.src || s.getAttribute('src'), labelFor(s, sw, sh), sw, sh, s.type || '');
                }

                if (!sources.length) {
                    var dataSrc = v.getAttribute('data-src') ||
                        v.getAttribute('data-video-src') || '';
                    if (dataSrc) add(dataSrc, labelFor(v, w, h), w, h, '');
                }

                if (!sources.length && !playing) return;

                var key = v.__padmKey;
                if (!key) {
                    key = 'pv' + (++seq) + '_' + Math.random().toString(36).slice(2, 8);
                    v.__padmKey = key;
                }

                var payload = {
                    key: key,
                    url: main,
                    pageUrl: location.href,
                    title: (document.title || '').trim(),
                    duration: duration,
                    width: w,
                    height: h,
                    playing: playing,
                    poster: absolute(v.poster || v.getAttribute('poster') || ''),
                    sources: sources,
                    blob: main.indexOf('blob:') === 0
                };

                var signature = [main, sources.length, Math.round(duration), w, h, playing ? 1 : 0].join('|');
                var now = Date.now();
                if (lastSignature[key] === signature && now - (lastSentAt[key] || 0) < 6000) return;
                lastSignature[key] = signature;
                lastSentAt[key] = now;
                try { bridge.onReport(JSON.stringify(payload)); } catch (e) {}
            }

            function bind(v) {
                if (!v || v.__padmBound) return;
                v.__padmBound = true;
                ['play', 'playing', 'pause', 'ended', 'loadedmetadata',
                    'durationchange', 'resize', 'emptied', 'loadeddata'].forEach(function (name) {
                    v.addEventListener(name, function () {
                        setTimeout(function () { collect(v); }, 90);
                    }, { passive: true });
                });
                collect(v);
            }

            function scan() {
                try {
                    var videos = document.querySelectorAll('video');
                    for (var i = 0; i < videos.length; i++) {
                        bind(videos[i]);
                        collect(videos[i]);
                    }
                } catch (e) {}
            }

            function scanShadowRoots() {
                try {
                    var all = document.querySelectorAll('*');
                    var limit = Math.min(all.length, 3500);
                    for (var i = 0; i < limit; i++) {
                        var root = all[i].shadowRoot;
                        if (!root) continue;
                        var videos = root.querySelectorAll('video');
                        for (var j = 0; j < videos.length; j++) {
                            bind(videos[j]);
                            collect(videos[j]);
                        }
                    }
                } catch (e) {}
            }

            var scanTimer = 0;
            function scheduleScan() {
                if (scanTimer) return;
                scanTimer = setTimeout(function () {
                    scanTimer = 0;
                    scan();
                }, 250);
            }

            try {
                new MutationObserver(scheduleScan).observe(
                    document.documentElement || document,
                    { childList: true, subtree: true }
                );
            } catch (e) {}

            window.__padmVideoDetector = { scan: scan };
            scan();
            setInterval(scan, 2000);
            setInterval(scanShadowRoots, 4000);
            document.addEventListener('visibilitychange', scan, { passive: true });
        })();
    """.trimIndent()
}
