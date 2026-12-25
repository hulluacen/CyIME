package com.kingzcheung.xime.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCatalogTest {

    private fun asset(name: String, size: Long = 100, digest: String? = "sha256:ABCDEF") =
        """{"name":"$name","size":$size,"browser_download_url":"https://github.com/hulluacen/CyIME/releases/download/x/$name"${digest?.let { ",\"digest\":\"$it\"" } ?: ""}}"""

    private fun release(tag: String, vararg assets: String, draft: Boolean = false, prerelease: Boolean = false) =
        """{"tag_name":"$tag","draft":$draft,"prerelease":$prerelease,"html_url":"https://github.com/hulluacen/CyIME/releases/tag/$tag","assets":[${assets.joinToString(",")}]}"""

    private val releases = "[" + listOf(
        release("0.3.0", asset("HuIME-0.3.0-arm64-v8a.apk"), draft = true),
        release("windows-2026.10.30", asset("HuIME-Windows-Setup.exe")),
        release("0.2.0", asset("HuIME-0.2.0-arm64-v8a.apk", 76000000), asset("HuIME-0.2.0-full-arm64-v8a.apk", 506000000)),
        release("models", asset("cyime_gloss-v12.tsv")),
        release("0.1.0", asset("HuIME-0.1.0-arm64-release.apk")),
        release("0.9.0", asset("HuIME-0.9.0-arm64-v8a.apk"), prerelease = true),
    ).joinToString(",") + "]"

    @Test
    fun pointsToForkRepository() {
        assertEquals("https://api.github.com/repos/hulluacen/CyIME/releases?per_page=30", AppUpdateCatalog.RELEASES_API)
        assertEquals("https://github.com/hulluacen/CyIME/releases", AppUpdateCatalog.RELEASES_PAGE)
        assertEquals(AppUpdateCatalog.RELEASES_PAGE, AppUpdateCatalog.releasesPage(domestic = true))
        assertEquals(AppUpdateCatalog.RELEASES_PAGE, AppUpdateCatalog.releasesPage(domestic = false))
    }

    @Test
    fun picksNewestPublishedHuimeReleaseWithoutOtherEdition() {
        val latest = AppUpdateCatalog.latest(releases, full = false, abis = listOf("arm64-v8a", "armeabi-v7a"))!!
        assertEquals("0.2.0", latest.version)
        assertEquals("HuIME-0.2.0-arm64-v8a.apk", latest.asset!!.name)
        assertEquals(76000000L, latest.asset!!.sizeBytes)
        assertEquals("abcdef", latest.asset!!.sha256)
        assertEquals("https://github.com/hulluacen/CyIME/releases/tag/0.2.0", latest.pageUrl)
        assertNull(latest.otherEdition)
    }

    @Test
    fun matchesArm64ReleaseAndUniversalFallback() {
        val arm64Release = "[" + release("0.2.1", asset("HuIME-0.2.1-arm64-release.apk", 73250000)) + "]"
        assertEquals(
            "HuIME-0.2.1-arm64-release.apk",
            AppUpdateCatalog.latest(arm64Release, full = false, abis = listOf("arm64-v8a"))!!.asset!!.name,
        )

        val universal = "[" + release("0.2.2", asset("HuIME-0.2.2-arm64-v8a.apk"), asset("HuIME-0.2.2-universal.apk")) + "]"
        assertEquals(
            "HuIME-0.2.2-universal.apk",
            AppUpdateCatalog.latest(universal, full = false, abis = listOf("x86_64"))!!.asset!!.name,
        )
    }

    @Test
    fun ignoresUpstreamCyimeAndDebugApks() {
        val upstreamList = "[" + release("1.16.13", asset("CyIME-1.16.13-arm64-v8a.apk")) + "]"
        assertNull(AppUpdateCatalog.latest(upstreamList, false, listOf("arm64-v8a"))!!.asset)

        val debugList = "[" + release("0.2.0", asset("HuIME-0.2.0-debug-arm64-v8a.apk")) + "]"
        assertNull(AppUpdateCatalog.latest(debugList, false, listOf("arm64-v8a"))!!.asset)
    }

    @Test
    fun noReleasesAtAll() {
        assertNull(AppUpdateCatalog.latest("[]", false, listOf("arm64-v8a")))
        assertNull(AppUpdateCatalog.latest("""{"message":"Not Found"}""", false, listOf("arm64-v8a")))
    }

    @Test
    fun versionsCompareNumerically() {
        assertTrue(AppUpdateCatalog.isNewer("0.2.0", "0.1.0"))
        assertTrue(AppUpdateCatalog.isNewer("0.10.0", "0.2.9"))
        assertFalse(AppUpdateCatalog.isNewer("0.1.0", "0.1.0"))
        assertFalse(AppUpdateCatalog.isNewer("models", "0.1.0"))
    }

    @Test
    fun apkFileVersionParsesHuimeOnly() {
        assertEquals("0.1.0", AppUpdateCatalog.versionOfApk("HuIME-0.1.0-arm64-release.apk"))
        assertEquals("0.2.0", AppUpdateCatalog.versionOfApk("HuIME-0.2.0-arm64-v8a.apk.part"))
        assertNull(AppUpdateCatalog.versionOfApk("CyIME-1.16.13-arm64-v8a.apk"))
    }

    @Test
    fun withMirrorDoesNotInjectUpstreamModelScope() {
        val latest = AppUpdateCatalog.latest(releases, false, listOf("arm64-v8a"))!!
        val mirrored = AppUpdateCatalog.withMirror(latest, fromModelScope = false)
        assertTrue(mirrored.asset!!.mirrors.isEmpty())
    }

    @Test
    fun fdroidInstallsAreStoreManaged() {
        assertTrue(AppUpdateCatalog.isStoreInstaller("org.fdroid.fdroid"))
        assertFalse(AppUpdateCatalog.isStoreInstaller(null))
        assertFalse(AppUpdateCatalog.isStoreInstaller("com.google.android.packageinstaller"))
    }
}
