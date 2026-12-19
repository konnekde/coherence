#!/usr/bin/env bash
# Collects the files of a GitHub release into <out dir> and writes <out dir>/SHA256SUMS: copies
# coherence-cli-<version>-all.jar and its signature coherence-cli-<version>-all.jar.asc (written by maven-gpg-plugin)
# from <source dir>, and checksums the jar, one "<sha256>  <name>" line. The signature is not checksummed: it verifies
# the jar itself. Refuses a missing jar or signature, or an out dir that holds anything else (dotfiles count).
# Tests: .github/scripts/test-release-checksums.sh
set -euo pipefail

[ $# -eq 3 ] || { echo "usage: release-checksums.sh <source dir> <out dir> <version>" >&2; exit 1; }
source_dir=$1
out_dir=$2
version=$3

jar="coherence-cli-$version-all.jar"
signature="$jar.asc"

for file in "$jar" "$signature"; do
  [ -f "$source_dir/$file" ] || { echo "release-checksums: $source_dir/$file is missing" >&2; exit 1; }
done
if [ -d "$out_dir" ] && [ -n "$(ls -A "$out_dir")" ]; then
  printf 'release-checksums: %s must be empty or absent, found:\n%s\n' "$out_dir" "$(ls -A "$out_dir")" >&2
  exit 1
fi

mkdir -p "$out_dir"
cp "$source_dir/$jar" "$source_dir/$signature" "$out_dir/"
(cd "$out_dir" && sha256sum "$jar" > SHA256SUMS)
