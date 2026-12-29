package com.example.kthealthsync.domain.update

import com.example.kthealthsync.data.remote.GitHubAsset
import com.example.kthealthsync.data.remote.GitHubRelease
import com.example.kthealthsync.data.remote.GitHubReleaseService
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class AppUpdateManagerBehaviorTest {

    private class FakeStore(
        var cachedTag: String = "",
        var cachedUrl: String = "",
        var dismissedTag: String = "",
        var lastCheckTime: Long = 0L
    ) : UpdatePreferencesStore {
        override suspend fun getCachedUpdateTag(): String = cachedTag
        override suspend fun getCachedUpdateUrl(): String = cachedUrl
        override suspend fun getDismissedUpdateTag(): String = dismissedTag
        override suspend fun getLastUpdateCheckTime(): Long = lastCheckTime
        override suspend fun saveCachedUpdate(tag: String, url: String) {
            cachedTag = tag
            cachedUrl = url
        }
        override suspend fun saveDismissedUpdateTag(tag: String) {
            dismissedTag = tag
        }
        override suspend fun saveLastUpdateCheckTime(timestampMs: Long) {
            lastCheckTime = timestampMs
        }
    }

    private class FakeGitHubService(
        var handler: suspend () -> Response<GitHubRelease>
    ) : GitHubReleaseService {
        var calls = 0
        override suspend fun getLatestRelease(accept: String, userAgent: String): Response<GitHubRelease> {
            calls++
            return handler()
        }
    }

    private fun release(tag: String, withPhoneApk: Boolean = true): GitHubRelease {
        val assets = if (withPhoneApk) {
            listOf(
                GitHubAsset(
                    name = "NutriusPrime-$tag.apk",
                    browserDownloadUrl = "https://github.com/oline-tramp/NutriusPrime/releases/download/$tag/NutriusPrime-$tag.apk",
                    contentType = "application/vnd.android.package-archive",
                    size = 10_000_000L
                )
            )
        } else {
            emptyList()
        }
        return GitHubRelease(
            tagName = tag,
            name = "NutriusPrime $tag",
            body = "Notes",
            htmlUrl = "https://github.com/oline-tramp/NutriusPrime/releases/tag/$tag",
            publishedAt = "2026-12-29T09:00:00Z",
            assets = assets
        )
    }

    @Test
    fun warmResumeRechecksAfterCooldownAndShowsPromptWhenNewVersionArrives() = runTest {
        var now = 1_000_000L
        var remoteTag = "v2.68"
        val store = FakeStore()
        val service = FakeGitHubService { Response.success(release(remoteTag)) }

        val manager = AppUpdateManager(
            store = store,
            releaseService = service,
            currentVersion = "2.68",
            scope = backgroundScope,
            clock = { now }
        )

        // Initial check: up to date
        manager.checkForUpdatesNow(force = false)
        assertEquals(1, service.calls)
        assertTrue(manager.updateState.value is AppUpdateState.UpToDate)
        assertFalse(manager.showPrompt.value)

        // Resume 2 minutes later: throttled (still within 5-minute window)
        now += 2 * 60 * 1000L
        remoteTag = "v2.69"
        manager.checkForUpdatesNow(force = false)
        assertEquals(1, service.calls)

        // Resume 5 minutes after initial check: re-checks and shows prompt for v2.69
        now += 3 * 60 * 1000L
        manager.checkForUpdatesNow(force = false)
        assertEquals(2, service.calls)
        val state = manager.updateState.value as AppUpdateState.Available
        assertEquals("v2.69", state.displayVersion)
        assertTrue(manager.showPrompt.value)
    }

    @Test
    fun transientNetworkErrorRetriesImmediatelyOnNextResume() = runTest {
        var now = 1_000_000L
        var failNetwork = true
        val store = FakeStore(lastCheckTime = now - 10_000L)
        val service = FakeGitHubService {
            if (failNetwork) throw IOException("Offline")
            Response.success(release("v2.69"))
        }

        val manager = AppUpdateManager(
            store = store,
            releaseService = service,
            currentVersion = "2.68",
            scope = backgroundScope,
            clock = { now }
        )

        manager.checkForUpdatesNow(force = false)
        assertTrue(manager.updateState.value is AppUpdateState.Error)

        // Only 10 seconds later, user reconnects and resumes app -> retries immediately
        now += 10_000L
        failNetwork = false
        manager.checkForUpdatesNow(force = false)
        assertEquals(2, service.calls)
        assertTrue(manager.updateState.value is AppUpdateState.Available)
        assertTrue(manager.showPrompt.value)
    }

    @Test
    fun silentBackgroundRefreshPreservesAvailableUpdateWhenOffline() = runTest {
        var now = 1_000_000L
        var failNetwork = false
        val store = FakeStore()
        val service = FakeGitHubService {
            if (failNetwork) {
                Response.error(503, "unavailable".toResponseBody("text/plain".toMediaType()))
            } else {
                Response.success(release("v2.69"))
            }
        }

        val manager = AppUpdateManager(
            store = store,
            releaseService = service,
            currentVersion = "2.68",
            scope = backgroundScope,
            clock = { now }
        )

        manager.checkForUpdatesNow(force = false)
        assertTrue(manager.updateState.value is AppUpdateState.Available)
        assertTrue(manager.showPrompt.value)

        // 10 minutes later, background check hits 503 -> Available banner stays intact!
        now += 10 * 60 * 1000L
        failNetwork = true
        manager.checkForUpdatesNow(force = false)
        assertEquals(2, service.calls)
        assertTrue(manager.updateState.value is AppUpdateState.Available)
        assertTrue(manager.showPrompt.value)
    }

    @Test
    fun releaseWithoutPhoneApkYetIsNotCachedAndRetriesOnNextResume() = runTest {
        var now = 1_000_000L
        var apkAttached = false
        val store = FakeStore()
        val service = FakeGitHubService {
            Response.success(release("v2.69", withPhoneApk = apkAttached))
        }

        val manager = AppUpdateManager(
            store = store,
            releaseService = service,
            currentVersion = "2.68",
            scope = backgroundScope,
            clock = { now }
        )

        // Release published, APK still uploading
        manager.checkForUpdatesNow(force = false)
        assertEquals("", store.cachedTag)
        assertEquals(0L, store.lastCheckTime)
        assertFalse(manager.showPrompt.value)

        // 30 seconds later APK upload finishes -> next resume detects it immediately
        now += 30_000L
        apkAttached = true
        manager.checkForUpdatesNow(force = false)
        assertEquals(2, service.calls)
        val state = manager.updateState.value as AppUpdateState.Available
        assertTrue(state.downloadUrl.endsWith(".apk"))
        assertTrue(manager.showPrompt.value)
    }

    @Test
    fun installedCachedUpdateClearsCacheAndStillChecksForNewerRelease() = runTest {
        val now = 1_000_000L
        val store = FakeStore(
            cachedTag = "v2.68",
            cachedUrl = "https://github.com/oline-tramp/NutriusPrime/releases/download/v2.68/NutriusPrime-v2.68.apk",
            dismissedTag = "v2.68",
            lastCheckTime = now - 60_000L // Checked 1 min ago before installing v2.68
        )
        val service = FakeGitHubService { Response.success(release("v2.69")) }

        // User just installed v2.68 while v2.69 is already out
        val manager = AppUpdateManager(
            store = store,
            releaseService = service,
            currentVersion = "2.68",
            scope = backgroundScope,
            clock = { now }
        )

        manager.checkForUpdatesNow(force = false)
        assertEquals(1, service.calls)
        val state = manager.updateState.value as AppUpdateState.Available
        assertEquals("v2.69", state.displayVersion)
        assertTrue(manager.showPrompt.value)
    }
}
