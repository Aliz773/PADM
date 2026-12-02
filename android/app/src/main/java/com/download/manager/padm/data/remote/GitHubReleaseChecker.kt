package com.download.manager.padm.data.remote

import android.os.Build
import com.download.manager.padm.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

data class GitHubReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long,
    val contentType: String
)

data class GitHubRelease(
    val tagName: String,
    val versionName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val publishedAt: String,
    val assets: List<GitHubReleaseAsset>
)

class GitHubReleaseException(
    val reason: Reason,
    message: String? = null
) : IOException(message) {

    enum class Reason {
        NOT_FOUND,
        RATE_LIMITED,
        INVALID_RESPONSE,
        NETWORK
    }
}

/**
 * Reads the latest published release of the PADM repository on GitHub.
 *
 * The checker only relies on public, unauthenticated endpoints. GitHub allows
 * 60 requests per hour for those, so callers should cache the result and only
 * force a refresh when the user explicitly asks for one.
 */
object GitHubReleaseChecker {

    const val USER_AGENT = "PADM-Android-Update"

    private const val API_BASE = "https://api.github.com/repos"

    /** Finds the first version-looking part of a tag such as `PADM-v1.2.0`. */
    private val versionPattern = Regex(
        """[vV]?(\d+(?:\.\d+){0,3}(?:[-+][0-9A-Za-z.\-]+)?)"""
    )

    private val abiAliases = mapOf(
        "arm64-v8a" to listOf("arm64-v8a", "arm64", "aarch64"),
        "armeabi-v7a" to listOf("armeabi-v7a", "armv7", "armeabi", "arm32"),
        "x86_64" to listOf("x86_64", "x64", "amd64"),
        "x86" to listOf("x86", "i386", "i686")
    )

    private val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

    suspend fun fetchLatest(repo: String = BuildConfig.UPDATE_REPO): Result<GitHubRelease> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(requestLatest(repo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: GitHubReleaseException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(GitHubReleaseException(GitHubReleaseException.Reason.NETWORK, e.message))
            }
        }

    private fun requestLatest(repo: String): GitHubRelease {
        val request = Request.Builder()
            .url("$API_BASE/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", USER_AGENT)
            .build()

        NetworkModule.getClient().newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw when (response.code) {
                    404 -> GitHubReleaseException(
                        GitHubReleaseException.Reason.NOT_FOUND,
                        "No published release for $repo"
                    )
                    403, 429 -> GitHubReleaseException(
                        GitHubReleaseException.Reason.RATE_LIMITED,
                        "GitHub returned HTTP ${response.code}"
                    )
                    else -> GitHubReleaseException(
                        GitHubReleaseException.Reason.NETWORK,
                        "GitHub returned HTTP ${response.code}"
                    )
                }
            }

            val payload = response.body?.string().orEmpty()
            if (payload.isBlank()) {
                throw GitHubReleaseException(
                    GitHubReleaseException.Reason.INVALID_RESPONSE,
                    "Empty response"
                )
            }

            val json = try {
                JSONObject(payload)
            } catch (e: Exception) {
                throw GitHubReleaseException(
                    GitHubReleaseException.Reason.INVALID_RESPONSE,
                    e.message
                )
            }

            val tag = json.optString("tag_name").trim()
            if (tag.isBlank()) {
                throw GitHubReleaseException(
                    GitHubReleaseException.Reason.INVALID_RESPONSE,
                    "Release has no tag"
                )
            }

            return GitHubRelease(
                tagName = tag,
                versionName = normalizeVersionName(tag),
                name = json.optString("name").ifBlank { tag },
                body = json.optString("body").orEmpty(),
                htmlUrl = json.optString("html_url").orEmpty(),
                publishedAt = json.optString("published_at").orEmpty(),
                assets = parseAssets(json.optJSONArray("assets"))
            )
        }
    }

    private fun parseAssets(array: JSONArray?): List<GitHubReleaseAsset> {
        if (array == null) return emptyList()
        val result = ArrayList<GitHubReleaseAsset>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val name = item.optString("name").trim()
            val url = item.optString("browser_download_url").trim()
            if (name.isBlank() || url.isBlank()) continue
            result.add(
                GitHubReleaseAsset(
                    name = name,
                    downloadUrl = url,
                    size = item.optLong("size", 0L).coerceAtLeast(0L),
                    contentType = item.optString("content_type").orEmpty()
                )
            )
        }
        return result
    }

    /**
     * "v1.2.3" -> "1.2.3" and "PADM-v1.2.3" -> "1.2.3". A tag that does not
     * contain a version-looking part is returned without its leading `v`.
     */
    fun normalizeVersionName(raw: String): String {
        val value = raw.trim()
        versionPattern.find(value)?.let { match ->
            return match.groupValues[1]
        }
        return if (value.startsWith("v", ignoreCase = true)) value.drop(1) else value
    }

    /**
     * Semver-ish comparison that tolerates tags such as `v1.2`, `1.2.3` and
     * `1.2.3-beta`. A final release always beats a pre-release of the same
     * core version.
     */
    fun isNewer(latest: String, current: String): Boolean {
        val latestNormalized = normalizeVersionName(latest)
        val currentNormalized = normalizeVersionName(current)
        val latestParts = versionParts(latestNormalized)
        val currentParts = versionParts(currentNormalized)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false

        val size = maxOf(latestParts.size, currentParts.size)
        for (index in 0 until size) {
            val newest = latestParts.getOrElse(index) { 0 }
            val installed = currentParts.getOrElse(index) { 0 }
            if (newest != installed) return newest > installed
        }

        val latestPreRelease = latestNormalized.contains('-')
        val currentPreRelease = currentNormalized.contains('-')
        return currentPreRelease && !latestPreRelease
    }

    private fun versionParts(raw: String): List<Int> {
        val core = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (core.isBlank()) return emptyList()
        return core.split('.')
            .map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    }

    /**
     * Chooses the APK that matches the device's primary ABI. A universal APK
     * wins over an APK built for a different architecture, and a debug asset is
     * only used when nothing else is available.
     */
    fun selectApkAsset(
        release: GitHubRelease,
        abis: List<String> = Build.SUPPORTED_ABIS.toList()
    ): GitHubReleaseAsset? {
        val candidates = release.assets.filter { asset ->
            val lower = asset.name.lowercase(Locale.ROOT)
            lower.endsWith(".apk") &&
                !lower.endsWith(".apk.sha256") &&
                !lower.endsWith(".apk.asc")
        }
        if (candidates.isEmpty()) return null

        // Never prefer a debug build when a release build is published next to
        // it; the debug APK is larger and not meant for daily use.
        val releaseCandidates = candidates.filterNot {
            it.name.contains("debug", ignoreCase = true)
        }
        val pool = if (releaseCandidates.isNotEmpty()) releaseCandidates else candidates

        var best: GitHubReleaseAsset? = null
        var bestScore = 0

        pool.forEach { asset ->
            val lower = asset.name.lowercase(Locale.ROOT)
            val universal = lower.contains("universal") ||
                lower.contains("noarch") ||
                lower.contains("-all-") ||
                lower.contains("_all_")

            var score = if (universal) 60 else 0

            abis.forEachIndexed { index, abi ->
                val aliases = abiAliases[abi.lowercase(Locale.ROOT)] ?: listOf(abi.lowercase(Locale.ROOT))
                if (aliases.any { lower.contains(it) }) {
                    score = maxOf(score, 100 - index * 10)
                }
            }

            val mentionsKnownAbi = knownAbis.any { lower.contains(it) }
            if (!universal && !mentionsKnownAbi) {
                // No architecture marker: likely a universal or a plain APK.
                score = maxOf(score, 20)
            }

            if (lower.contains("debug")) score -= 15
            if (lower.contains("release")) score += 2

            if (score > bestScore) {
                bestScore = score
                best = asset
            }
        }

        return best
    }

    fun defaultRepo(): String = BuildConfig.UPDATE_REPO
}
