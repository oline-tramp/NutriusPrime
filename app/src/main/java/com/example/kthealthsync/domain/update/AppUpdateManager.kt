package com.example.kthealthsync.domain.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.example.kthealthsync.BuildConfig
import com.example.kthealthsync.PreferencesManager
import com.example.kthealthsync.data.remote.GitHubRelease
import com.example.kthealthsync.data.remote.GitHubReleaseService
import com.example.kthealthsync.domain.util.VersionComparator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

internal interface UpdatePreferencesStore {
    suspend fun getCachedUpdateTag(): String
    suspend fun getCachedUpdateUrl(): String
    suspend fun getDismissedUpdateTag(): String
    suspend fun getLastUpdateCheckTime(): Long
    suspend fun saveCachedUpdate(tag: String, url: String)
    suspend fun saveDismissedUpdateTag(tag: String)
    suspend fun saveLastUpdateCheckTime(timestampMs: Long)
}

private class PreferencesManagerUpdateStore(
    private val prefs: PreferencesManager
) : UpdatePreferencesStore {
    override suspend fun getCachedUpdateTag(): String = prefs.cachedUpdateTagFlow.first()
    override suspend fun getCachedUpdateUrl(): String = prefs.cachedUpdateUrlFlow.first()
    override suspend fun getDismissedUpdateTag(): String = prefs.dismissedUpdateTagFlow.first()
    override suspend fun getLastUpdateCheckTime(): Long = prefs.lastUpdateCheckTimeFlow.first()
    override suspend fun saveCachedUpdate(tag: String, url: String) = prefs.saveCachedUpdate(tag, url)
    override suspend fun saveDismissedUpdateTag(tag: String) = prefs.saveDismissedUpdateTag(tag)
    override suspend fun saveLastUpdateCheckTime(timestampMs: Long) = prefs.saveLastUpdateCheckTime(timestampMs)
}

sealed interface AppUpdateState {
    object Idle : AppUpdateState
    object Checking : AppUpdateState
    data class Available(
        val release: GitHubRelease,
        val displayVersion: String,
        val downloadUrl: String
    ) : AppUpdateState
    object UpToDate : AppUpdateState
    data class Error(val message: String?) : AppUpdateState
}

sealed interface DownloadState {
    object Idle : DownloadState
    data class Downloading(val progressPercent: Int) : DownloadState
    data class ReadyToInstall(val apkFile: File) : DownloadState
    data class Error(val message: String) : DownloadState
}

class AppUpdateManager internal constructor(
    private val store: UpdatePreferencesStore,
    private val releaseService: GitHubReleaseService = GitHubReleaseService.create(),
    private val currentVersion: String = BuildConfig.VERSION_NAME,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    constructor(
        preferencesManager: PreferencesManager,
        releaseService: GitHubReleaseService = GitHubReleaseService.create(),
        currentVersion: String = BuildConfig.VERSION_NAME,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    ) : this(
        store = PreferencesManagerUpdateStore(preferencesManager),
        releaseService = releaseService,
        currentVersion = currentVersion,
        scope = scope
    )

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _showPrompt = MutableStateFlow(false)
    val showPrompt: StateFlow<Boolean> = _showPrompt.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    private val checkMutex = Mutex()
    private val initJob: Job = scope.launch {
        try {
            val cachedTag = store.getCachedUpdateTag()
            val cachedUrl = store.getCachedUpdateUrl()
            val dismissedTag = store.getDismissedUpdateTag()

            if (cachedTag.isNotBlank()) {
                if (VersionComparator.isNewer(currentVersion, cachedTag) &&
                    cachedUrl.endsWith(".apk", ignoreCase = true) &&
                    isAllowedUpdateUrl(cachedUrl)
                ) {
                    val displayVer = VersionComparator.formatDisplayVersion(cachedTag)
                    _updateState.value = AppUpdateState.Available(
                        release = GitHubRelease(
                            tagName = cachedTag,
                            name = null,
                            body = null,
                            htmlUrl = cachedUrl,
                            publishedAt = null,
                            assets = null
                        ),
                        displayVersion = displayVer,
                        downloadUrl = cachedUrl
                    )
                    if (dismissedTag != cachedTag) {
                        _showPrompt.value = true
                    }
                } else {
                    // Already updated to this version or newer (or stale non-APK cache)
                    logDebug("Cached update $cachedTag no longer valid (current=$currentVersion). Clearing cache.")
                    store.saveCachedUpdate("", "")
                    if (!VersionComparator.isNewer(currentVersion, cachedTag)) {
                        store.saveDismissedUpdateTag("")
                    }
                    _updateState.value = AppUpdateState.Idle
                    _showPrompt.value = false
                }
            }
        } catch (e: Exception) {
            logError("Failed to load cached update", e)
        }
    }

    private fun logDebug(message: String) {
        runCatching { Log.d(TAG, message) }
    }

    private fun logError(message: String, throwable: Throwable? = null) {
        runCatching {
            if (throwable != null) Log.e(TAG, message, throwable) else Log.e(TAG, message)
        }
    }

    companion object {
        private const val TAG = "AppUpdateManager"
        internal const val CHECK_INTERVAL_MS = 5 * 60 * 1000L // 5 minutes
        private val ALLOWED_DOWNLOAD_HOSTS = setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )

        internal fun isAllowedUpdateUrl(url: String): Boolean {
            val parsed = runCatching { java.net.URI(url) }.getOrNull() ?: return false
            if (!parsed.scheme.equals("https", ignoreCase = true)) return false
            val host = parsed.host?.lowercase(java.util.Locale.ROOT) ?: return false
            return host in ALLOWED_DOWNLOAD_HOSTS
        }

        internal fun hasApkZipHeader(file: File): Boolean {
            if (!file.exists() || file.length() < 4) return false
            return try {
                val header = ByteArray(4)
                file.inputStream().use { it.read(header) } == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            } catch (_: Exception) {
                false
            }
        }

        @Volatile
        private var instance: AppUpdateManager? = null

        fun getInstance(context: Context): AppUpdateManager {
            return instance ?: synchronized(this) {
                val app = context.applicationContext as? com.example.kthealthsync.NutriusApplication
                val prefs = app?.preferencesManager ?: PreferencesManager(context.applicationContext)
                instance ?: AppUpdateManager(prefs).also {
                    instance = it
                }
            }
        }
    }

    fun checkForUpdates(force: Boolean = false) {
        scope.launch {
            checkForUpdatesNow(force)
        }
    }

    internal suspend fun checkForUpdatesNow(force: Boolean = false) {
        initJob.join()

        if (force) {
            checkMutex.lock()
        } else if (!checkMutex.tryLock()) {
            logDebug("Skipping background update check: another check is already in flight")
            return
        }

        try {
            val previousState = _updateState.value
            if (!force && previousState !is AppUpdateState.Idle && previousState !is AppUpdateState.Error) {
                val lastCheckTime = store.getLastUpdateCheckTime()
                val elapsed = clock() - lastCheckTime
                if (elapsed in 0 until CHECK_INTERVAL_MS) {
                    logDebug("Skipping update check: last check was ${elapsed / 1000}s ago")
                    return
                }
            }

            logDebug("Starting update check (force=$force, currentVersion=$currentVersion)")
            val shouldShowChecking = force || previousState is AppUpdateState.Idle || previousState is AppUpdateState.Error
            if (shouldShowChecking) {
                _updateState.value = AppUpdateState.Checking
            }

            try {
                val response = releaseService.getLatestRelease()
                if (response.isSuccessful) {
                    val release = response.body()
                    logDebug("Received GitHub release: ${release?.tagName}")

                    if (release != null && VersionComparator.isNewer(currentVersion, release.tagName)) {
                        val downloadUrl = release.phoneApkDownloadUrl
                        if (downloadUrl == null) {
                            logDebug("Newer release ${release.tagName} has no phone APK asset yet; will retry later")
                            if (shouldShowChecking) {
                                _updateState.value = if (force) AppUpdateState.UpToDate else previousState
                            }
                            return
                        }

                        store.saveLastUpdateCheckTime(clock())
                        val displayVer = VersionComparator.formatDisplayVersion(release.tagName)
                        logDebug("Newer version available: $displayVer, downloadUrl=$downloadUrl")
                        store.saveCachedUpdate(release.tagName, downloadUrl)
                        _updateState.value = AppUpdateState.Available(
                            release = release,
                            displayVersion = displayVer,
                            downloadUrl = downloadUrl
                        )

                        val dismissedTag = store.getDismissedUpdateTag()
                        if (force || dismissedTag != release.tagName) {
                            logDebug("Displaying update prompt banner")
                            _showPrompt.value = true
                        } else {
                            logDebug("Update prompt dismissed previously for $dismissedTag")
                        }
                    } else {
                        store.saveLastUpdateCheckTime(clock())
                        logDebug("App is up to date (current=$currentVersion, remote=${release?.tagName})")
                        store.saveCachedUpdate("", "")
                        _updateState.value = AppUpdateState.UpToDate
                        _showPrompt.value = false
                    }
                } else if (response.code() == 404) {
                    logDebug("GitHub release 404 (no releases found)")
                    store.saveLastUpdateCheckTime(clock())
                    _updateState.value = AppUpdateState.UpToDate
                    _showPrompt.value = false
                } else {
                    logError("GitHub release error HTTP ${response.code()}: ${response.message()}")
                    if (shouldShowChecking) {
                        _updateState.value = AppUpdateState.Error("HTTP ${response.code()}: ${response.message()}")
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                logError("Update check failed: ${e.message}", e)
                if (shouldShowChecking) {
                    _updateState.value = AppUpdateState.Error(e.localizedMessage ?: "Network error")
                }
            }
        } finally {
            checkMutex.unlock()
        }
    }

    fun dismissPrompt() {
        _showPrompt.value = false
        val state = _updateState.value
        if (state is AppUpdateState.Available) {
            scope.launch {
                store.saveDismissedUpdateTag(state.release.tagName)
            }
        }
    }

    fun downloadAndInstall(context: Context, downloadUrl: String, displayVersion: String) {
        if (_downloadState.value is DownloadState.Downloading) return
        if (!isAllowedUpdateUrl(downloadUrl)) {
            _downloadState.value = DownloadState.Error("Untrusted update URL")
            return
        }

        scope.launch {
            _downloadState.value = DownloadState.Downloading(0)
            try {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                // Clean up any old downloaded APK files
                updatesDir.listFiles()?.forEach { it.delete() }

                val safeVersion = displayVersion.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val targetFile = File(updatesDir, "NutriusPrime-$safeVersion.apk")
                Log.d(TAG, "Downloading $downloadUrl to ${targetFile.absolutePath}")

                val client = OkHttpClient.Builder()
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()

                val request = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "NutriusPrime-Android")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}: ${response.message}")
                    }
                    if (!isAllowedUpdateUrl(response.request.url.toString())) {
                        throw IOException("Redirected to untrusted host")
                    }
                    val body = response.body ?: throw IOException("Empty response body")
                    val contentLength = body.contentLength()

                    body.byteStream().use { input ->
                        targetFile.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            var bytesRead: Int
                            var totalBytesRead = 0L
                            var lastReportedPercent = -1

                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                totalBytesRead += bytesRead
                                if (contentLength > 0) {
                                    val percent = ((totalBytesRead * 100) / contentLength).toInt().coerceIn(0, 100)
                                    if (percent != lastReportedPercent) {
                                        lastReportedPercent = percent
                                        _downloadState.value = DownloadState.Downloading(percent)
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (!hasApkZipHeader(targetFile)) {
                    targetFile.delete()
                    throw IOException("Downloaded file is not a valid APK")
                }

                Log.d(TAG, "Download finished successfully, launching installer")
                _downloadState.value = DownloadState.ReadyToInstall(targetFile)

                withContext(Dispatchers.Main) {
                    installApk(context, targetFile)
                    // Hide the prompt once installation is started
                    _showPrompt.value = false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Native download failed", e)
                _downloadState.value = DownloadState.Error(e.localizedMessage ?: "Download failed")
                withContext(Dispatchers.Main) {
                    // Fallback to browser if native streaming failed
                    openUpdateInBrowser(context, downloadUrl)
                }
            }
        }
    }

    fun installApk(context: Context, apkFile: File) {
        try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch package installer", e)
        }
    }

    fun openUpdateInBrowser(context: Context, downloadUrl: String) {
        if (!isAllowedUpdateUrl(downloadUrl)) return
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun downloadWearApk(context: Context, downloadUrl: String, displayVersion: String) {
        if (!isAllowedUpdateUrl(downloadUrl)) return
        try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            val uri = Uri.parse(downloadUrl)
            val safeVersion = displayVersion.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val fileName = "NutriusPrime-Wear-$safeVersion.apk"
            val request = android.app.DownloadManager.Request(uri).apply {
                setTitle("NutriusPrime Wear $displayVersion")
                setDescription("Загрузка обновления для часов...")
                setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            dm.enqueue(request)
            android.widget.Toast.makeText(context, "Скачивание $fileName начато в Загрузки", android.widget.Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.e(TAG, "DownloadManager failed, falling back to browser", e)
            openUpdateInBrowser(context, downloadUrl)
        }
    }
}
