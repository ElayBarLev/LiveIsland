#!/usr/bin/env bash
# Set up the build toolchain on the dev PC (CachyOS / Arch): JDK 21 + Android SDK in ~/Android/Sdk.
# Safe to re-run. Needs sudo only for the JDK (pacman).
set -euo pipefail

SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
PACKAGES=(
  "platform-tools"
  "platforms/android-37.0"
  "build-tools/36.0.0"  # AGP 9.5's default; it would also auto-install it on first build
)

# --- JDK 21 ---------------------------------------------------------------
if ! command -v java >/dev/null || ! java -version 2>&1 | grep -q '"21'; then
  echo ">> Installing JDK 21 (pacman, needs sudo)"
  sudo pacman -S --needed --noconfirm jdk21-openjdk
  sudo archlinux-java set java-21-openjdk
fi
java -version 2>&1 | head -1

# --- SDK command-line tools ----------------------------------------------
if [[ ! -x "$SDK/cmdline-tools/latest/bin/android" ]]; then
  echo ">> Downloading Android command-line tools into $SDK"
  mkdir -p "$SDK/cmdline-tools"
  tmp="$(mktemp -d)"
  trap 'rm -rf "$tmp"' EXIT
  # Find the current Linux zip from Google's repository manifest instead of hard-coding a build number.
  zip="$(curl -fsSL https://dl.google.com/android/repository/repository2-3.xml \
    | grep -oE 'commandlinetools-linux-[0-9]+_latest\.zip' | sort -t- -k3 -n | tail -1)"
  [[ -n "$zip" ]] || { echo "Could not find the cmdline-tools zip in the manifest" >&2; exit 1; }
  curl -fL --progress-bar -o "$tmp/tools.zip" "https://dl.google.com/android/repository/$zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  rm -rf "$SDK/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
fi

# Recent cmdline-tools replace sdkmanager with the "android" CLI, which collects usage metrics unless
# --no-metrics follows the subcommand.
ANDROID_CLI="$SDK/cmdline-tools/latest/bin/android"
echo ">> Installing: ${PACKAGES[*]}"
for pkg in "${PACKAGES[@]}"; do
  "$ANDROID_CLI" --sdk="$SDK" sdk install --no-metrics "$pkg"
done

# --- Environment ----------------------------------------------------------
if command -v fish >/dev/null; then
  fish -c "set -Ux ANDROID_HOME '$SDK'; fish_add_path -U '$SDK/platform-tools' '$SDK/cmdline-tools/latest/bin'"
fi
# Gradle reads local.properties when ANDROID_HOME isn't in the environment (e.g. non-fish shells).
repo="$(cd "$(dirname "$0")/.." && pwd)"
echo "sdk.dir=$SDK" > "$repo/local.properties"

echo ">> Done. SDK: $SDK"
