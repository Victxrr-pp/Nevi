# Provedores de IA do Nevi

Pesquisado em 11/12/2026, com docs oficiais lidas diretamente.
Nada foi presumido como igual entre provedores.

## ⚠️ Muse Spark ≠ modelos abertos

- **Muse Spark é proprietário da Meta e SÓ existe na Meta Model API**
  (`https://api.meta.ai/v1`). Não há Muse Spark na Groq, Cerebras,
  Together, Fireworks ou OpenRouter.
- O que os outros 5 hospedam são **modelos abertos de terceiros**
  (gpt-oss, Qwen, Llama, DeepSeek, GLM, Kimi). Um `gpt-oss-120b` da
  Groq **não é** o Muse Spark.
- **Muse Spark Open** e **Muse Glimmer** são versões open-weight para
  rodar no próprio hardware — não são servidas pela Meta Model API.
  A Together lista `meta-models/Muse-Glimmer-30B` — é o Glimmer
  open-weight hospedado, **não** o Muse Spark.
- A antiga Llama API (`api.llama.com`) foi aposentada em 06/07/2026.

## Tabela comparativa

| | Meta Model API | Groq | Cerebras | Together AI | Fireworks AI | OpenRouter |
|---|---|---|---|---|---|---|
| Base URL | `https://api.meta.ai/v1` | `https://api.groq.com/openai/v1` | `https://api.cerebras.ai/v1` | `https://api.together.ai/v1` | `https://api.fireworks.ai/inference/v1` | `https://openrouter.ai/api/v1` |
| Endpoint | `POST /chat/completions` | `POST /chat/completions` | `POST /chat/completions` | `POST /chat/completions` | `POST /chat/completions` | `POST /chat/completions` |
| Compat. OpenAI | Sim (+ Responses, Messages) | Sim, total | Sim | Sim (sem Assistants/Threads) | Sim | Sim (gateway) |
| Prefixo da chave | Sem prefixo documentado | `gsk_…` | `csk-…` (fonte secundária) | `together-…` (fonte secundária) | `fw_…` | `sk-or-v1-…` |
| Onde obter | dev.meta.ai | console.groq.com/keys | cloud.cerebras.ai → API Keys | api.together.ai → API Keys | fireworks.ai/account/api-keys | openrouter.ai/keys |
| Modelos atuais | `muse-spark-1.3`, `muse-spark-1.2`, `muse-wonder-1.0`, `muse-ember-1.1` | `openai/gpt-oss-120b`, `openai/gpt-oss-20b` | `gpt-oss-120b`, `qwen-3.8-27b` | `Qwen/Qwen3.5-9B`, `moonshotai/Kimi-K3.1-Pro` (gpt-oss e Llama-Turbo saíram do serverless em 2026) | `accounts/fireworks/models/gpt-oss-120b` | `openai/gpt-oss-20b`, `autor/modelo`; gratuitos `:free` |
| Streaming SSE | Sim (`stream:true`, `delta.content`) | Sim | Sim | Sim | Sim | Sim (+ comentários `: OPENROUTER PROCESSING` e erro no meio do stream) |
| Visão | Sim | Só `qwen3.8-27b` (preview) | Só `qwen-3.8-27b` (base64) | Sim, nos modelos de visão | Sim, nos modelos de visão | Depende do modelo |
| Tools | Sim | Sim; gpt-oss sem parallel tool calls | Sim; gpt-oss rejeita tools+response_format | Sim | Sim (nem todo modelo) | Sim, repassado por modelo |
| Contexto | 1.048.576 | 131.072 | gpt-oss 65k trial / 131k pago | Por modelo (`GET /v1/models`) | Por modelo | Por modelo; gratuitos até 1M |
| Listar modelos | Não confirmado na doc oficial | `GET /openai/v1/models` | `GET /v1/models` (+ público sem chave) | `GET /v1/models` | Não confirmado na doc oficial | `GET /api/v1/models` |
| Campo de teto | `max_tokens` | `max_completion_tokens` | `max_completion_tokens` | `max_tokens` | `max_tokens` | `max_tokens` |

## Notas por provedor

1. **Meta Model API** — único lugar do Muse Spark. Atenção ao modo
   **Contributor** (`muse-spark-1.3-contributor`, ~92% mais barato):
   a Meta usa prompts/respostas para treinar — **não usar por padrão
   sem consentimento**. Limites por time (3.000 RPM / 4M TPM).
   Spark: $1,25 in / $4,25 out por 1M tokens.
2. **Groq** — provedor atual do Nevi. Llama morreu para Free/Developer
   em 16/08/2026; hoje só gpt-oss em produção. Free sem cartão:
   30 RPM, 1.000 RPD, 8.000 TPM, 200.000 TPD por modelo.
3. **Cerebras** — só 2 modelos no compartilhado; sem free tier
   permanente (trial US$ 5, 30 dias). Trial: 5 RPM, 30K TPM.
4. **Together AI** — maior catálogo, rotativo; usar `api.together.ai/v1`
   (o `api.together.xyz/v1` é legado). Crédito US$ 5 para novos usuários.
5. **Fireworks AI** — IDs exigem o caminho completo
   `accounts/fireworks/models/...` (nome curto dá 404); há o roteador
   `auto` (Nexus Auto).
6. **OpenRouter** — gateway, não hospeda nada; modelos `:free` giram
   a cada poucas semanas; **nunca embutir a chave no APK** (pode ser
   extraída e drenar os créditos). Gratuitos: 20 RPM; 50 RPD (< US$ 10
   comprados) ou 1.000 RPD (≥ US$ 10); taxa de 5,5% nos créditos.

## Como a Nevi implementa (campanha pós-auditoria, 11/12/2026)

- Um cliente OpenAI-compatível serve os 6, com particularidades por
  provedor em `ProviderId`: baseUrl, campo de teto
  (`max_tokens`/`max_completion_tokens`), `reasoning_effort` onde
  confirmado, orçamento de entrada por contexto/TPM e headers de
  atribuição da OpenRouter.
- Listagem de modelos na UI onde documentada (Groq, Cerebras,
  Together, OpenRouter); Meta e Fireworks sem listagem confirmada —
  modelos conhecidos + ID manual, sem inventar compatibilidade.
- Seleção de modelo por provedor persistida; validação de chave
  contra a API a pedido do usuário (listagem autenticada na
  Cerebras, chat mínimo nos demais).
- Fallback só com consentimento explícito, provedores autorizados e
  ordem configuráveis; a chave de cada provedor só vai ao endpoint
  dele, inclusive na geração de título.
- **Streaming (Etapa A, 12/12/2026)**: usado pela Nevi nos 6
  provedores — suporte confirmado por provedor na documentação/SDK
  oficial de cada um (fontes abaixo), nunca presumido igual:
  `stream:true`, eventos SSE `data: {...delta.content...}`,
  `data: [DONE]`. Particularidade da OpenRouter: comentários
  keepalive `: OPENROUTER PROCESSING` (ignorados) e erro depois do
  início do stream vem como chunk `error` com HTTP 200 (tratado como
  interrupção, com o parcial salvo marcado). Fallback só antes do
  1º token e só com consentimento; cancelar interrompe a requisição.
  Provedor sem streaming confirmado cairia para resposta inteira —
  hoje os 6 têm streaming confirmado, então esse caminho é só defesa.
- Visão e ferramentas: suportadas em parte pelas APIs, **não usadas
  pela Nevi nesta etapa** — a UI informa a capacidade sem prometer o
  recurso.

## Nível de validação por provedor (honesto)

Nenhum provedor foi chamado com chave real nesta campanha — nenhuma
credencial real estava disponível e nenhuma foi inventada. Todos os
seis estão validados por: documentação oficial pesquisada em
11/12/2026, código de integração e testes simulados (HTTP
MockWebServer, lógica de fallback/consentimento, parse de modelos).
**Pendente para validação real**: testar cada provedor com a chave
do próprio usuário pelo botão "Testar chave na API" e uma conversa
real, começando por Groq e Meta.

## Fontes de streaming (verificadas em 12/12/2026)

- Meta Model API: https://dev.meta.ai/docs/protocols/chat-completions
  (`stream=True`, SSE, `chunk.choices[0].delta.content`)
- Groq (SDK oficial): https://raw.githubusercontent.com/groq/groq-python/main/README.md
  (streaming SSE, `stream=True`)
- Cerebras (SDK oficial): https://pypi.org/project/cerebras-cloud-sdk/
  (streaming SSE, `delta.content`; usage/time_info só no chunk final)
- Together AI (SDK oficial): https://github.com/togethercomputer/together-py
  (streaming SSE, `stream=True`)
- Fireworks AI (SDK oficial): https://pypi.org/project/fireworks-ai/1.0.0a58/
  (streaming SSE, `delta.content`)
- OpenRouter: https://learn.openrouter.ai/courses/first-request/stream-it
  (SSE, comentários `: OPENROUTER PROCESSING`, erro no meio do stream,
  `[DONE]`)

## Fontes

- https://dev.meta.ai/docs/protocols/chat-completions
- https://dev.meta.ai/docs/models
- https://console.groq.com/docs/models
- https://inference-docs.cerebras.ai/models/overview
- https://docs.together.ai/docs/inference/openai-compatibility
- https://docs.fireworks.ai/nexus/apis-and-sdks
- https://openrouter.ai/docs
