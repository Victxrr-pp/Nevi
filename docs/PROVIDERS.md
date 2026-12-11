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
| Modelos atuais | `muse-spark-1.3`, `muse-spark-1.2`, `muse-wonder-1.0`, `muse-ember-1.1` | `openai/gpt-oss-120b`, `openai/gpt-oss-20b` | `gpt-oss-120b`, `qwen-3.8-27b` | `openai/gpt-oss-120b`, `Qwen/Qwen3.6-Plus`, `meta-llama/Llama-3.3-70B-Instruct-Turbo` | `accounts/fireworks/models/gpt-oss-120b`, `kimi-k3`, `glm-5p3` | `autor/modelo`, 600+; gratuitos `:free` |
| Streaming | Sim | Sim | Sim | Sim | Sim | Sim |
| Visão | Sim | Só `qwen3.8-27b` (preview) | Só `qwen-3.8-27b` (base64) | Sim, nos modelos de visão | Sim, nos modelos de visão | Depende do modelo |
| Tools | Sim | Sim; gpt-oss sem parallel tool calls | Sim; gpt-oss rejeita tools+response_format | Sim | Sim (nem todo modelo) | Sim, repassado por modelo |
| Contexto | 1.048.576 | 131.072 | gpt-oss 65k trial / 131k pago | Por modelo (`GET /v1/models`) | Por modelo | Por modelo; gratuitos até 1M |
| Listar modelos | `GET /v1/models` | `GET /openai/v1/models` | `GET /v1/models` | `GET /v1/models` | `GET /inference/v1/models` | `GET /api/v1/models` |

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

## Recomendações de arquitetura

- Um único cliente OpenAI-compatível (`/chat/completions`) serve os 6
  — só mudam baseUrl, chave e formato do `model`.
- **Não fixar IDs de modelo no código**: usar `GET /v1/models` em
  runtime + fallback configurável.
- Free tiers mais úteis para testar: Groq (sem cartão) e OpenRouter `:free`.

## Fontes

- https://dev.meta.ai/docs/protocols/chat-completions
- https://dev.meta.ai/docs/models
- https://console.groq.com/docs/models
- https://inference-docs.cerebras.ai/models/overview
- https://docs.together.ai/docs/inference/openai-compatibility
- https://docs.fireworks.ai/nexus/apis-and-sdks
- https://openrouter.ai/docs
