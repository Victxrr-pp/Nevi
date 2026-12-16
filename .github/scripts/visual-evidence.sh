#!/usr/bin/env bash
# Evidência visual do refinamento (emulador, animações ligadas):
# grava a mascote ciclando IDLE/THINKING/RESPONDING/COMPLETED no
# harness debug e captura screenshots por estado + tela principal.
set +e
mkdir -p visual-evidence
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm clear com.nevi.app

# Tela principal real (mascote ociosa + tipografia).
adb shell am start -n com.nevi.app/.MainActivity
sleep 6
adb exec-out screencap -p > visual-evidence/00-tela-principal.png

# Harness debug: estados da mascote + balões curto/longo.
adb shell am start -n com.nevi.app/.VisualEvidenceActivity
sleep 4
adb shell screenrecord --time-limit 14 /sdcard/nevi-mascote-estados.mp4 &
REC_PID=$!
sleep 1
adb exec-out screencap -p > visual-evidence/01-mascote-ociosa-baloes.png
sleep 3
adb exec-out screencap -p > visual-evidence/02-mascote-pensando.png
sleep 3
adb exec-out screencap -p > visual-evidence/03-mascote-respondendo.png
sleep 3
adb exec-out screencap -p > visual-evidence/04-mascote-concluida.png
wait $REC_PID
adb pull /sdcard/nevi-mascote-estados.mp4 visual-evidence/ || true
ls -la visual-evidence/
test -s visual-evidence/nevi-mascote-estados.mp4
