# Nevi - Sua IA Pessoal

O Nevi é uma inteligência artificial pessoal com personalidade forte, memória persistente e foco total em privacidade.

## Status do Projeto
- [x] Documentação e Planejamento
- [x] Fase 1: Estrutura Android e Interface Base (concluída)
- [x] Fase 2: Memória Local (Room Database) — parcial: histórico persistido, sem busca, sem sumarização, sem memória entre conversas
- [x] Fase 3: Integração com APIs de IA (Groq) — parcial: chat com Groq funcionando, sem Gemini, sem streaming, sem voz

Estabilização P0 concluída na branch `estabilizacao/p0-correcoes`: envio sequencial sem duplicação, saudação persistida 1x (nunca enviada à Groq), erros separados da conversa, contexto limitado a 20 mensagens / max_tokens 1024, timeouts e tratamento de 429, migração de banco sem perda de dados, chave criptografada (DataStore + Tink + Keystore).

## Limitação conhecida — backups
Até existir um sistema próprio de backup criptografado, a chave da Groq e o histórico de conversas são **excluídos dos backups automáticos desprotegidos do Android** (`backup_rules.xml` / `data_extraction_rules.xml`). Isso protege a privacidade, mas significa que, se o aparelho for trocado ou resetado, o histórico e a chave **não são restaurados automaticamente** — a chave precisa ser digitada de novo nas configurações.

## Criptografia da chave — implementada
A biblioteca `androidx.security:security-crypto:1.1.0` foi verificada em 11/12/2026 e está **depreciada integralmente pelo Google, sem releases futuras**. Ela NÃO foi adotada. Foi implementado **DataStore Preferences 1.3.0 + datastore-tink 1.3.0 + Tink 1.24.0** (AES-256-GCM, chave mestra no Android Keystore, verificado em 11/12/2026, compatível com minSdk 26 / AGP 8.5.0 / Kotlin 2.0.0). A chave Groq antiga em texto puro é migrada com segurança: gravada e validada na versão criptografada antes de apagar a antiga. O armazenamento é genérico por provedor (`ProviderId`), reutilizável para Meta, Groq, Cerebras, Together, Fireworks e OpenRouter — ver `docs/PROVIDERS.md`.

## Limitações conhecidas
- **CI/build:** o GitHub App não tem permissão para editar `.github/workflows/build.yml` (403 "Resource not accessible by integration"), então o workflow ainda só roda em push para `main` + `workflow_dispatch` e não inclui testes. Para obter evidência de build na branch, é preciso editar o workflow pelo GitHub web ou disparar `workflow_dispatch` na branch pelo navegador. Build local não foi executado (bloqueado por verificação de segurança do ambiente) — não há ainda evidência de build verde, só revisão de código + testes unitários escritos.
- **Migração 1→2:** o schema exato da v1 não é recuperável via API do GitHub, por isso a migração é defensiva (cria tabelas/colunas se faltarem, sem apagar linhas); o Room falha na validação em vez de apagar dados.
- **Migração 2→3 (FK CASCADE + índice):** planejada, ainda não aplicada — exige bump para versão 3 e recriação de tabela.

## Tecnologias
- Kotlin + Jetpack Compose
- Room (SQLite)
- Retrofit (APIs)
- DataStore Preferences + Tink (cofre de chaves criptografado)
