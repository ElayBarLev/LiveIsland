#!/usr/bin/env bash
# Create the local release keystore (outside the repo, so `git clean -x` can't delete it) and point Gradle at it
# through ~/.gradle/gradle.properties. Run once. BACK UP the keystore: losing it means users must uninstall to update.
set -euo pipefail

KEYSTORE="${1:-$HOME/.config/liveisland/release.jks}"
PROPS="$HOME/.gradle/gradle.properties"
ALIAS="liveisland"

if [[ -e "$KEYSTORE" ]]; then
  echo "Keystore already exists: $KEYSTORE" >&2
  exit 1
fi
if [[ -f "$PROPS" ]] && grep -q '^liveisland\.keystore\.' "$PROPS"; then
  echo "$PROPS already configures a LiveIsland keystore." >&2
  exit 1
fi

mkdir -p "$(dirname "$KEYSTORE")" "$(dirname "$PROPS")"
PASS="$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)"

keytool -genkeypair -v -keystore "$KEYSTORE" -storetype PKCS12 -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" -dname "CN=LiveIsland" >/dev/null 2>&1
chmod 600 "$KEYSTORE"

{
  echo ""
  echo "# LiveIsland release signing (created by scripts/make-release-key.sh)"
  echo "liveisland.keystore.file=$KEYSTORE"
  echo "liveisland.keystore.password=$PASS"
  echo "liveisland.key.alias=$ALIAS"
  echo "liveisland.key.password=$PASS"
} >> "$PROPS"
chmod 600 "$PROPS"

echo "Created $KEYSTORE and configured $PROPS."
echo "Back it up somewhere safe (both the .jks and the password in $PROPS)."
