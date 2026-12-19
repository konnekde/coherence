#!/usr/bin/env bash
# Writes <dir>/SHA256SUMS for the files of a GitHub release: coherence-cli-<version>-all.jar, one "<sha256>  <name>"
# line. Refuses a directory that holds anything else, so a missing jar, a jar of another version or a stray file fails
# the release.
# Tests: .github/scripts/test-release-checksums.sh
set -euo pipefail

[ $# -eq 2 ] || { echo "usage: release-checksums.sh <dir> <version>" >&2; exit 1; }
dir=$1
version=$2

expected="coherence-cli-$version-all.jar"
found=$(ls "$dir" | sort)
[ "$found" = "$expected" ] || { printf 'release-checksums: %s must hold exactly:\n%s\nfound:\n%s\n' "$dir" "$expected" "$found" >&2; exit 1; }

(cd "$dir" && sha256sum "$expected" > SHA256SUMS)
