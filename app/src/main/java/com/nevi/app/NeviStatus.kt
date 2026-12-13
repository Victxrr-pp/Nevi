package com.nevi.app

/**
 * Status dinâmico da Nevi (cartão abaixo da mascote).
 *
 * Cada estado corresponde a um estado REAL da aplicação — nada de
 * alternância aleatória de frases. Estados futuros (pesquisa web,
 * ferramenta, aguardando externo, lendo mensagem) já têm mensagem
 * reservada para quando a funcionalidade existir, mas [neviStatus]
 * NÃO os produz hoje: a Nevi não tem web search nem ferramentas, e
 * exibi-los seria fingir uma atividade que não está acontecendo.
 */
enum class NeviStatus(val message: String) {
    /** Ociosa, aguardando uma mensagem. */
    IDLE("Nevi está esperando você"),

    /** Mensagem enviada, aguardando o provedor (antes do 1º token). */
    THINKING("Pensando em uma resposta..."),

    /** Gerando a resposta: tokens de streaming chegando. */
    RESPONDING("Respondendo..."),

    /** Resposta concluída com sucesso há instantes; depois volta a IDLE. */
    COMPLETED("Prontinho!"),

    // --- Futuros: só exibir quando o estado real existir. ---
    READING_MESSAGE("Lendo sua mensagem..."),
    SEARCHING_WEB("Pesquisando na internet..."),
    EXECUTING_TASK("Executando uma tarefa..."),
    WAITING_EXTERNAL("Aguardando...")
}

/**
 * Mapeia o estado real já exposto pelo [ChatViewModel] para o status
 * exibido, sem criar estado duplicado:
 * - [streamingText] não vazio = tokens chegando = RESPONDING (nunca
 *   "Respondendo..." sem geração em andamento);
 * - [isLoading] sem token ainda = THINKING;
 * - [justCompleted] (só marcado em resposta concluída com sucesso,
 *   nunca em erro/cancelamento) = COMPLETED, breve;
 * - caso contrário, IDLE.
 */
fun neviStatus(
    isLoading: Boolean,
    streamingText: String?,
    justCompleted: Boolean
): NeviStatus = when {
    !streamingText.isNullOrEmpty() -> NeviStatus.RESPONDING
    isLoading -> NeviStatus.THINKING
    justCompleted -> NeviStatus.COMPLETED
    else -> NeviStatus.IDLE
}
