# Refinamento visual e animação — 2026-12-16

Branch `multi-provedores` (sem merge para `main`).

## Balões de mensagens
- Causa do balão largo: `fillMaxWidth(0.85f)` fixo + linha do botão
  Copiar em `fillMaxWidth`.
- Correção: wrap-content com teto proporcional de 85% da largura
  disponível (`BubbleLayout.kt`); curtas compactas, longas quebram
  linhas naturalmente; markdown sem `weight` com fill.

## Tipografia
- Manrope (SIL OFL 1.1): moderna/elegante, latino + latino estendido
  (acentos), cirílico, grego e vietnamita; arquivo variável ~165 KB
  embutido no APK (base64 no repo, decodificado no build com
  SHA-256 conferido; licença em assets/licenses/manrope-OFL.txt).
- Limitação: sem itálico verdadeiro (itálico do markdown é
  sintetizado pela plataforma).

## Mascote animada
- Imagem real `nevi_mascot.png`, sem Canvas e sem GIF: camadas
  nativas do Compose (flutuação, respiração luminosa
  esmeralda/turquesa, piscada sutil, inclinação ao pensar, balanço
  ao responder, pop + anel ao concluir), transições animadas entre
  estados reais e respeito à redução de movimento do sistema.
- Limitação: só existe um asset de expressão utilizável; estados são
  transmitidos por movimento/brilho, não por troca de rosto.

## Evidência
- Harness somente-debug `VisualEvidenceActivity` + seção visual no
  script da Demo: gravação da mascote nos estados e screenshots de
  balões curto/longo no emulador (animações religadas só nessa parte).
- Emulador não substitui o JOVI Y29: etapa aguarda avaliação visual
  no aparelho real.

- CI: Build #146/#147/#148 e Demo #38/#39 verdes; falhas rápidas posteriores no passo de build sob concorrência de runs (re-disparo após drenagem).

- Demo #41/#42/#43 verdes (suíte completa + evidência visual no artefato de screenshots).
