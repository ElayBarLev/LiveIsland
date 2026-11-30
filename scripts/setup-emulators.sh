#!/usr/bin/env bash
# Install the Android emulator and AOSP x86_64 system images, then create AVDs for local smoke tests.
# Safe to re-run: existing packages are skipped, existing AVDs are kept.
#
#   scripts/setup-emulators.sh          # API 37 only (li-api37)
#   scripts/setup-emulators.sh 37 33    # API 37 and the minSdk 33 floor (li-api33)
#
# Run headless (KVM required; swiftshader keeps it independent of the host GPU):
#   ~/Android/Sdk/emulator/emulator -avd li-api37 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect &
#   adb wait-for-device; adb shell 'while [[ -z $(getprop sys.boot_completed) ]]; do sleep 1; done'
set -euo pipefail

SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
ANDROID_CLI="$SDK/cmdline-tools/latest/bin/android"
AVDMANAGER="$SDK/cmdline-tools/latest/bin/avdmanager"
APIS=("$@")
[[ ${#APIS[@]} -gt 0 ]] || APIS=(37)

[[ -x "$ANDROID_CLI" ]] || { echo "No SDK command-line tools; run scripts/setup-sdk.sh first" >&2; exit 1; }
[[ -w /dev/kvm ]] || echo "warning: /dev/kvm is not writable; the emulator will be very slow" >&2

# System-image directory names: API 37+ carries a minor version ("android-37.0"), older ones don't.
image_dir() {
  if (( $1 >= 37 )); then echo "android-$1.0"; else echo "android-$1"; fi
}

# The "android" CLI replaced sdkmanager; --no-metrics must follow the subcommand.
"$ANDROID_CLI" --sdk="$SDK" sdk install --no-metrics emulator
for api in "${APIS[@]}"; do
  # "default" = plain AOSP, no Google APIs.
  "$ANDROID_CLI" --sdk="$SDK" sdk install --no-metrics "system-images/$(image_dir "$api")/default/x86_64"
done

for api in "${APIS[@]}"; do
  name="li-api$api"
  if "$AVDMANAGER" list avd -c 2>/dev/null | grep -qx "$name"; then
    echo ">> AVD $name exists"
    continue
  fi
  echo ">> Creating AVD $name"
  echo no | "$AVDMANAGER" create avd --name "$name" --device pixel_7 \
    --package "system-images;$(image_dir "$api");default;x86_64"
  # A bit more RAM than the default keeps HWUI from thrashing under swiftshader.
  cfg="$HOME/.android/avd/$name.avd/config.ini"
  if [[ -f "$cfg" ]]; then
    sed -i 's/^hw.ramSize=.*/hw.ramSize=3072/' "$cfg"
    grep -q '^hw.ramSize=' "$cfg" || echo 'hw.ramSize=3072' >>"$cfg"
  fi
done

echo ">> Done. AVDs:"
"$AVDMANAGER" list avd -c
