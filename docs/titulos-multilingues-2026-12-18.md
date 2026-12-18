# Títulos automáticos multilíngues — registro de validação (2026-12-18)

Funcionalidade fechada na branch `multi-provedores` (sem merge para `main`).

## Commits

- `26f2579` — título automático no idioma predominante do usuário, contexto
  limitado (1 chamada por conversa, mensagem truncada em 500 caracteres,
  trecho da resposta só como pista de assunto quando a primeira mensagem é
  curta) e proteção de renomeação manual (flag `titleManuallyRenamed`,
  migração Room 4→5 aditiva, UPDATE condicional atômico).
- `dff4347` — idioma de resposta padrão **Automático** (antes Português
  forçado, que contaminava resposta e título); migração única do português
  herdado; título reforçado: a mensagem do usuário é a única autoridade
  sobre o idioma.

## CI

- Build #174 + Demo #63 verdes (`26f2579`).
- Build #175 + Demo #64 verdes (`dff4347`).

## Testes automatizados

- `ChatContextTest`: prompt de título pede o idioma predominante do usuário,
  sem fallback em inglês; truncamento e contexto auxiliar só quando a
  mensagem é curta.
- `PersonalityTest`: padrão Automático, fallback Automático e migração única
  (português herdado vira Automático; escolha explícita posterior é
  preservada).
- `MigrationV5Test`: migração 4→5 adiciona `titleManuallyRenamed`
  (`INTEGER NOT NULL DEFAULT 0`), títulos existentes intactos.
- Proteção de título manual: `updateTitle` (renomeação manual) grava
  `titleManuallyRenamed = 1`; a geração automática usa
  `updateTitleIfAutomatic`, UPDATE condicional que só grava se
  `titleManuallyRenamed = 0` **e** o título ainda for o provisório
  ("Novo Chat"). Verificado em 2026-12-18 executando a mesma SQL em SQLite:
  conversa normal recebe o título automático (1 linha); título manual,
  título manual ainda provisório e título antigo não provisório retornam
  0 linhas — nenhum é sobrescrito.
  Lacuna conhecida: ainda não há teste automatizado de DAO executando
  `updateTitleIfAutomatic` contra um banco real; a cobertura atual é a
  migração + a SQL condicional acima.

## Validação real no aparelho (JOVI Y29, por Victor)

- Português: título em português ("Como posso ajudar", "Conversar com Nevi").
- Inglês: título em inglês ("Hello Nevi").
- Espanhol: inicialmente nomeou em português por causa do padrão Português
  forçado; corrigido em `dff4347` (Automático por padrão).
- Russo: testado diretamente no celular em 2026-12-18 — funcionou
  corretamente, título gerado em russo.

Conclusão de Victor em 2026-12-18: funcionalidade fechada; seguir com a
estabilização da Etapa A.
