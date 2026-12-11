# Nevi - Sua IA Pessoal

O Nevi é uma inteligência artificial pessoal com personalidade forte, memória persistente e foco total em privacidade.

## Status do Projeto
- [x] Documentação e Planejamento
- [x] Fase 1: Estrutura Android e Interface Base (concluída)
- [x] Fase 2: Memória Local (Room Database) — parcial: histórico persistido, sem busca, sem sumarização, sem memória entre conversas
- [x] Fase 3: Integração com APIs de IA (Groq) — parcial: chat com Groq funcionando, sem Gemini, sem streaming, sem voz

Estabilização P0 em andamento na branch `estabilizacao/p0-correcoes`: envio sequencial sem duplicação, saudação persistida 1x (nunca enviada à Groq), erros separados da conversa, contexto limitado a 20 mensagens / max_tokens 1024, timeouts e tratamento de 429, migração de banco sem perda de dados.

## Limitação conhecida — backups
Até existir um sistema próprio de backup criptografado, a chave da Groq e o histórico de conversas são **excluídos dos backups automáticos desprotegidos do Android** (`backup_rules.xml` / `data_extraction_rules.xml`). Isso protege a privacidade, mas significa que, se o aparelho for trocado ou resetado, o histórico e a chave **não são restaurados automaticamente** — a chave precisa ser digitada de novo nas configurações.

## Decisão pendente — criptografia da chave
A biblioteca `androidx.security:security-crypto:1.1.0` foi verificada em 11/12/2026 e está **depreciada integralmente pelo Google, sem releases futuras**. Ela NÃO foi adotada. A recomendação é **DataStore Preferences 1.3.0 + datastore-tink 1.3.0 + Tink 1.24.0** (caminho oficial atual), a confirmar com o Victor antes de implementar.

## Tecnologias
- Kotlin + Jetpack Compose
- Room (SQLite)
- Retrofit (APIs)
