package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Personalidade configurável (Etapa A.4) — prompt composto. */
class PersonalityTest {

    @Test
    fun `padrao preserva o system prompt historico exato`() {
        assertEquals(
            NeviConfig.SYSTEM_PROMPT,
            PersonalityPrompt.systemPrompt(PersonalitySettings())
        )
        val request = ChatContext.buildRequest(
            listOf(Message("user", "oi")), ProviderId.GROQ, "openai/gpt-oss-20b",
            PersonalitySettings()
        )
        assertEquals(NeviConfig.SYSTEM_PROMPT, request.messages.first().content)
    }

    @Test
    fun `humor serio remove sarcasmo e idioma muda a instrucao`() {
        val prompt = PersonalityPrompt.systemPrompt(
            PersonalitySettings(HumorIntensity.SERIO, ResponseLanguage.INGLES)
        )
        assertTrue(prompt.contains("sem sarcasmo"))
        assertTrue(prompt.contains("Reply in English."))
    }

    @Test
    fun `idioma automatico e russo`() {
        assertTrue(
            PersonalityPrompt.systemPrompt(
                PersonalitySettings(language = ResponseLanguage.AUTOMATICO)
            ).contains("mesmo idioma")
        )
        assertTrue(
            PersonalityPrompt.systemPrompt(
                PersonalitySettings(language = ResponseLanguage.RUSSO)
            ).contains("по-русски")
        )
    }

    @Test
    fun `ids desconhecidos caem no padrao`() {
        assertEquals(HumorIntensity.PADRAO, HumorIntensity.fromId("lixo"))
        assertEquals(HumorIntensity.PADRAO, HumorIntensity.fromId(null))
        assertEquals(ResponseLanguage.PORTUGUES, ResponseLanguage.fromId("xx"))
        assertEquals(HumorIntensity.ALTO, HumorIntensity.fromId("alto"))
    }
}
