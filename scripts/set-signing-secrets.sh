#!/usr/bin/env bash
# Stores the Lock-in release keystore as GitHub Actions secrets so CI signs every APK with the same key.
#   scripts/set-signing-secrets.sh path/to/lockin-release.jks [owner/repo]
# Prompts for the keystore password (the key password is the same).
set -euo pipefail

KEYSTORE="${1:?usage: $0 lockin-release.jks [owner/repo]}"
REPO="${2:-Aezdek/Randomness}"
ALIAS="${ALIAS:-lockin}"
command -v gh >/dev/null || { echo "The GitHub CLI (gh) is required and must be logged in" >&2; exit 1; }
[ -f "$KEYSTORE" ] || { echo "No such file: $KEYSTORE" >&2; exit 1; }

read -rsp "Keystore password: " PASSWORD; echo
keytool -list -keystore "$KEYSTORE" -storepass "$PASSWORD" -alias "$ALIAS" >/dev/null

base64 < "$KEYSTORE" | tr -d '\n' | gh secret set LOCKIN_KEYSTORE_BASE64 --repo "$REPO"
printf '%s' "$PASSWORD" | gh secret set LOCKIN_KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' "$ALIAS" | gh secret set LOCKIN_KEY_ALIAS --repo "$REPO"
printf '%s' "$PASSWORD" | gh secret set LOCKIN_KEY_PASSWORD --repo "$REPO"
echo "Secrets set on $REPO."
