#!/usr/bin/env bash
# Demonstração prática da Nevi no emulador — lógica do workflow v4,
# movida para script versionado (run #11): o android-emulator-runner
# executa o campo `script:` linha a linha via `sh -c`, então funções
# multilinha inline quebram com Syntax error. O workflow v5 chama só
# `bash .github/scripts/demo-emulador.sh` (uma linha).
#
# Comportamento idêntico ao v4: cada teste isolado com pm clear
# externo, persistência com force-stop externo, suíte completa DUAS
# vezes consecutivas, cofre e gate de vazamento. Nenhuma chave real:
# a única chave digitada no teste é fictícia e o erro do "Testar
# chave" é o erro real da API.
#
# set +e controlado: nenhuma falha aborta antes de coletar evidências;
# o resultado final é a contagem FALHAS (exit != 0 se > 0).

set +e

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
mkdir -p demo-screenshots resultados
FALHAS=0

run_classe() {
  CLASSE="$1"
  ROTULO="$2"
  adb shell pm clear com.nevi.app
  adb shell am instrument -w -e class "com.nevi.app.$CLASSE" com.nevi.app.test/androidx.test.runner.AndroidJUnitRunner | tee "resultados/$ROTULO.txt"
  mkdir -p "demo-screenshots/$ROTULO"
  adb pull /sdcard/Android/data/com.nevi.app/files/demo-screenshots/. "demo-screenshots/$ROTULO/" || true
  cp -n "demo-screenshots/$ROTULO/"* demo-screenshots/ 2>/dev/null || true
  if grep -q "^OK (" "resultados/$ROTULO.txt"; then
    echo "PASSOU $ROTULO"
  else
    echo "FALHOU $ROTULO"
    FALHAS=$((FALHAS + 1))
  fi
}

run_persistencia() {
  ROTULO="$1"
  adb shell pm clear com.nevi.app
  adb shell am instrument -w -e class com.nevi.app.DemoPersistenciaFase1Test com.nevi.app.test/androidx.test.runner.AndroidJUnitRunner | tee "resultados/$ROTULO-fase1.txt"
  mkdir -p "demo-screenshots/$ROTULO-fase1"
  adb pull /sdcard/Android/data/com.nevi.app/files/demo-screenshots/. "demo-screenshots/$ROTULO-fase1/" || true
  cp -n "demo-screenshots/$ROTULO-fase1/"* demo-screenshots/ 2>/dev/null || true
  adb shell am force-stop com.nevi.app
  sleep 2
  adb shell am instrument -w -e class com.nevi.app.DemoPersistenciaFase2Test com.nevi.app.test/androidx.test.runner.AndroidJUnitRunner | tee "resultados/$ROTULO-fase2.txt"
  mkdir -p "demo-screenshots/$ROTULO-fase2"
  adb pull /sdcard/Android/data/com.nevi.app/files/demo-screenshots/. "demo-screenshots/$ROTULO-fase2/" || true
  cp -n "demo-screenshots/$ROTULO-fase2/"* demo-screenshots/ 2>/dev/null || true
  if grep -q "^OK (" "resultados/$ROTULO-fase1.txt" && grep -q "^OK (" "resultados/$ROTULO-fase2.txt"; then
    echo "PASSOU $ROTULO"
  else
    echo "FALHOU $ROTULO"
    FALHAS=$((FALHAS + 1))
  fi
}

suite() {
  PREFIXO="$1"
  run_classe DemoAberturaNavegacaoTest "$PREFIXO-abertura"
  run_classe DemoConfiguracoesChavesTest "$PREFIXO-chaves"
  run_classe DemoConexaoGroqTest "$PREFIXO-conexao-groq"
  run_classe DemoProvedoresModelosTest "$PREFIXO-provedores"
  run_classe DemoFallbackTest "$PREFIXO-fallback"
  run_classe DemoExclusaoVazamentoTest "$PREFIXO-exclusao-vazamento"
  run_persistencia "$PREFIXO-persistencia"
}

echo "== CANARIO: abertura (falha rapido com diagnostico) =="
run_classe DemoAberturaNavegacaoTest "canario-abertura"
if [ "$FALHAS" -ne 0 ]; then
  echo "CANARIO FALHOU: abortando antes das 21 repeticoes; evidencias em demo-screenshots/canario-abertura/"
else
echo "== TESTES ISOLADOS =="
suite isolado
echo "== SUITE COMPLETA 1/2 =="
suite suite1
echo "== SUITE COMPLETA 2/2 =="
suite suite2
fi

# Streaming SSE com servidor SIMULADO local no emulador (rotulado;
# nenhum provedor real, nenhuma chave real) — Etapa A.1.
run_classe DemoStreamingSimuladoTest "streaming-simulado"

# Proteção do título manual contra a geração automática: DAO contra
# banco Room real in-memory (4 casos: normal grava; manual, manual
# provisório e conversa antiga não são sobrescritos).
run_classe ConversationDaoTitleTest "dao-titulo-manual"

adb shell am instrument -w -e class com.nevi.app.VaultInstrumentedTest com.nevi.app.test/androidx.test.runner.AndroidJUnitRunner | tee cofre-instrumentacao.txt
grep -q "^OK (" cofre-instrumentacao.txt || FALHAS=$((FALHAS + 1))

adb logcat -d > demo-logcat-bruto.txt || true
grep -E 'com\.nevi\.app|AndroidRuntime|FATAL' demo-logcat-bruto.txt | sed 's/gsk_DEMO_FICTICIA_NAO_E_CHAVE_REAL/[CHAVE-FICTICIA-REDIGIDA]/g' > demo-logcat-filtrado.txt || true
grep "DEMO_FICTICIA" demo-logcat-bruto.txt > demo-logcat-com-chave.txt || true
grep -vE ' (UiDevice|UiObject2|TestRunner):' demo-logcat-com-chave.txt > demo-logcat-vazamento-real.txt || true
echo "linhas com a chave ficticia: total=$(wc -l < demo-logcat-com-chave.txt) fora do framework de teste=$(wc -l < demo-logcat-vazamento-real.txt)" | tee verificacao-vazamento.txt
if [ -s demo-logcat-vazamento-real.txt ]; then
  echo "VAZAMENTO: chave ficticia no logcat fora do framework de teste (app/sistema)" | tee -a verificacao-vazamento.txt
  FALHAS=$((FALHAS + 1))
else
  echo "OK: chave ficticia NAO encontrada no logcat do app/sistema" | tee -a verificacao-vazamento.txt
fi
rm -f demo-logcat-com-chave.txt demo-logcat-vazamento-real.txt demo-logcat-bruto.txt

# Evidência visual do refinamento 2026-12-16: mascote animada nos
# estados + balões curto/longo (harness debug rotulado). As suítes
# acima rodam com animações desligadas (anti-flake); aqui religamos
# só para gravar, depois de todas as verificações.

# Helpers de evidência (visual + navegação): o cold start após
# `pm clear` pode passar de 6s no emulador (Demo #58: capturas
# brancas de 28KB e tags ausentes, app renderizado só no vídeo).
# Nada de sleep fixo como prova: relança limpo e aguarda a tag
# real aparecer na hierarquia antes de capturar/tocar.
dump_ui() {
  rm -f /tmp/window_dump.xml
  adb shell uiautomator dump /sdcard/window_dump.xml >/dev/null 2>&1 || true
  adb pull /sdcard/window_dump.xml /tmp/window_dump.xml >/dev/null 2>&1 || true
}
espera_tag() {
  # $1=tag $2=tentativas (2s cada). Sucesso só com a tag na hierarquia.
  local tag="$1" max="${2:-30}" i=1
  while [ "$i" -le "$max" ]; do
    dump_ui
    # Tag presente E visível na tela (drawer fechado mantém nós
    # fora da viewport; presença sozinha não prova abertura).
    if python3 - "$tag" <<'PYEOF'
import re,sys
tag=sys.argv[1]
try: xml=open('/tmp/window_dump.xml').read()
except Exception: sys.exit(1)
for node in re.findall(r'<node[^>]*>',xml):
    rid=re.search(r'resource-id="([^"]*)"',node)
    b=re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"',node)
    if rid and b and rid.group(1).endswith(tag):
        x1,y1,x2,y2=map(int,b.groups())
        if x1>=0 and y1>=0 and x2>x1 and y2>y1: sys.exit(0)
sys.exit(1)
PYEOF
    then
      echo "espera_tag $tag: presente (tentativa $i/$max)"
      return 0
    fi
    sleep 2
    i=$((i + 1))
  done
  echo "espera_tag $tag: NAO apareceu apos $max tentativas"
  return 1
}
tap_tag() {
  dump_ui
  xy=$(python3 - "$1" <<'PYEOF'
import re,sys
tag=sys.argv[1]
try: xml=open('/tmp/window_dump.xml').read()
except Exception: sys.exit(0)
for node in re.findall(r'<node[^>]*>',xml):
    rid=re.search(r'resource-id="([^"]*)"',node)
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',node)
    if rid and b and rid.group(1).endswith(tag):
        x1,y1,x2,y2=map(int,b.groups())
        if x2>x1 and y2>y1:
            print((x1+x2)//2,(y1+y2)//2); break
PYEOF
)
  if [ -z "$xy" ]; then echo "tap_tag $1: nao encontrado"; return 1; fi
  echo "tap_tag $1 -> $xy"
  adb shell input tap $xy
  sleep 2
}
relanca_app_limpo() {
  # Estado limpo e determinístico: mata, limpa, relança e só
  # retorna com a barra-orbe (nevi_menu) na hierarquia. Uma
  # segunda tentativa de relançamento se a primeira não renderizar.
  adb shell am force-stop com.nevi.app
  adb shell pm clear com.nevi.app
  adb shell am start -W -n com.nevi.app/.MainActivity
  if espera_tag nevi_menu 30; then return 0; fi
  echo "relanca_app_limpo: primeira abertura sem nevi_menu, relancando..."
  adb shell am force-stop com.nevi.app
  sleep 2
  adb shell am start -W -n com.nevi.app/.MainActivity
  espera_tag nevi_menu 30
}
captura_real() {
  # $1=destino $2=tag que prova a tela. Tela branca/vazia do cold
  # start tem ~28KB; a tela real, centenas de KB. Retenta aguardando
  # a tag; só aceita captura com conteúdo (>60KB).
  local destino="$1" tag="$2" i=1 tam=0
  while [ "$i" -le 3 ]; do
    espera_tag "$tag" 15 || return 1
    adb exec-out screencap -p > "$destino"
    tam=$(wc -c < "$destino")
    if [ "$tam" -gt 60000 ]; then
      echo "captura_real $destino: $tam bytes (tentativa $i)"
      return 0
    fi
    echo "captura_real $destino: apenas $tam bytes (tela em branco?), retentando..."
    sleep 3
    i=$((i + 1))
  done
  echo "captura_real $destino: FALHOU apos retries ($tam bytes)"
  return 1
}

echo "== EVIDENCIA VISUAL (mascote animada) =="
adb shell settings put global window_animation_scale 1
adb shell settings put global transition_animation_scale 1
adb shell settings put global animator_duration_scale 1
mkdir -p demo-screenshots/visual
relanca_app_limpo || FALHAS=$((FALHAS + 1))
captura_real demo-screenshots/visual/00-tela-principal.png nevi_menu || FALHAS=$((FALHAS + 1))
# Screenshots e vídeo EM SEQUÊNCIA, nunca simultâneos:
# screenrecord + screencap ao mesmo tempo sobre o Canvas animado
# derrubou o emulador nas Demos #50/#51. Primeiro os estados
# (ciclo de 3s do harness), depois reabre e grava sozinho.
adb shell am start -n com.nevi.app/.VisualEvidenceActivity
sleep 4
adb exec-out screencap -p > demo-screenshots/visual/01-mascote-ociosa-baloes.png
sleep 3
adb exec-out screencap -p > demo-screenshots/visual/02-mascote-pensando.png
sleep 3
adb exec-out screencap -p > demo-screenshots/visual/03-mascote-respondendo.png
sleep 3
adb exec-out screencap -p > demo-screenshots/visual/04-mascote-concluida.png
adb shell am start -n com.nevi.app/.VisualEvidenceActivity
sleep 2
adb shell rm -f /sdcard/nevi-mascote-estados.mp4
adb shell screenrecord --time-limit 14 /sdcard/nevi-mascote-estados.mp4
adb pull /sdcard/nevi-mascote-estados.mp4 demo-screenshots/visual/ || true
ls -la demo-screenshots/visual/
if [ ! -s demo-screenshots/visual/nevi-mascote-estados.mp4 ]; then
  echo "FALHOU evidencia visual: video ausente"
  FALHAS=$((FALHAS + 1))
fi

# Evidência da modernização de navegação (barra-orbe, 2026-12-17):
# capturas reais sequenciais + gravação da navegação no app real.
# Nunca screenrecord+screencap simultâneos.
echo "== EVIDENCIA NAVEGACAO (barra-orbe) =="
mkdir -p demo-screenshots/navegacao
relanca_app_limpo || FALHAS=$((FALHAS + 1))
captura_real demo-screenshots/navegacao/01-barra-orbe.png nevi_menu || FALHAS=$((FALHAS + 1))
tap_tag nevi_menu || FALHAS=$((FALHAS + 1))
captura_real demo-screenshots/navegacao/02-menu-lateral.png nevi_open_settings || FALHAS=$((FALHAS + 1))
tap_tag nevi_open_settings || FALHAS=$((FALHAS + 1))
# Configurações usa FLAG_SECURE real (proteção das chaves): o
# screencap retorna 0 bytes por design — isso NÃO é falha da
# navegação e a flag não é desativada aqui. A prova de que a tela
# abriu é a hierarquia de UI (tag nevi_settings_back presente);
# a captura bloqueada fica registrada com nome explícito.
if espera_tag nevi_settings_back 15; then
  cp /tmp/window_dump.xml demo-screenshots/navegacao/03-configuracoes-hierarquia.xml
fi
if grep -q "nevi_settings_back" demo-screenshots/navegacao/03-configuracoes-hierarquia.xml 2>/dev/null; then
  echo "OK evidencia navegacao: configuracoes abertas (hierarquia confirma)"
else
  echo "FALHOU evidencia navegacao: configuracoes nao abriram (sem nevi_settings_back na hierarquia)"
  FALHAS=$((FALHAS + 1))
fi
adb exec-out screencap -p > demo-screenshots/navegacao/03-configuracoes-flag-secure-bloqueio.png
if [ ! -s demo-screenshots/navegacao/03-configuracoes-flag-secure-bloqueio.png ]; then
  echo "OK evidencia navegacao: screencap das configuracoes bloqueado pelo FLAG_SECURE (0 bytes, esperado)"
fi
# Volta e grava a navegação sozinha (sem screencap simultâneo).
adb shell input keyevent 4
espera_tag nevi_menu 15 || true
# Evidência teclado: campo colado acima do IME, sem vão vazio.
tap_tag nevi_message_field || true
sleep 2
adb shell input text "linha1" || true
adb shell input keyevent 66 || true
adb shell input text "linha2" || true
sleep 1
captura_real demo-screenshots/navegacao/04-teclado-aberto.png nevi_message_field || FALHAS=$((FALHAS + 1))
adb shell input swipe 700 900 700 1400 300 || true
sleep 1
adb shell input keyevent 4
sleep 1
captura_real demo-screenshots/navegacao/05-teclado-fechado.png nevi_menu || FALHAS=$((FALHAS + 1))
adb shell rm -f /sdcard/nevi-navegacao.mp4
adb shell screenrecord --time-limit 24 /sdcard/nevi-navegacao.mp4 &
REC_PID=$!
sleep 2
tap_tag nevi_menu || true
sleep 2
adb shell input swipe 900 1200 100 1200 300
sleep 2
tap_tag nevi_new_chat_top || true
sleep 2
tap_tag nevi_menu || true
sleep 2
tap_tag nevi_open_settings || true
sleep 3
wait $REC_PID || true
adb pull /sdcard/nevi-navegacao.mp4 demo-screenshots/navegacao/ || true
ls -la demo-screenshots/navegacao/
# 03-configuracoes-flag-secure-bloqueio.png é intencionalmente
# 0 bytes (FLAG_SECURE); a evidência exigida é a hierarquia.
for arq in 01-barra-orbe.png 02-menu-lateral.png 03-configuracoes-hierarquia.xml 04-teclado-aberto.png 05-teclado-fechado.png nevi-navegacao.mp4; do
  if [ ! -s "demo-screenshots/navegacao/$arq" ]; then
    echo "FALHOU evidencia navegacao: $arq ausente/vazio"
    FALHAS=$((FALHAS + 1))
  fi
done

# Protótipo mascote dinâmica (debug, isolado): expressões + vídeo +
# comparação com a imagem atual, para aprovação visual.
# Robustez (Demo #50): o adb perdeu o emulador nesta seção
# ("device 'emulator-5554' not found", screenshots 0 bytes, sem
# stack trace) — flake de infra/screenrecord não pode derrubar a
# evidência nem passar despercebido. Espera/reconecta o dispositivo,
# retenta abertura/captura/vídeo e valida bytes > 0 de cada arquivo;
# só conta falha se, após os retries, a evidência não existir.
echo "== PROTOTIPO MASCOTE DINAMICA =="
mkdir -p demo-screenshots/prototipo

espera_dispositivo() {
  # Aguarda adb enxergar o emulador e o boot concluir (até ~90s).
  # Se o servidor adb perdeu o device, reinicia o servidor 1x.
  local tentativa=0
  while [ "$tentativa" -lt 30 ]; do
    if [ "$(adb get-state 2>/dev/null)" = "device" ] && \
       [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
      return 0
    fi
    tentativa=$((tentativa + 1))
    if [ "$tentativa" -eq 10 ]; then
      echo "prototipo: adb sem dispositivo, reiniciando servidor adb..."
      adb kill-server >/dev/null 2>&1
      adb start-server >/dev/null 2>&1
    fi
    sleep 3
  done
  echo "prototipo: ERRO dispositivo adb nao voltou (estado: $(adb get-state 2>&1))"
  adb devices || true
  return 1
}

captura_prototipo() {
  # $1 = arquivo destino. Retenta até 3x; exige PNG nao-vazio.
  local destino="$1" tentativa=1
  while [ "$tentativa" -le 3 ]; do
    espera_dispositivo || return 1
    adb exec-out screencap -p > "$destino" 2>/dev/null
    if [ -s "$destino" ]; then
      echo "prototipo: captura ok $destino ($(wc -c < "$destino") bytes, tentativa $tentativa)"
      return 0
    fi
    echo "prototipo: captura vazia $destino (tentativa $tentativa/3), retentando..."
    sleep 2
    tentativa=$((tentativa + 1))
  done
  echo "prototipo: ERRO captura falhou apos retries: $destino"
  return 1
}

abre_prototipo() {
  local tentativa=1
  while [ "$tentativa" -le 3 ]; do
    espera_dispositivo || return 1
    adb shell am start -n com.nevi.app/.MascotPrototypeActivity
    sleep 4
    if adb shell pidof com.nevi.app >/dev/null 2>&1; then
      echo "prototipo: MascotPrototypeActivity aberta (tentativa $tentativa)"
      return 0
    fi
    echo "prototipo: app nao respondeu apos start (tentativa $tentativa/3), retentando..."
    sleep 2
    tentativa=$((tentativa + 1))
  done
  echo "prototipo: ERRO nao abriu MascotPrototypeActivity apos retries"
  adb shell dumpsys activity activities 2>/dev/null | grep -A2 -i "mResumedActivity" || true
  return 1
}

grava_prototipo() {
  # Screenshots e vídeo EM SEQUÊNCIA, nunca simultâneos: screenrecord
  # + screencap ao mesmo tempo sobre o Canvas animado derrubou o
  # emulador nas Demos #50/#51 (adb perdeu o device). Primeiro as 5
  # expressões (ciclo de 2,8s), depois reabre e grava sozinho.
  abre_prototipo || return 1
  sleep 1
  captura_prototipo demo-screenshots/prototipo/01-ociosa.png || PROTO_OK=0
  sleep 3
  captura_prototipo demo-screenshots/prototipo/02-piscando.png || PROTO_OK=0
  sleep 3
  captura_prototipo demo-screenshots/prototipo/03-pensando.png || PROTO_OK=0
  sleep 3
  captura_prototipo demo-screenshots/prototipo/04-respondendo.png || PROTO_OK=0
  sleep 3
  captura_prototipo demo-screenshots/prototipo/05-concluida.png || PROTO_OK=0

  local tentativa=1
  while [ "$tentativa" -le 2 ]; do
    abre_prototipo || return 1
    adb shell rm -f /sdcard/nevi-prototipo-mascote.mp4
    echo "prototipo: gravando video 14s (tentativa $tentativa/2)..."
    adb shell screenrecord --time-limit 14 /sdcard/nevi-prototipo-mascote.mp4
    espera_dispositivo || return 1
    adb pull /sdcard/nevi-prototipo-mascote.mp4 demo-screenshots/prototipo/ || true
    if [ -s demo-screenshots/prototipo/nevi-prototipo-mascote.mp4 ]; then
      echo "prototipo: video ok ($(wc -c < demo-screenshots/prototipo/nevi-prototipo-mascote.mp4) bytes, tentativa $tentativa)"
      return 0
    fi
    echo "prototipo: video ausente/vazio (tentativa $tentativa/2), retentando gravacao..."
    sleep 2
    tentativa=$((tentativa + 1))
  done
  echo "prototipo: ERRO video nao gerado apos retries"
  return 1
}

PROTO_OK=1
grava_prototipo || PROTO_OK=0
ls -la demo-screenshots/prototipo/
for arq in 01-ociosa.png 02-piscando.png 03-pensando.png 04-respondendo.png 05-concluida.png nevi-prototipo-mascote.mp4; do
  if [ ! -s "demo-screenshots/prototipo/$arq" ]; then
    echo "FALHOU prototipo: evidencia ausente/vazia: $arq"
    PROTO_OK=0
  fi
done
if [ "$PROTO_OK" -ne 1 ]; then
  echo "FALHOU prototipo: evidencia incompleta apos retries (ver logs acima)"
  FALHAS=$((FALHAS + 1))
else
  echo "PASSOU prototipo: 5 screenshots + video gerados e validados (>0 bytes)"
fi

ls -la demo-screenshots/ resultados/
echo "TOTAL DE FALHAS: $FALHAS" | tee resultados/resumo.txt
test "$FALHAS" -eq 0
