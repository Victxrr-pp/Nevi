package com.nevi.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Teste instrumentado do cofre com Android Keystore REAL.
 * Não roda no CI atual (sem emulador no workflow) — limitação
 * documentada. Rodar em aparelho: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class VaultInstrumentedTest {

    @Test
    fun chavePersisteNoCofreRealEResetRecria() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        KeyManager.resetVault(context)
        assertEquals(
            SecureStoreStatus.READY, KeyManager.getStoreStatus(context)
        )
        assertEquals(
            true,
            KeyManager.saveApiKey(context, ProviderId.GROQ, "gsk_teste-instrumentado")
        )
        assertEquals(
            "gsk_teste-instrumentado",
            KeyManager.getApiKey(context, ProviderId.GROQ)
        )
        KeyManager.resetVault(context)
        assertNull(KeyManager.getApiKey(context, ProviderId.GROQ))
        assertEquals(
            true,
            KeyManager.saveApiKey(context, ProviderId.GROQ, "gsk_depois-do-reset")
        )
        KeyManager.resetVault(context)
    }
}
