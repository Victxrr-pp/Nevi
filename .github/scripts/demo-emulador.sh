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

ls -la demo-screenshots/ resultados/
echo "TOTAL DE FALHAS: $FALHAS" | tee resultados/resumo.txt
test "$FALHAS" -eq 0
