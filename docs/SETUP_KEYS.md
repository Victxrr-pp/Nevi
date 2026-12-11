# Como configurar suas próprias chaves — Nevi

O Nevi **não tem chave central** e não usa nenhuma conta do
desenvolvedor. Cada usuário cria as próprias chaves, gratuitamente
quando o provedor oferece free tier, e digita no app em
**Configurações → Chaves dos provedores**.

As chaves ficam criptografadas só no seu celular (DataStore +
Tink + Keystore, AES-256-GCM) e nunca são enviadas a lugar nenhum
além do provedor escolhido. Se trocar de aparelho, digite as chaves
de novo — elas não são restauradas por backup.

## 1. Groq (padrão — recomendado para começar)

1. Abra https://console.groq.com/keys
2. Crie uma conta (e-mail) e clique em **Create API Key**.
3. Copie a chave que começa com `gsk_`.
4. No Nevi: Configurações → **Groq** → cole a chave → **Salvar Chave**.
5. Free tier sem cartão: 30 requisições/min, 8.000 tokens/min.

## 2. Meta Model API (único lugar do Muse Spark)

1. Abra https://dev.meta.ai e crie uma conta/time.
2. No dashboard da Model API, crie uma chave.
3. No Nevi: Configurações → **Meta Model API** → cole a chave → Salvar.
4. Escolha o modelo `muse-spark-1.3` (padrão). Pago por uso:
   Spark US$ 1,25 / 1M tokens de entrada, US$ 4,25 / 1M de saída.
5. **Não** use variantes `-contributor` sem saber: elas são mais
   baratas porque a Meta usa seus prompts/respostas para treinar.

## 3. Cerebras

1. Abra https://cloud.cerebras.ai → **API Keys** → crie uma chave.
2. No Nevi: Configurações → **Cerebras** → cole a chave → Salvar.
3. Não há free tier permanente; há um trial de US$ 5 (30 dias,
   após cadastrar pagamento).

## 4. Together AI

1. Abra https://api.together.ai → **Settings → API Keys** → crie uma chave.
2. No Nevi: Configurações → **Together AI** → cole a chave → Salvar.
3. Novos usuários ganham US$ 5 em créditos.

## 5. Fireworks AI

1. Abra https://fireworks.ai/account/api-keys → crie uma chave (`fw_…`).
2. No Nevi: Configurações → **Fireworks AI** → cole a chave → Salvar.
3. Os modelos usam o formato `accounts/fireworks/models/<nome>`.

## 6. OpenRouter

1. Abra https://openrouter.ai/keys → crie uma chave (`sk-or-v1-…`).
2. No Nevi: Configurações → **OpenRouter** → cole a chave → Salvar.
3. Modelos gratuitos têm sufixo `:free` (ex.: `google/gemma-4-31b-it:free`).
   **Defina um limite de crédito por chave** no painel da OpenRouter —
   sem limite, um vazamento drena o saldo.

## Alternar de provedor e fallback

- O provedor padrão é o Groq. Para trocar, basta configurar a chave
  do outro provedor em Configurações — **as conversas não são apagadas**.
- Se o provedor principal falhar (429 / 5xx / sem conexão), o Nevi
  tenta automaticamente o próximo provedor configurado, na ordem
  definida em Configurações → Fallback (padrão: os demais provedores
  configurados, na ordem da lista).
- Para testar um provedor novo sem gastar: use Groq (free, sem cartão)
  ou um modelo `:free` da OpenRouter.

## Se a chave for recusada (401)

- Confira se copiou a chave inteira, sem espaços.
- Groq: a chave precisa começar com `gsk_`. Fireworks: `fw_…`.
  OpenRouter: `sk-or-v1-…`.
- Se o erro persistir, gere uma chave nova no painel do provedor
  e apague a antiga no Nevi (Configurações → Apagar chave).
