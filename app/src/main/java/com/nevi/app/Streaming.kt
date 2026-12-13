package com.nevi.app

import com.google.gson.JsonParser

/** Evento de um stream SSE OpenAI-compatível já interpretado. */
sealed class StreamEvent {
    data class Token(val text: String) : StreamEvent()
    object Done : StreamEvent()
    data class Failed(val message: String) : StreamEvent()
}

/**
 * Parser SSE incremental (Etapa A.1).
 *
 * Aceita chunks partidos em qualquer ponto (inclusive no meio de uma
 * linha JSON), linhas `data:` múltiplas por evento, comentários SSE
 * (`: OPENROUTER PROCESSING` da OpenRouter é ignorado), `data: [DONE]`
 * e erro no meio do stream (campo `error` no topo ou em choices[0],
 * formato documentado pela OpenRouter; os demais provedores usam o
 * mesmo envelope OpenAI-compatível). Um JSON completo sem SSE (com
 * choices[0].message.content) é aceito como resposta inteira, para um
 * provedor que ignore `stream:true` não virar erro falso.
 */
class SseParser {
    private val buffer = StringBuilder()
    private val dataLines = mutableListOf<String>()
    // Resposta inteira sem SSE (provedor ignorou stream:true): linhas
    // JSON fora do formato `data:` são acumuladas e interpretadas no
    // finish() — sem isso, o JSON pendente era descartado como linha
    // desconhecida e a resposta inteira virava stream incompleto.
    private val plainJson = StringBuilder()
    var sawDone: Boolean = false
        private set

    fun feed(chunk: String): List<StreamEvent> {
        buffer.append(chunk)
        val events = mutableListOf<StreamEvent>()
        while (true) {
            val newline = buffer.indexOf("\n")
            if (newline < 0) break
            var line = buffer.substring(0, newline)
            buffer.delete(0, newline + 1)
            if (line.endsWith("\r")) line = line.dropLast(1)
            events += consumeLine(line)
        }
        return events
    }

    /** Fim do corpo: processa linha/evento pendente sem newline final. */
    fun finish(): List<StreamEvent> {
        val events = mutableListOf<StreamEvent>()
        if (buffer.isNotEmpty()) {
            var line = buffer.toString()
            buffer.setLength(0)
            if (line.endsWith("\r")) line = line.dropLast(1)
            events += consumeLine(line)
        }
        events += dispatch()
        if (plainJson.isNotBlank()) {
            val payload = plainJson.toString().trim()
            plainJson.setLength(0)
            events += parsePayload(payload)
        }
        return events
    }

    private fun consumeLine(line: String): List<StreamEvent> = when {
        line.isEmpty() -> dispatch()
        line.startsWith(":") -> emptyList() // comentário/keepalive SSE
        line.startsWith("data:") -> {
            dataLines.add(line.removePrefix("data:").removePrefix(" "))
            emptyList()
        }
        // Linha JSON fora do SSE (resposta inteira) ou continuação de
        // um JSON já iniciado (pretty-print): acumula para o finish().
        plainJson.isNotEmpty() || line.trimStart().startsWith("{") -> {
            plainJson.append(line).append("\n")
            emptyList()
        }
        else -> emptyList() // event:/id:/retry: não usados aqui
    }

    private fun dispatch(): List<StreamEvent> {
        if (dataLines.isEmpty()) return emptyList()
        val payload = dataLines.joinToString("\n").trim()
        dataLines.clear()
        if (payload.isEmpty()) return emptyList()
        if (payload == "[DONE]") {
            sawDone = true
            return listOf(StreamEvent.Done)
        }
        return parsePayload(payload)
    }

    private fun parsePayload(payload: String): List<StreamEvent> {
        val root = try {
            JsonParser.parseString(payload)
        } catch (_: Exception) {
            return listOf(StreamEvent.Failed("chunk SSE inválido do provedor"))
        }
        if (!root.isJsonObject) {
            return listOf(StreamEvent.Failed("chunk SSE inesperado do provedor"))
        }
        val obj = root.asJsonObject
        errorMessage(obj.get("error"))?.let {
            return listOf(StreamEvent.Failed(it))
        }
        val choices = obj.get("choices")?.takeIf { it.isJsonArray }?.asJsonArray
        val first = choices?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?: return emptyList() // chunk só de usage/metadata
        errorMessage(first.get("error"))?.let {
            return listOf(StreamEvent.Failed(it))
        }
        val finishReason = first.get("finish_reason")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
        if (finishReason == "error") {
            return listOf(StreamEvent.Failed("o provedor encerrou o stream com erro"))
        }
        val delta = first.get("delta")?.takeIf { it.isJsonObject }?.asJsonObject
        val deltaContent = delta?.get("content")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
        if (!deltaContent.isNullOrEmpty()) {
            return listOf(StreamEvent.Token(deltaContent))
        }
        // Resposta inteira sem SSE (provedor ignorou stream:true).
        val message = first.get("message")?.takeIf { it.isJsonObject }?.asJsonObject
        val messageContent = message?.get("content")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
        if (!messageContent.isNullOrEmpty()) {
            sawDone = true
            return listOf(StreamEvent.Token(messageContent), StreamEvent.Done)
        }
        return emptyList()
    }

    private fun errorMessage(element: com.google.gson.JsonElement?): String? {
        if (element == null || element.isJsonNull) return null
        if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
            return element.asString.takeIf { it.isNotBlank() }
        }
        if (element.isJsonObject) {
            val message = element.asJsonObject.get("message")
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
            return message?.takeIf { it.isNotBlank() } ?: "erro do provedor durante o stream"
        }
        return "erro do provedor durante o stream"
    }
}

/** Erro HTTP antes do stream começar (status != 2xx). */
class StreamHttpException(
    val code: Int,
    val body: String?,
    val retryAfter: String?
) : Exception("HTTP $code")

/** Erro depois que o stream começou (ou stream incompleto). */
class StreamFailedException(message: String) : Exception(message)
