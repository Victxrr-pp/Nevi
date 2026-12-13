package com.nevi.app

import android.content.Context

/**
 * Personalidade configurável (Etapa A.4): intensidade do humor e idioma
 * de resposta, persistidos em SharedPreferences (não são segredo) e
 * compostos no system prompt. Padrão = comportamento anterior exato
 * (sarcástica em português), para nada mudar sem o usuário escolher.
 */
enum class HumorIntensity(val id: String, val label: String) {
    SERIO("serio", "Sério"),
    LEVE("leve", "Leve"),
    PADRAO("padrao", "Sarcástico"),
    ALTO("alto", "Muito debochado");

    companion object {
        fun fromId(id: String?): HumorIntensity =
            values().find { it.id == id } ?: PADRAO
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
    val humor: HumorIntensity = HumorIntensity.PADRAO,
    val language: ResponseLanguage = ResponseLanguage.PORTUGUES
)

object PersonalityPrompt {
    fun systemPrompt(settings: PersonalitySettings): String {
        // Padrão preserva o prompt histórico palavra por palavra.
        if (settings == PersonalitySettings()) return NeviConfig.SYSTEM_PROMPT
        val humorLine = when (settings.humor) {
            HumorIntensity.SERIO ->
                "Seja direto, calmo e objetivo, sem sarcasmo nem deboche. " +
                    "Humor só se o usuário puxar brincadeira."
            HumorIntensity.LEVE ->
                "Seja bem-humorada e leve, com ironia suave de vez em quando, " +
                    "sem ser ácida."
            HumorIntensity.PADRAO ->
                "Seja ácido, use ironia e trate o usuário de forma próxima e debochada."
            HumorIntensity.ALTO ->
                "Seja muito sarcástica, ácida e debochada, provoque o usuário " +
                    "com humor pesado, mas sem ofender de verdade nem atrapalhar a ajuda."
        }
        val languageLine = when (settings.language) {
            ResponseLanguage.PORTUGUES -> "Fale em português."
            ResponseLanguage.AUTOMATICO ->
                "Responda no mesmo idioma da última mensagem do usuário."
            ResponseLanguage.INGLES -> "Reply in English."
            ResponseLanguage.ESPANHOL -> "Habla en español."
            ResponseLanguage.RUSSO -> "Отвечай по-русски."
        }
        return "Você é o Nevi, uma IA pessoal sarcástica, engraçada e provocadora.\n" +
            "$languageLine $humorLine\n" +
            "Não seja subserviente, seja um amigo petulante."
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
