# Como configurar suas próprias chaves — Nevi

O Nevi **não tem chave central**. Cada usuário cria as próprias
chaves e digita no app em **Configurações**. As chaves ficam
criptografadas só no seu celular (DataStore + Tink + Keystore,
AES-256-GCM) e só são enviadas ao provedor dono da chave — inclusive
no fallback e na geração de título.

## Passo a passo (vale para os seis provedores)

1. Em **Configurações → Provedor ativo**, toque no provedor para
   editar a chave/modelo dele (isso **não** troca o provedor ativo).
2. Cole a chave em **Chaves dos provedores** e toque **Salvar Chave**.
   O link "Onde obter a chave" abre o painel oficial do provedor.
3. Toque **Testar chave na API** para confirmar com o provedor que a
   chave e o modelo funcionam (consome uma quantidade mínima de quota).
4. Escolha o modelo: **Listar modelos** onde a API documenta a
   listagem (Groq, Cerebras, Together, OpenRouter); na Meta e na
   Fireworks a listagem não é confirmada na documentação oficial,
   então escolha um modelo conhecido ou digite o ID manualmente.
5. Para esse provedor responder no chat, toque **Usar este provedor**.
   As conversas não são apagadas ao trocar.

## Onde obter cada chave

| Provedor | Painel | Modelo padrão |
|---|---|---|
| Meta Model API (Muse Spark) | https://dev.meta.ai | `muse-spark-1.3` |
| Groq | https://console.groq.com/keys | `openai/gpt-oss-20b` |
| Cerebras | https://cloud.cerebras.ai → API Keys | `gpt-oss-120b` |
| Together AI | https://api.together.ai → API Keys | `Qwen/Qwen3.5-9B` |
| Fireworks AI | https://fireworks.ai/account/api-keys | `accounts/fireworks/models/gpt-oss-120b` |
| OpenRouter | https://openrouter.ai/keys | `openai/gpt-oss-20b` |

Notas honestas:
- **Meta**: não use variantes `-contributor` sem saber — são mais
  baratas porque a Meta usa prompts/respostas para treinar.
- **Groq**: free tier sem cartão, com limites baixos de tokens/min.
- **Cerebras**: sem free tier permanente (trial).
- **Together**: catálogo rotativo; modelos são aposentados — se der
  404, liste os modelos e escolha outro.
- **Fireworks**: IDs exigem `accounts/fireworks/models/<nome>`.
- **OpenRouter**: defina limite de crédito por chave no painel.

## Fallback (só com o seu consentimento)

O fallback vem **desligado**. Em **Configurações → Fallback entre
provedores** você pode ligar, autorizar quais provedores podem
receber suas conversas e definir a ordem. Sem isso, se o provedor
ativo falhar, nenhuma conversa vai para outro provedor. Quando o
fallback acontece, o app avisa qual provedor respondeu. Atenção:
fallback pode gerar custo nos provedores autorizados.

## Se a chave for recusada

- Use **Testar chave na API** para ver o erro exato do provedor.
- Confira se copiou a chave inteira, sem espaços. Prefixos
  (`gsk_`, `fw_`, `sk-or-v1-`) são dica de formato, não bloqueio.
- 402 = créditos/pagamento. 404 = modelo aposentado/inexistente.
- Se o cofre corromper, Configurações oferece **Recriar cofre de
  chaves** sem apagar suas conversas.
