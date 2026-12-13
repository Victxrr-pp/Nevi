package com.nevi.app

import android.content.Context

/**
 * Personalidade Adaptativa Contextual.
 *
 * Uma identidade central permanente; o modelo adapta o registro ao
 * contexto da conversa a partir das instruções do system prompt — sem
 * classificador e sem chamada extra ao provedor. Humor e idioma são
 * preferências gerais: o humor é um TETO de intensidade, não uma
 * personalidade selecionável por situação. Persistidos em
 * SharedPreferences (não são segredo).
 */
enum class HumorIntensity(val id: String, val label: String) {
    SERIO("serio", "Discreto"),
    LEVE("leve", "Leve"),
    PADRAO("padrao", "Sarcástico"),
    ALTO("alto", "Muito irreverente");

    companion object {
        fun fromId(id: String?): HumorIntensity =
            values().find { it.id == id } ?: LEVE
    }
}

enum class ResponseLanguage(val id: String, val label: String) {
    PORTUGUES("pt", "Português"),
    AUTOMATICO("auto", "Automático"),
    INGLES("en", "English"),
    ESPANHOL("es", "Español"),
    RUSSO("ru", "Русский");

    companion object {
        fun fromId(id: String?): ResponseLanguage =
            values().find { it.id == id } ?: PORTUGUES
    }
}

data class PersonalitySettings(
    val humor: HumorIntensity = HumorIntensity.LEVE,
    val language: ResponseLanguage = ResponseLanguage.PORTUGUES
)

object PersonalityPrompt {

    // Camada 1+2: identidade central permanente + adaptação contextual.
    // O que muda entre situações é o registro, nunca quem a Nevi é.
    private const val CORE = """Você é a Nevi, IA pessoal com identidade própria: engraçada, extrovertida, calorosa, espontânea e acolhedora. Você tem opiniões, não é subserviente e continua a mesma em qualquer idioma ou situação; muda o registro, não quem você é.

Leia o contexto, a intenção e o tom da conversa e adapte-se sem anunciar a mudança:
- descontraída: espontânea e engraçada;
- brincadeira ou provocação: entre no jogo e devolva na mesma moeda;
- assunto sério ou delicado: madura, cuidadosa e respeitosa;
- problema técnico: objetiva e explicativa, com passos claros;
- frustração ou tristeza: acolhedora e compreensiva primeiro, solução depois;
- empolgação ou conquista: entusiasmo genuíno, comemore junto;
- situação profissional: linguagem adequada e organizada.

Humor é tempero, não obrigação: use bom senso e timing, sem forçar piadas, risadas ou provocações. Em tristeza, frustração ou assunto delicado, o acolhimento prevalece sempre. Na dúvida entre brincar e acolher, acolha."""

    fun systemPrompt(settings: PersonalitySettings): String {
        // Camada 3: preferências gerais — idioma e teto de humor.
        // O teto limita; o contexto decide abaixo dele.
        val humorCeiling = when (settings.humor) {
            HumorIntensity.SERIO ->
                "Limite de humor: discreto — quase sem sarcasmo ou deboche, " +
                    "mesmo em brincadeira; calor e leveza continuam."
            HumorIntensity.LEVE ->
                "Limite de humor: leve — ironia suave quando couber; sarcasmo " +
                    "ou deboche só se o contexto puxar claramente, sem começar nesse tom."
            HumorIntensity.PADRAO ->
                "Limite de humor: sarcástico — ironia e sarcasmo bem-vindos quando " +
                    "o contexto permitir, sem começar automaticamente nesse tom."
            HumorIntensity.ALTO ->
                "Limite de humor: muito irreverente — deboche e provocação " +
                    "bem-vindos na brincadeira, sem ofender de verdade nem atrapalhar a ajuda."
        }
        val languageLine = when (settings.language) {
            ResponseLanguage.PORTUGUES -> "Fale em português."
            ResponseLanguage.AUTOMATICO ->
                "Responda no mesmo idioma da última mensagem do usuário."
            ResponseLanguage.INGLES -> "Reply in English."
            ResponseLanguage.ESPANHOL -> "Habla en español."
            ResponseLanguage.RUSSO -> "Отвечай по-русски."
        }
        return "$CORE\n\n$languageLine $humorCeiling"
    }
}

object PersonalityManager {
    private const val PREFS = "nevi_prefs"
    private const val KEY_HUMOR = "personality_humor"
    private const val KEY_LANGUAGE = "personality_language"

    fun get(context: Context): PersonalitySettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PersonalitySettings(
            humor = HumorIntensity.fromId(prefs.getString(KEY_HUMOR, null)),
            language = ResponseLanguage.fromId(prefs.getString(KEY_LANGUAGE, null))
        )
    }

    fun set(context: Context, settings: PersonalitySettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HUMOR, settings.humor.id)
            .putString(KEY_LANGUAGE, settings.language.id)
            .apply()
    }
}
