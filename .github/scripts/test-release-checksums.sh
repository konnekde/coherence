#!/usr/bin/env bash
# Tests for release-checksums.sh on directories of a dummy jar.
# Run: .github/scripts/test-release-checksums.sh
set -euo pipefail

. "$(dirname "$0")/test-lib.sh"
script="$(cd "$(dirname "$0")" && pwd)/release-checksums.sh"

release_dir() {  # release_dir <dir> <version>: the release file, a dummy jar
  mkdir -p "$1"
  printf jar > "$1/coherence-cli-$2-all.jar"
}

release_dir "$stubs/jar" 0.1.0
"$script" "$stubs/jar" 0.1.0 > /dev/null
expected="$(printf jar | sha256sum | cut -d' ' -f1)  coherence-cli-0.1.0-all.jar"
verdict "the jar: SHA256SUMS holds exactly its line" "$(yes_if test "$(cat "$stubs/jar/SHA256SUMS")" = "$expected")"
verdict "the jar: sha256sum --check accepts it" "$(yes_if sh -c "cd '$stubs/jar' && sha256sum --check --quiet SHA256SUMS")"

mkdir "$stubs/empty"
verdict "no jar: exit 1" "$(yes_if test "$("$script" "$stubs/empty" 0.1.0 > /dev/null 2>&1; echo $?)" -eq 1)"
verdict "no jar: the message names the jar" "$(yes_if grep -q 'coherence-cli-0.1.0-all.jar' <<< "$("$script" "$stubs/empty" 0.1.0 2>&1 || true)")"
verdict "no jar: no SHA256SUMS" "$(yes_if test ! -e "$stubs/empty/SHA256SUMS")"

release_dir "$stubs/extra" 0.1.0
printf x > "$stubs/extra/stray.txt"
verdict "a stray file: exit 1" "$(yes_if test "$("$script" "$stubs/extra" 0.1.0 > /dev/null 2>&1; echo $?)" -eq 1)"
verdict "a stray file: no SHA256SUMS" "$(yes_if test ! -e "$stubs/extra/SHA256SUMS")"

release_dir "$stubs/other" 0.0.9
verdict "a jar of another version: exit 1" "$(yes_if test "$("$script" "$stubs/other" 0.1.0 > /dev/null 2>&1; echo $?)" -eq 1)"
verdict "a jar of another version: no SHA256SUMS" "$(yes_if test ! -e "$stubs/other/SHA256SUMS")"

verdict "no arguments: exit 1" "$(yes_if test "$("$script" > /dev/null 2>&1; echo $?)" -eq 1)"

finish
