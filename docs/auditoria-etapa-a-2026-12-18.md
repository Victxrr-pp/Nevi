# Auditoria final da Etapa A — 2026-12-18

Branch: `multi-provedores` (sem merge para `main`; Etapa B não iniciada).
HEAD do teste: `a1bf5b0`; Build #177 verde, Demo #65 verde
(suíte completa + `dao-titulo-manual`).
Auditoria sem alteração de código funcionando; único código novo é o
teste de DAO descrito abaixo.

## Teste de DAO contra Room real (lacuna fechada)

`ConversationDaoTitleTest` (androidTest): banco Room real in-memory
no emulador, executado pela Demo (`dao-titulo-manual` no script).
Casos: conversa normal recebe o título automático (1 linha);
título renomeado manualmente não é sobrescrito (0 linhas); título
manual ainda igual ao provisório "Novo Chat" não é sobrescrito
(a flag protege); conversa antiga com título existente intacta.

## Funcionalidades implementadas e evidência

| Área | Estado | Evidência |
|---|---|---|
| Provedores (6, BYOK) | Implementado | `Provider.kt`, `AiProviderClient.kt`, docs/PROVIDERS.md; testes Provedores/ProviderClient/ProviderHttp/ProviderKeyValidation |
| Streaming SSE + cancelamento | Implementado | `Streaming.kt`; StreamingTest + DemoStreamingSimuladoTest (servidor simulado rotulado) |
| Markdown + copiar | Implementado (links não clicáveis) | `Markdown.kt`; MarkdownTest |
| Busca + renomear no histórico | Implementado | `HistorySearch.kt`, DAO searchConversations; HistorySearchTest |
| Personalidade adaptativa | Implementado | `Personality.kt`; PersonalityTest; humor padrão Leve como teto |
| Status dinâmico real | Implementado | `NeviStatus.kt`; NeviStatusTest; estados futuros (busca/tools) só estrutura, nunca exibidos |
| Mascote dinâmica aprovada | Implementado, sem pés | `NeviDynamicMascot.kt`; NeviMascotMotionTest; aprovada visualmente pelo Victor |
| Navegação barra-orbe + safe areas | Implementado, aprovado no JOVI | Demo evidência navegação; configurações no rodapé do menu |
| Teclado/IME sem vão | Corrigido, confirmado no JOVI (2 temas) | adjustResize + IME uma vez; evidência 04/05 da Demo |
| Redundâncias removidas | Entregue (APK 333083d) | nova conversa só no +; status só no cabeçalho |
| Títulos no idioma do usuário | Fechado, testado no JOVI incl. russo | docs/titulos-multilingues-2026-12-18.md |
| Idioma Automático padrão | Corrigido | migração única do português herdado; escolha explícita preservada |
| Cofre de chaves | Implementado | KeyManager/SecureCredentialStore; VaultInstrumentedTest no emulador; gate de vazamento na Demo |
| FLAG_SECURE nas configurações | Ativo, intacto | screencap bloqueado por design; prova por hierarquia na Demo |
| Assinatura fixa | Local na VM | fingerprint 8A:DF:…:8A:A4; instala por cima sem conflito |
| Migrações Room 1→5 | Aditivas, sem destrutiva | MigrationSqlite/V3/V4/V5Test |

## Lacunas honestas

- Build #176 (commit só de docs 966d1cf) falhou no passo de build;
  o código é o mesmo do Build #175 verde — causa a confirmar
  (suspeita: flake de rede/dependência no CI). Não mascarado.
- Validação real com chave de provedor: feita pelo Victor no JOVI
  (respostas e títulos funcionando); pelo assistente, só simulado.
  Emulador ≠ JOVI Y29.
- FLAG_SECURE: relato de bloqueio de screenshot também fora das
  configurações segue sem diagnóstico confirmado nem correção
  autorizada; proteção das chaves mantida.
- Assinatura fixa: segredos/workflows de CI pendentes (assinatura
  local na VM); cópia externa da chave pelo Victor pendente.
- Sem export/backup de conversas e chaves: desinstalar apaga tudo.
- Ícone do launcher ainda é o PNG antigo (não autorizado trocar).
- Links do markdown não clicáveis; sem busca web/tools (status
  correspondente nunca exibido).
- Runs falhadas antigas do Actions ainda por apagar (após preservar
  evidências); runs verdes preservadas.
- Etapa B (Memory Engine): planejamento aprovado como documento,
  implementação NÃO autorizada.
