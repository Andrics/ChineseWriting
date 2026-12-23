#!/usr/bin/env bash
# Tests sign_apk.sh with a throwaway key: test_sign_apk.sh <apk> <folder from create_signing_key.ps1 -TestFolder>
set -euo pipefail
apk=$1
key=$(cat "$2/SIGNING_KEY")
password=$(cat "$2/SIGNING_PASSWORD")
sign=$(dirname "$0")/sign_apk.sh
fail() { echo "FAILED: $1"; exit 1; }

cp "$apk" test.apk
SIGNING_KEY= SIGNING_PASSWORD= "$sign" test.apk
cmp "$apk" test.apk || fail "without a key the app must stay as it is"

if SIGNING_KEY=$key SIGNING_PASSWORD= "$sign" test.apk; then fail "a missing password must stop the release"; fi
if SIGNING_KEY=$key SIGNING_PASSWORD=wrong "$sign" test.apk; then fail "a wrong password must stop the release"; fi

SIGNING_KEY="$key"$'\r\n' SIGNING_PASSWORD="$password"$'\n' "$sign" test.apk | tee first.txt
grep -q 'CN=Chinese Writing' first.txt || fail "the app must be signed with the new key"

# The next release has to have the same certificate, or Android refuses the update.
cp "$apk" next.apk
SIGNING_KEY=$key SIGNING_PASSWORD=$password "$sign" next.apk > next.txt
cmp first.txt next.txt || fail "two releases must have the same certificate"
echo "Signing works."
