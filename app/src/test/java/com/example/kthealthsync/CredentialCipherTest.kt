package com.example.kthealthsync

import com.example.kthealthsync.security.CredentialCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class CredentialCipherTest {

    private fun generateTestKey(): SecretKey {
        val gen = KeyGenerator.getInstance("AES")
        gen.init(256)
        return gen.generateKey()
    }

    @Test
    fun encryptAndDecryptRoundTripWithRandomIv() {
        val key = generateTestKey()
        val cipher = CredentialCipher(keyProvider = { key })

        val secret = "JSESSIONID=abc123; LOCALE=ru"
        val enc1 = cipher.encrypt(secret)
        val enc2 = cipher.encrypt(secret)

        assertTrue(cipher.isEncrypted(enc1))
        assertTrue(cipher.isEncrypted(enc2))
        assertNotEquals(enc1, enc2)
        assertFalse(enc1.contains("abc123"))
        assertEquals(secret, cipher.decrypt(enc1))
        assertEquals(secret, cipher.decrypt(enc2))
    }

    @Test
    fun legacyPlaintextValuesPassThroughUnchanged() {
        val key = generateTestKey()
        val cipher = CredentialCipher(keyProvider = { key })

        val legacyCookie = "JSESSIONID=legacy-plain-cookie"
        assertFalse(cipher.isEncrypted(legacyCookie))
        assertEquals(legacyCookie, cipher.decrypt(legacyCookie))
    }

    @Test
    fun emptyAndCorruptedValuesAreHandledSafely() {
        val key = generateTestKey()
        val cipher = CredentialCipher(keyProvider = { key })

        assertEquals("", cipher.encrypt(""))
        assertEquals("", cipher.decrypt(""))
        assertEquals("", cipher.decrypt("enc:v1:not-valid-base64!!!"))
        assertEquals("", cipher.decrypt("enc:v1:AAAA"))

        val otherCipher = CredentialCipher(keyProvider = { generateTestKey() })
        val enc = cipher.encrypt("sensitive-password-hash")
        assertEquals("", otherCipher.decrypt(enc))
    }
}
