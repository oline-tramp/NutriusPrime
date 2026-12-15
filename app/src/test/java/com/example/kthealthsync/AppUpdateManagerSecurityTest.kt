package com.example.kthealthsync

import com.example.kthealthsync.domain.update.AppUpdateManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppUpdateManagerSecurityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun allowedUpdateUrlAcceptsHttpsGithubHostsOnly() {
        assertTrue(
            AppUpdateManager.isAllowedUpdateUrl(
                "https://github.com/Olinetramp/NutriusPrime/releases/download/v2.47/NutriusPrime-v2.47.apk"
            )
        )
        assertTrue(
            AppUpdateManager.isAllowedUpdateUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/12345"
            )
        )
        assertTrue(
            AppUpdateManager.isAllowedUpdateUrl(
                "https://release-assets.githubusercontent.com/asset.apk"
            )
        )
        assertFalse(
            AppUpdateManager.isAllowedUpdateUrl(
                "http://github.com/Olinetramp/NutriusPrime/releases/download/v2.47/NutriusPrime-v2.47.apk"
            )
        )
        assertFalse(
            AppUpdateManager.isAllowedUpdateUrl(
                "https://evil-github.com/NutriusPrime.apk"
            )
        )
        assertFalse(
            AppUpdateManager.isAllowedUpdateUrl(
                "https://github.com.evil.example/NutriusPrime.apk"
            )
        )
        assertFalse(AppUpdateManager.isAllowedUpdateUrl("file:///sdcard/evil.apk"))
        assertFalse(AppUpdateManager.isAllowedUpdateUrl("not a url"))
    }

    @Test
    fun apkZipHeaderCheckValidatesMagicBytes() {
        val validApk = tempFolder.newFile("valid.apk")
        validApk.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00))
        assertTrue(AppUpdateManager.hasApkZipHeader(validApk))

        val htmlErrorPage = tempFolder.newFile("error.apk")
        htmlErrorPage.writeText("<html><body>404 Not Found</body></html>")
        assertFalse(AppUpdateManager.hasApkZipHeader(htmlErrorPage))

        val tinyFile = tempFolder.newFile("tiny.apk")
        tinyFile.writeBytes(byteArrayOf(0x50, 0x4B))
        assertFalse(AppUpdateManager.hasApkZipHeader(tinyFile))
    }
}
