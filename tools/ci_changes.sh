#!/usr/bin/env bash
# Tells CI which checks a change needs: ci_changes.sh <name of the GitHub event>
# Prints app=true for everything, including a new version on main, and signing=true for the signing test.
# A file that is not listed here counts as part of the app, so that nothing is skipped by mistake.
set -euo pipefail

app=false
signing=false
case $1 in
  pull_request)
    # GitHub checks out the pull request merged into its target branch, which is the first parent.
    files=$(git diff --name-only --no-renames HEAD^1 HEAD)
    ;;
  push)
    # Comparing with the last published version also finds app changes whose own run was cancelled or failed.
    if version=$(git describe --tags --abbrev=0 --match 'v*'); then
      files=$(git diff --name-only --no-renames "$version" HEAD)
    else
      files='(no version yet)'
    fi
    ;;
  *)
    files='(started by hand)'
    ;;
esac

while IFS= read -r file; do
  case $file in
    '') ;;
    README.md | THIRD_PARTY.md | docs/* | tools/build_chinese_data.py) ;;
    tools/create_signing_key.ps1 | tools/test_create_signing_key.ps1 | tools/sign_apk.sh | tools/test_sign_apk.sh)
      # The pull request has tested these, and every new version tests them again.
      if [ "$1" = pull_request ]; then signing=true; fi
      ;;
    *)
      echo "Needs every check: $file" >&2
      app=true
      signing=true
      ;;
  esac
done <<< "$files"

echo "Result: app=$app signing=$signing" >&2
echo "app=$app"
echo "signing=$signing"
