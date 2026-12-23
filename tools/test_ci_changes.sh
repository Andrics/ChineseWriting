#!/usr/bin/env bash
# Tests ci_changes.sh in a throwaway repository.
set -euo pipefail
script=$(cd "$(dirname "$0")" && pwd)/ci_changes.sh
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
git init -q -b main
git config user.name Test
git config user.email test@example.com
git config commit.gpgsign false

commit() {
  local file
  for file in "$@"; do
    mkdir -p "$(dirname "$file")"
    echo "$RANDOM$RANDOM" >> "$file"
  done
  git add -A
  git commit -q -m "Change $*"
}
expect() {
  local event=$1 want="app=$2 signing=$3" got
  got=$("$script" "$event" 2> /dev/null | paste -sd ' ')
  if [ "$got" != "$want" ]; then
    echo "FAILED: $4: expected $want, but got $got"
    exit 1
  fi
}
# Merges a pull request that changes the given files, as GitHub does before it runs the checks.
pull_request() {
  git checkout -q -B change main
  commit "$@"
  git checkout -q -B merged main
  git merge -q --no-ff -m Merge change
}

commit README.md app/Main.kt
expect push true true "without a published version"
git tag v1.0.1
expect workflow_dispatch true true "started by hand"
expect push false false "nothing new since the last version"

pull_request README.md docs/screenshots/a.png tools/build_chinese_data.py
expect pull_request false false "documents in a pull request"
pull_request tools/create_signing_key.ps1 README.md
expect pull_request false true "the key script in a pull request"
pull_request README.md app/Main.kt
expect pull_request true true "the app in a pull request"
pull_request tools/new_script.sh
expect pull_request true true "an unknown file"
pull_request app/README.md
expect pull_request true true "a document inside the app"
pull_request .github/workflows/ci.yml
expect pull_request true true "the workflow"

git checkout -q -B merged main
mkdir -p docs
git mv app/Main.kt docs/Main.kt
git commit -q -m "Move a file out of the app"
expect push true true "a file moved out of the app"

git checkout -q main
commit README.md tools/sign_apk.sh
expect push false false "documents and scripts on main"
commit app/Main.kt
commit README.md
expect push true true "a document after an app change that was not published"
git tag v1.0.2
commit README.md
expect push false false "a document after a published app change"
echo "Choosing the checks works."
