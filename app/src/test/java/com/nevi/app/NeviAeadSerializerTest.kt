package com.nevi.app

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.crypto.tink.Aead
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.GeneralSecurityException

class NeviAeadSerializerTest {

    /** Aead falso determinístico: XOR + checksum + tamanho do AD. */
    private class FakeAead : Aead {
        override fun encrypt(plaintext: ByteArray, associatedData: ByteArray?): ByteArray {
            val ad = associatedData ?: ByteArray(0)
            val body = plaintext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
            val checksum = body.fold(0) { acc, b -> acc + b }.toByte()
            return byteArrayOf(ad.size.toByte()) + body + checksum
        }

        override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray?): ByteArray {
            val ad = associatedData ?: ByteArray(0)
            if (ciphertext.size < 2 || ciphertext[0].toInt() != ad.size) {
                throw GeneralSecurityException("associated data mismatch")
            }
            val body = ciphertext.copyOfRange(1, ciphertext.size - 1)
            val checksum = body.fold(0) { acc, b -> acc + b }.toByte()
            if (checksum != ciphertext[ciphertext.size - 1]) {
                throw GeneralSecurityException("checksum mismatch")
            }
            return body.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        }
    }

    private fun serializer(ad: String = "nevi_secure") = NeviAeadSerializer(
        aead = FakeAead(),
        associatedData = ad.encodeToByteArray()
    )

    @Test
    fun roundTripPreservesPreferencesAndHidesPlaintext() = runBlocking {
        val key = stringPreferencesKey("groq_api_key")
        val otherKey = stringPreferencesKey("openrouter_api_key")
        val prefs = mutablePreferencesOf(
            key to "secret-value-123",
            otherKey to "other-secret-456"
        )
        val out = ByteArrayOutputStream()
        serializer().writeTo(prefs, out)
        val ciphertext = out.toByteArray()
        val asText = String(ciphertext, Charsets.ISO_8859_1)
        assertFalse(asText.contains("secret-value-123"))
        assertFalse(asText.contains("other-secret-456"))
        val restored = serializer().readFrom(ByteArrayInputStream(ciphertext))
        assertEquals("secret-value-123", restored[key])
        assertEquals("other-secret-456", restored[otherKey])
    }

    @Test
    fun emptyInputReturnsDefault() = runBlocking {
        val restored = serializer().readFrom(ByteArrayInputStream(ByteArray(0)))
        assertTrue(restored.asMap().isEmpty())
        assertEquals(serializer().defaultValue, restored)
    }

    @Test
    fun corruptCiphertextThrowsCorruptionException() = runBlocking {
        val key = stringPreferencesKey("groq_api_key")
        val out = ByteArrayOutputStream()
        serializer().writeTo(mutablePreferencesOf(key to "secret-value-123"), out)
        val corrupted = out.toByteArray()
        corrupted[2] = (corrupted[2].toInt() xor 0x01).toByte()
        try {
            serializer().readFrom(ByteArrayInputStream(corrupted))
            fail("expected CorruptionException")
        } catch (expected: CorruptionException) {
            // esperado: nunca retornar vazio silenciosamente
        }
    }

    @Test
    fun wrongAssociatedDataThrowsCorruptionException() = runBlocking {
        val key = stringPreferencesKey("groq_api_key")
        val out = ByteArrayOutputStream()
        serializer(ad = "nevi_secure")
            .writeTo(mutablePreferencesOf(key to "secret-value-123"), out)
        try {
            serializer(ad = "outro_arquivo")
                .readFrom(ByteArrayInputStream(out.toByteArray()))
            fail("expected CorruptionException")
        } catch (expected: CorruptionException) {
            // esperado: associatedData diferente não decifra
        }
    }
}
