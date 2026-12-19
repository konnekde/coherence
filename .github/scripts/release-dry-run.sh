#!/usr/bin/env bash
# Release dry run: builds the release profile at version 0.1.0 in a throwaway copy of the working tree, with the
# Central upload and the signing switched off, and checks central-bundle.zip: its files against an exact allowlist (the
# jars, POMs, sources, Javadoc and their checksums of the three modules) and its POMs for the metadata Central requires.
# Publishes nothing. Signatures are not checked here: signing runs only in the real release.
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
version=0.1.0
repo_url=https://github.com/konnekde/coherence
developer_connection=scm:git:git@github.com:konnekde/coherence.git
copy=$(mktemp -d)
trap 'rm -rf "${copy:?}"' EXIT

expected_listing() {
  local group=tech/konnek/coherence file suffix
  for file in coherence-parent/$version/coherence-parent-$version.pom \
    coherence-cli/$version/coherence-cli-$version.pom coherence-cli/$version/coherence-cli-$version{,-all,-sources,-javadoc}.jar \
    coherence-maven-plugin/$version/coherence-maven-plugin-$version.pom \
    coherence-maven-plugin/$version/coherence-maven-plugin-$version{,-sources,-javadoc}.jar; do
    for suffix in "" .md5 .sha1 .sha256 .sha512; do echo "$group/$file$suffix"; done
  done | sort
}

# Central requires url, licenses, developers and scm on every POM. The child POMs inherit them from coherence-parent, so
# the parent POM (the one without a <parent>, exactly one) must hold the licenses, developers and scm itself, and every
# module's resolved (effective) POM must name the repository itself in its url and scm: Maven appends the module name to
# an inherited url and scm unless the parent opts out.
check_pom_metadata() {
  local bundle=$1 pom module content element value effective scm parentless=0
  while read -r pom; do
    module=$(basename "$(dirname "$(dirname "$pom")")")
    content=$(unzip -p "$bundle" "$pom")
    if ! grep -q '<parent>' <<< "$content"; then
      parentless=$((parentless + 1))
      for element in '<licenses>' '<developers>' '<scm'; do
        grep -q "$element" <<< "$content" || { echo "release dry run: $pom has no $element element, which Central requires" >&2; return 1; }
      done
    fi
    effective="$copy/effective-$module.xml"
    mvn -B -ntp -q help:effective-pom -pl ":$module" -Doutput="$effective"
    scm=$(sed -n '/^  <scm/,/^  <\/scm>/p' "$effective")
    grep -qx "  <url>$repo_url</url>" "$effective" ||
      { echo "release dry run: $module resolves a <url> other than $repo_url (an appended module path?)" >&2; return 1; }
    for value in "<connection>scm:git:$repo_url.git</connection>" "<developerConnection>$developer_connection</developerConnection>" "<url>$repo_url</url>"; do
      grep -qF "$value" <<< "$scm" ||
        { echo "release dry run: $module resolves an <scm> without $value (an appended module path?)" >&2; return 1; }
    done
  done < <(unzip -Z1 "$bundle" | grep '\.pom$')
  [ "$parentless" -eq 1 ] || { echo "release dry run: $parentless POMs without a <parent> in the bundle, expected exactly one (the parent POM)" >&2; return 1; }
}

(cd "$root" && git ls-files -z --cached --others --exclude-standard | tar --null -T - -cf -) | tar -xf - -C "$copy"
cd "$copy"
mvn -B -ntp -q versions:set -DnewVersion="$version" -DgenerateBackupPoms=false

mvn -B -ntp -P release deploy -DskipUpload=true -Dgpg.skip -Dmaven.install.skip=true

check_pom_metadata target/central-publishing/central-bundle.zip

unzip -Z1 target/central-publishing/central-bundle.zip | sort > "$copy/listing.txt"
expected_listing > "$copy/expected.txt"
diff "$copy/expected.txt" "$copy/listing.txt" || { echo "release dry run: central-bundle.zip differs from the allowlist (expected -, found +)" >&2; exit 1; }
echo "release dry run: central-bundle.zip holds exactly the $(wc -l < "$copy/expected.txt" | tr -d ' ') allowed files"
