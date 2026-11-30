#!/usr/bin/env bash
# Dev loop against the connected phone. Usage: scripts/phone.sh <command>
#   install   build + install the debug app
#   run       install, then launch it
#   log       logcat filtered to Live Update promotion/rate-limit messages and our own tags
#   grant     grant overlay + usage access via appops (skips the settings screens while developing)
#   reset     clear the debug app's data
#   promo     dump our notifications and whether they were promoted
#   uninstall-old   remove the Obtainium build signed with the burned key (needed once)
set -euo pipefail
cd "$(dirname "$0")/.."

PKG="dev.elay.liveisland.debug"
OLD_PKG="dev.elay.liveisland"

adb get-state >/dev/null 2>&1 || { echo "No device. Plug in USB or 'adb connect <ip:port>'." >&2; exit 1; }

case "${1:-}" in
  install) ./gradlew installDebug ;;
  run)
    ./gradlew installDebug
    adb shell am start -n "$PKG/dev.elay.liveisland.MainActivity"
    ;;
  log) adb logcat -v time -s NotificationService:V LiveIsland:V AndroidRuntime:E ;;
  grant)
    adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
    adb shell appops set "$PKG" GET_USAGE_STATS allow
    adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS
    echo "Granted overlay, usage access and notifications to $PKG"
    ;;
  reset) adb shell pm clear "$PKG" ;;
  promo) adb shell dumpsys notification --noredact | grep -E "pkg=$PKG|PROMOTED|flags=" | grep -A2 "pkg=$PKG" || true ;;
  uninstall-old)
    if adb shell pm list packages | grep -qx "package:$OLD_PKG"; then
      read -r -p "Uninstall $OLD_PKG (the Obtainium build, loses its settings)? [y/N] " ok
      [[ "$ok" == [yY] ]] && adb uninstall "$OLD_PKG"
    else
      echo "$OLD_PKG is not installed."
    fi
    ;;
  *) sed -n '2,10p' "$0"; exit 1 ;;
esac
