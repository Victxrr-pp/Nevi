# Nevi - Sua IA Pessoal

O Nevi é uma inteligência artificial pessoal com personalidade forte, memória persistente e foco total em privacidade.

## Status do Projeto
- [x] Documentação e Planejamento
- [x] Fase 1: Estrutura Android e Interface Base
- [x] Fase 2: Memória Local (Room) — histórico persistido com busca local (título+mensagens) e renomear conversa; sem sumarização e sem memória entre conversas
- [x] Fase 3: Multi-provedores — Meta Model API (Muse Spark), Groq, Cerebras, Together AI, Fireworks AI e OpenRouter, cada usuário com as próprias chaves (BYOK). Streaming SSE token a token nos 6 provedores (Etapa A); sem voz e sem visão nesta etapa.

Estabilização P0 na branch `estabilizacao/p0-correcoes` (run #90 verde). A branch `multi-provedores` integra as correções da P0 e a campanha de correção pós-auditoria de 11/12/2026 (P1–P17): fallback só com consentimento explícito, chave de cada provedor só enviada ao próprio provedor, seleção de provedor/modelo na UI, listagem de modelos onde a API documenta, validação de chave contra a API, cofre recuperável e testes unitários/HTTP simulado/SQLite real em JVM.

## Privacidade e fallback
- Nenhuma conversa é enviada a outro provedor sem consentimento explícito: o fallback vem **desligado** e só usa provedores autorizados pelo usuário, na ordem escolhida em Configurações. Quando outro provedor responde, o app avisa.
- As chaves ficam criptografadas só no aparelho (DataStore + Tink AES-256-GCM + Android Keystore) e são excluídas dos backups automáticos desprotegidos, junto com o histórico. Trocar/resetar o aparelho exige digitar as chaves de novo.
- Se o cofre corromper, Configurações oferece recriá-lo sem apagar as conversas (as chaves precisam ser digitadas de novo).

## Criptografia da chave
`androidx.security:security-crypto` está depreciado pelo Google e não foi adotado. Implementado: **DataStore Preferences 1.1.1 + Tink 1.24.0** com serializer AEAD próprio (`NeviAeadSerializer`), porque `datastore-tink` só existe no DataStore 1.3.0, incompatível com o Kotlin 2.0.0 do projeto. A chave Groq antiga em texto puro é migrada validando a cópia criptografada antes de apagar a antiga, sem sobrescrever uma chave diferente já existente no cofre.

## Validação — o que está provado e o que não está
- **Provado no CI** (`./gradlew testDebugUnitTest assembleDebug`): compilação, testes unitários, HTTP simulado (MockWebServer), migrações Room em SQLite real via JDBC e cofre DataStore+Tink em disco (JVM). Artefato `Nevi-Debug-APK` gerado a cada push.
- **Não provado**: nenhum provedor foi chamado com chave real nesta campanha (nenhuma credencial real estava disponível); Android Keystore real e migração em aparelho dependem de teste instrumentado (`connectedDebugAndroidTest`, sem emulador no CI atual). O nível de validação por provedor está em `docs/PROVIDERS.md`.
- **Release/minify (Etapa A.5)**: minify + shrink de recursos ativados,
  assinatura **debug/temporária declarada** (a chave definitiva é decisão
  do Victor). `versionCode=3`, `versionName=1.2.0`. A prova é o run de CI
  com `assembleRelease` e abertura no emulador; sem esse run verde, não
  declarar release aprovado.
- **Markdown/copiar (A.2)**: markdown básico nas bolhas (títulos, listas,
  citação, código, negrito/itálico/riscado/link) e botão Copiar por mensagem.
- **Personalidade (A.4)**: intensidade de humor e idioma de resposta em
  Configurações, persistidos e aplicados ao system prompt; padrão idêntico
  ao comportamento anterior.
- **Streaming**: SSE (`stream:true`, `delta.content`, `[DONE]`) nos 6
  provedores, suporte confirmado por provedor em `docs/PROVIDERS.md`.
  Bolha cresce token a token; erro antes do 1º token é banner sem
  salvar mensagem; erro/cancelamento depois do 1º token salva o
  parcial marcado como interrompido; fallback só antes do 1º token e
  só com consentimento. Provado por testes unitários/MockWebServer e
  por servidor simulado rotulado no emulador; conversa real continua
  dependendo da chave do usuário no aparelho.
- **Visão/ferramentas**: as APIs suportam em parte, mas a Nevi ainda não
  usa; a UI informa as capacidades por provedor sem prometer o que não existe.
- **gradlew** pode ficar com modo 100644 no Git (o workflow faz `chmod +x ./gradlew`).

## Tecnologias
- Kotlin + Jetpack Compose
- Room (SQLite)
- Retrofit/OkHttp (APIs OpenAI-compatíveis)
- DataStore Preferences + Tink (cofre de chaves criptografado)
