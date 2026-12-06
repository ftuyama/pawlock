#!/usr/bin/env bash
# Trava (ou destrava) o S9 no modo quiosque: o Pawlock vira device owner e a
# tela fica presa no app — sem barra de status, sem Home, sem Recentes.
#
#   ./tools/kiosk.sh on       instala o APK e trava
#   ./tools/kiosk.sh off      devolve o celular (remove o device owner)
#   ./tools/kiosk.sh status   mostra quem manda no aparelho
#
# "on" exige um celular sem conta nenhuma e o APK debug já compilado
# (./gradlew assembleDebug).
set -euo pipefail

pacote=br.pawlock
admin=$pacote/.PawlockAdminReceiver

cd "$(dirname "$0")/.."

# Android 10 do S9 não tem "dpm list-owners"; o dump tem.
dono() {
  adb shell dumpsys device_policy | grep -A1 "^  Device Owner" | grep "admin=" || true
}

[ $# -eq 1 ] || { echo "uso: $0 on|off|status" >&2; exit 2; }

case "$1" in
on)
  apk=app/build/outputs/apk/debug/app-debug.apk
  [ -f "$apk" ] || { echo "sem $apk — rode ./gradlew assembleDebug antes" >&2; exit 1; }

  contas=$(adb shell dumpsys account | grep -c "Account {" || true)
  if [ "$contas" -ne 0 ]; then
    echo "o celular tem $contas conta(s); remova em Configurações > Contas" >&2
    echo "antes, senão o Android recusa o device owner" >&2
    exit 1
  fi

  adb install -t -r "$apk"
  if [ -n "$(dono)" ]; then
    echo "device owner já existe: $(dono)"
    echo "para trocar, rode $0 off antes"
  else
    adb shell dpm set-device-owner "$admin"
  fi
  adb shell am start -n "$pacote/.MainActivity"
  ;;
off)
  adb shell dpm remove-active-admin "$admin"
  ;;
status)
  if [ -n "$(dono)" ]; then
    echo "device owner: $(dono)"
  else
    echo "sem device owner — quiosque inativo, só tela cheia"
  fi
  ;;
*)
  echo "uso: $0 on|off|status" >&2
  exit 2
  ;;
esac
