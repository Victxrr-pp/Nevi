package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Personalidade Adaptativa Contextual.
 *
 * Honestidade: quem produz o tom final é o LLM do provedor. Estes testes
 * provam que o prompt enviado manda adaptar ao contexto e preserva a
 * identidade central — comportamento real se valida no aparelho, com
 * chave real. O teste antigo do prompt histórico exato foi substituído
 * conscientemente com a nova identidade aprovada por Victor.
 */
class PersonalityTest {

    private val identityMarkers = listOf(
        "identidade própria", "engraçada", "extrovertida", "calorosa",
        "espontânea", "acolhedora", "mesma em qualquer idioma"
    )

    private val contextMarkers = listOf(
        "descontraída", "brincadeira ou provocação", "assunto sério ou delicado",
        "problema técnico", "frustração ou tristeza",
        "empolgação ou conquista", "situação profissional"
    )

    @Test
    fun `identidade e contextos presentes em todas as combinacoes`() {
        for (humor in HumorIntensity.values()) {
            for (language in ResponseLanguage.values()) {
                val prompt = PersonalityPrompt.systemPrompt(
                    PersonalitySettings(humor, language)
                )
                identityMarkers.forEach { assertTrue("$humor/$language: $it", prompt.contains(it)) }
                contextMarkers.forEach { assertTrue("$humor/$language: $it", prompt.contains(it)) }
                // Adapta sem anunciar; acolhimento prevalece no delicado.
                assertTrue(prompt.contains("sem anunciar a mudança"))
                assertTrue(prompt.contains("acolhimento prevalece sempre"))
                // Sem regra rígida de contagem de risadas: timing contextual.
                assertFalse(prompt.contains("no máximo uma risada"))
                assertTrue(prompt.contains("bom senso e timing"))
                assertTrue(prompt.contains("sem forçar piadas"))
            }
        }
    }

    @Test
    fun `padrao e leve como teto e prompt vai primeiro na requisicao`() {
        assertEquals(HumorIntensity.LEVE, PersonalitySettings().humor)
        assertEquals(ResponseLanguage.AUTOMATICO, PersonalitySettings().language)
        val prompt = PersonalityPrompt.systemPrompt(PersonalitySettings())
        assertTrue(prompt.contains("Limite de humor: leve"))
        assertTrue(prompt.contains("sem começar nesse tom"))
        assertTrue(prompt.contains("mesmo idioma da última mensagem do usuário"))
        val request = ChatContext.buildRequest(
            listOf(Message("user", "oi")), ProviderId.GROQ, "openai/gpt-oss-20b",
            PersonalitySettings()
        )
        assertEquals("system", request.messages.first().role)
        assertEquals(prompt, request.messages.first().content)
    }

    @Test
    fun `teto de humor por nivel sem virar personalidade`() {
        fun prompt(humor: HumorIntensity) =
            PersonalityPrompt.systemPrompt(PersonalitySettings(humor = humor))
        assertTrue(prompt(HumorIntensity.SERIO).contains("Limite de humor: discreto"))
        assertTrue(prompt(HumorIntensity.SERIO).contains("quase sem sarcasmo"))
        assertTrue(prompt(HumorIntensity.PADRAO).contains("Limite de humor: sarcástico"))
        assertTrue(prompt(HumorIntensity.PADRAO).contains("sem começar automaticamente"))
        assertTrue(prompt(HumorIntensity.ALTO).contains("Limite de humor: muito irreverente"))
        // Mesmo no teto máximo, o delicado continua acolhedor.
        assertTrue(prompt(HumorIntensity.ALTO).contains("acolhimento prevalece sempre"))
    }

    @Test
    fun `rotulos dos chips sao intensidade maxima`() {
        assertEquals(
            listOf("Discreto", "Leve", "Sarcástico", "Muito irreverente"),
            HumorIntensity.values().map { it.label }
        )
        // Ids persistidos não mudam: preferências antigas continuam válidas.
        assertEquals(
            listOf("serio", "leve", "padrao", "alto"),
            HumorIntensity.values().map { it.id }
        )
    }

    @Test
    fun `idioma muda a instrucao e identidade permanece`() {
        val automatico = PersonalityPrompt.systemPrompt(
            PersonalitySettings(language = ResponseLanguage.AUTOMATICO)
        )
        assertTrue(automatico.contains("mesmo idioma"))
        val russo = PersonalityPrompt.systemPrompt(
            PersonalitySettings(language = ResponseLanguage.RUSSO)
        )
        assertTrue(russo.contains("по-русски"))
        val ingles = PersonalityPrompt.systemPrompt(
            PersonalitySettings(HumorIntensity.SERIO, ResponseLanguage.INGLES)
        )
        assertTrue(ingles.contains("Reply in English."))
        assertTrue(ingles.contains("identidade própria"))
    }

    @Test
    fun `ids desconhecidos caem no padrao leve`() {
        assertEquals(HumorIntensity.LEVE, HumorIntensity.fromId("lixo"))
        assertEquals(HumorIntensity.LEVE, HumorIntensity.fromId(null))
        assertEquals(ResponseLanguage.AUTOMATICO, ResponseLanguage.fromId("xx"))
        assertEquals(ResponseLanguage.AUTOMATICO, ResponseLanguage.fromId(null))
        assertEquals(HumorIntensity.ALTO, HumorIntensity.fromId("alto"))
        assertEquals(HumorIntensity.PADRAO, HumorIntensity.fromId("padrao"))
    }

    @Test
    fun `tamanho do prompt completo dentro do orcamento`() {
        // Prompt completo aprovado: ~250-350 tokens estimados
        // (~4 caracteres/token, aproximação do ChatContext p/ PT-BR).
        val prompt = PersonalityPrompt.systemPrompt(PersonalitySettings())
        assertTrue("chars=${prompt.length}", prompt.length in 1_000..1_400)
    }

    @Test
    fun `saudacao calorosa sem exagero`() {
        assertTrue(NeviConfig.GREETING_TEXT.contains("sou a Nevi"))
        assertTrue(NeviConfig.GREETING_TEXT.contains("Que bom te ver"))
        assertFalse(NeviConfig.GREETING_TEXT.contains("!!!"))
    }

    @Test
    fun `migracao unica portugues herdado vira automatico e escolha explicita fica`() {
        // Nunca escolheu / padrão antigo gravado: Automático.
        assertEquals(ResponseLanguage.AUTOMATICO, resolveStoredLanguage(null, migrated = false))
        assertEquals(ResponseLanguage.AUTOMATICO, resolveStoredLanguage("pt", migrated = false))
        // Outros idiomas gravados são preservados na migração.
        assertEquals(ResponseLanguage.ESPANHOL, resolveStoredLanguage("es", migrated = false))
        assertEquals(ResponseLanguage.RUSSO, resolveStoredLanguage("ru", migrated = false))
        assertEquals(ResponseLanguage.AUTOMATICO, resolveStoredLanguage("auto", migrated = false))
        // Depois de migrado, Português explícito é preservado.
        assertEquals(ResponseLanguage.PORTUGUES, resolveStoredLanguage("pt", migrated = true))
    }
}
