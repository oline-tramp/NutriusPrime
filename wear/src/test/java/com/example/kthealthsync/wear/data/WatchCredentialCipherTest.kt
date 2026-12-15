package com.example.kthealthsync.wear.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class WatchCredentialCipherTest {

    private fun generateTestKey(): SecretKey {
        val gen = KeyGenerator.getInstance("AES")
        gen.init(256)
        return gen.generateKey()
    }

    @Test
    fun encryptDecryptAndLegacyPlaintextCompatibility() {
        val key = generateTestKey()
        val cipher = WatchCredentialCipher(keyProvider = { key })

        val secret = "watch-session-cookie"
        val enc1 = cipher.encrypt(secret)
        val enc2 = cipher.encrypt(secret)

        assertNotEquals(enc1, enc2)
        assertFalse(enc1.contains("watch-session"))
        assertEquals(secret, cipher.decrypt(enc1))
        assertEquals(secret, cipher.decrypt(enc2))
        assertEquals("legacy-plain", cipher.decrypt("legacy-plain"))
        assertEquals("", cipher.decrypt("enc:v1:corrupted"))
    }
}
