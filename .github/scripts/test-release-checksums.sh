#!/usr/bin/env bash
# Tests for release-checksums.sh on source directories of a dummy jar and signature.
# Run: .github/scripts/test-release-checksums.sh
set -euo pipefail

. "$(dirname "$0")/test-lib.sh"
script="$(cd "$(dirname "$0")" && pwd)/release-checksums.sh"

source_dir() {  # source_dir <dir> <version>: the build output, a dummy jar and its signature
  mkdir -p "$1"
  printf jar > "$1/coherence-cli-$2-all.jar"
  printf sig > "$1/coherence-cli-$2-all.jar.asc"
}
listing() {  # listing <dir>: the entries, dotfiles included, in a fixed order whatever the locale
  LC_ALL=C ls -A "$1"
}
run() {  # run <args...>: the script's exit code; the output goes to $stubs/output
  local code=0
  "$script" "$@" > "$stubs/output" 2>&1 || code=$?
  echo "$code"
}

source_dir "$stubs/ok" 0.1.0
code=$(run "$stubs/ok" "$stubs/ok-out" 0.1.0)
expected="$(printf jar | sha256sum | cut -d' ' -f1)  coherence-cli-0.1.0-all.jar"
files="$(printf 'SHA256SUMS\ncoherence-cli-0.1.0-all.jar\ncoherence-cli-0.1.0-all.jar.asc')"
verdict "the files: exit 0" "$(yes_if test "$code" -eq 0)" "exit $code"
verdict "the files: the jar and its signature are copied, with SHA256SUMS, nothing else" \
  "$(yes_if test "$(listing "$stubs/ok-out")" = "$files")"
verdict "the files: the signature is copied unchanged" "$(yes_if test "$(cat "$stubs/ok-out/coherence-cli-0.1.0-all.jar.asc")" = sig)"
verdict "the files: SHA256SUMS holds exactly the jar's line" "$(yes_if test "$(cat "$stubs/ok-out/SHA256SUMS")" = "$expected")"
verdict "the files: sha256sum --check accepts it" "$(yes_if sh -c "cd '$stubs/ok-out' && sha256sum --check --quiet SHA256SUMS")"

source_dir "$stubs/empty-out-source" 0.1.0
mkdir "$stubs/empty-out"
code=$(run "$stubs/empty-out-source" "$stubs/empty-out" 0.1.0)
verdict "an existing empty out dir: exit 0" "$(yes_if test "$code" -eq 0)" "exit $code"
verdict "an existing empty out dir: the three files are written" "$(yes_if test "$(listing "$stubs/empty-out")" = "$files")"

mkdir "$stubs/no-jar"
printf sig > "$stubs/no-jar/coherence-cli-0.1.0-all.jar.asc"
code=$(run "$stubs/no-jar" "$stubs/no-jar-out" 0.1.0)
verdict "no jar: exit 1" "$(yes_if test "$code" -eq 1)" "exit $code"
verdict "no jar: the message names the jar" "$(yes_if grep -q 'coherence-cli-0.1.0-all.jar is missing' "$stubs/output")"
verdict "no jar: nothing is written" "$(yes_if test ! -e "$stubs/no-jar-out")"

mkdir "$stubs/no-asc"
printf jar > "$stubs/no-asc/coherence-cli-0.1.0-all.jar"
code=$(run "$stubs/no-asc" "$stubs/no-asc-out" 0.1.0)
verdict "no signature: exit 1" "$(yes_if test "$code" -eq 1)" "exit $code"
verdict "no signature: the message names the signature" "$(yes_if grep -q 'coherence-cli-0.1.0-all.jar.asc is missing' "$stubs/output")"
verdict "no signature: nothing is written" "$(yes_if test ! -e "$stubs/no-asc-out")"

source_dir "$stubs/stray-source" 0.1.0
mkdir "$stubs/stray-out"
printf x > "$stubs/stray-out/stray.txt"
code=$(run "$stubs/stray-source" "$stubs/stray-out" 0.1.0)
verdict "a stray file: exit 1" "$(yes_if test "$code" -eq 1)" "exit $code"
verdict "a stray file: the message names it" "$(yes_if grep -q 'stray.txt' "$stubs/output")"
verdict "a stray file: the out dir is untouched" "$(yes_if test "$(listing "$stubs/stray-out")" = stray.txt)"

source_dir "$stubs/hidden-source" 0.1.0
mkdir "$stubs/hidden-out"
printf x > "$stubs/hidden-out/.stray"
code=$(run "$stubs/hidden-source" "$stubs/hidden-out" 0.1.0)
verdict "a hidden .stray file: exit 1" "$(yes_if test "$code" -eq 1)" "exit $code"
verdict "a hidden .stray file: the message names it" "$(yes_if grep -q '\.stray' "$stubs/output")"
verdict "a hidden .stray file: the out dir is untouched" "$(yes_if test "$(listing "$stubs/hidden-out")" = .stray)"

source_dir "$stubs/other" 0.0.9
code=$(run "$stubs/other" "$stubs/other-out" 0.1.0)
verdict "files of another version: exit 1" "$(yes_if test "$code" -eq 1)" "exit $code"
verdict "files of another version: nothing is written" "$(yes_if test ! -e "$stubs/other-out")"

code=$(run)
verdict "no arguments: exit 1" "$(yes_if test "$code" -eq 1)" "exit $code"

finish
