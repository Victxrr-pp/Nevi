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
A biblioteca `androidx.security:security-crypto:1.1.0` foi verificada em 11/12/2026 e está **depreciada integralmente pelo Google, sem releases futuras**. Ela NÃO foi adotada. Foi implementado **DataStore Preferences 1.1.1 + Tink 1.24.0** (AES-256-GCM, chave mestra no Android Keystore). O artefato `datastore-tink` só existe no DataStore 1.3.0, que exige metadata Kotlin 2.2.0 e é incompatível com o Kotlin 2.0.0 do projeto (CI run #86: `Module was compiled with an incompatible version of Kotlin... metadata is 2.2.0, expected 2.0.0`). Para preservar a toolchain estável (Kotlin 2.0.0 / KSP / AGP 8.5.0 / Gradle 8.7 / Compose BOM 2024.06.00 / Room 2.6.1) sem atualização ampla, o serializer AEAD é implementado no próprio app (`NeviAeadSerializer`, mesma construção AES-256-GCM com associatedData por arquivo) sobre o DataStore 1.1.1. A chave Groq antiga em texto puro é migrada com segurança: gravada e validada na versão criptografada antes de apagar a antiga. O armazenamento é genérico por provedor (`ProviderId`), reutilizável para Meta, Groq, Cerebras, Together, Fireworks e OpenRouter — ver `docs/PROVIDERS.md`.

## Limitações conhecidas
- **CI/build:** o workflow foi editado pelo GitHub web para rodar em `main`, `estabilizacao/**` e `multi-provedores` com `./gradlew testDebugUnitTest assembleDebug`. Runs #83/#84 falharam por falta do Gradle Wrapper, #85 por falta do `gradle-wrapper.jar` e #86 por incompatibilidade de metadata Kotlin do DataStore 1.3.0 (corrigida com DataStore 1.1.1 + serializer AEAD próprio). Build verde só é declarado com execução real aprovada e artefato presente.
- **Migração 1→2:** o schema exato da v1 não é recuperável via API do GitHub, por isso a migração é defensiva (cria tabelas/colunas se faltarem, sem apagar linhas); o Room falha na validação em vez de apagar dados.
- **Migração 2→3 (FK CASCADE + índice):** aplicada na branch de estabilização (banco v3, recriação de `messages` copiando todas as linhas); teste instrumentado de migração ainda pendente de ambiente de build.

- **Testes instrumentados de migração:** não executados (MigrationTestHelper/SQLite real pendente de ambiente de build instrumentado).
- **Testes reais dos provedores:** não feitos com chave real em runtime; nenhum provedor foi comprovado funcional em runtime ainda.
- **Release/minify:** não ativado; só após o build Debug comprovado.
- **gradlew:** pode ficar com modo 100644 no Git (o workflow faz `chmod +x ./gradlew`).
- **Listagem de modelos (`GET /v1/models`):** não implementada. A lógica de fallback e de modelo por provedor existe (`ProviderManager`), mas ainda não há UI para configurar ordem de fallback nem escolher modelo.
- **CI na branch `multi-provedores`:** pendente da edição do workflow e do upload do `gradle-wrapper.jar` pelo GitHub web; verde só com execução real e artefato presente.

## Tecnologias
- Kotlin + Jetpack Compose
- Room (SQLite)
- Retrofit (APIs)
- DataStore Preferences + Tink (cofre de chaves criptografado)
