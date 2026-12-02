package com.download.manager.padm

import com.download.manager.padm.data.remote.GitHubRelease
import com.download.manager.padm.data.remote.GitHubReleaseAsset
import com.download.manager.padm.data.remote.GitHubReleaseChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseCheckerTest {

    @Test
    fun newerVersionIsDetected() {
        assertTrue(GitHubReleaseChecker.isNewer("1.1.0", "1.0"))
        assertTrue(GitHubReleaseChecker.isNewer("v2.0", "1.9.9"))
        assertTrue(GitHubReleaseChecker.isNewer("1.0.1", "1.0"))
        assertTrue(GitHubReleaseChecker.isNewer("PADM-v1.2.0", "1.1.0"))
    }

    @Test
    fun tagPrefixIsNormalized() {
        assertEquals("1.2.0", GitHubReleaseChecker.normalizeVersionName("PADM-v1.2.0"))
        assertEquals("1.2.0", GitHubReleaseChecker.normalizeVersionName("v1.2.0"))
        assertEquals("1.2.0-beta", GitHubReleaseChecker.normalizeVersionName("release-1.2.0-beta"))
    }

    @Test
    fun sameOrOlderVersionIsNotNewer() {
        assertFalse(GitHubReleaseChecker.isNewer("1.0", "1.0"))
        assertFalse(GitHubReleaseChecker.isNewer("v1.0.0", "1.0"))
        assertFalse(GitHubReleaseChecker.isNewer("0.9.9", "1.0"))
        assertFalse(GitHubReleaseChecker.isNewer("", "1.0"))
    }

    @Test
    fun finalReleaseBeatsPreRelease() {
        assertTrue(GitHubReleaseChecker.isNewer("1.2.0", "1.2.0-beta"))
        assertFalse(GitHubReleaseChecker.isNewer("1.2.0-beta", "1.2.0"))
    }

    @Test
    fun arm64AssetWinsOnArm64Device() {
        val release = release(
            asset("PADM-1.1.0-armeabi-v7a.apk"),
            asset("PADM-1.1.0-arm64-v8a.apk"),
            asset("PADM-1.1.0-x86_64.apk")
        )
        assertEquals(
            "PADM-1.1.0-arm64-v8a.apk",
            GitHubReleaseChecker.selectApkAsset(release, listOf("arm64-v8a", "armeabi-v7a"))?.name
        )
    }

    @Test
    fun universalAssetWinsWhenNoAbiMatches() {
        val release = release(
            asset("PADM-1.1.0-universal.apk"),
            asset("PADM-1.1.0-x86_64.apk")
        )
        assertEquals(
            "PADM-1.1.0-universal.apk",
            GitHubReleaseChecker.selectApkAsset(release, listOf("arm64-v8a"))?.name
        )
    }

    @Test
    fun unsupportedAbiOnlyReturnsNull() {
        val release = release(asset("PADM-1.1.0-x86_64.apk"))
        assertNull(GitHubReleaseChecker.selectApkAsset(release, listOf("arm64-v8a")))
    }

    @Test
    fun releaseAssetIsPreferredOverDebugAsset() {
        val release = release(
            asset("PADM-1.1.0-arm64-v8a-debug.apk"),
            asset("PADM-1.1.0-release.apk")
        )
        assertEquals(
            "PADM-1.1.0-release.apk",
            GitHubReleaseChecker.selectApkAsset(release, listOf("arm64-v8a"))?.name
        )
    }

    @Test
    fun checksumFilesAreIgnored() {
        val release = release(
            asset("PADM-1.1.0-arm64-v8a.apk.sha256"),
            asset("PADM-1.1.0-arm64-v8a.apk")
        )
        assertEquals(
            "PADM-1.1.0-arm64-v8a.apk",
            GitHubReleaseChecker.selectApkAsset(release, listOf("arm64-v8a"))?.name
        )
    }

    private fun asset(name: String): GitHubReleaseAsset {
        return GitHubReleaseAsset(
            name = name,
            downloadUrl = "https://example.com/$name",
            size = 1024L,
            contentType = "application/vnd.android.package-archive"
        )
    }

    private fun release(vararg assets: GitHubReleaseAsset): GitHubRelease {
        return GitHubRelease(
            tagName = "v1.1.0",
            versionName = "1.1.0",
            name = "PADM 1.1.0",
            body = "Release notes",
            htmlUrl = "https://example.com/release",
            publishedAt = "2026-11-28T00:00:00Z",
            assets = assets.toList()
        )
    }
}
