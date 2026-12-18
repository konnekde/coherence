assert new File(basedir, 'target/coherence/report.json').text.contains('"profile_hash": "sha256:')
assert new File(basedir, 'target/coherence/index.html').text.contains('profile: coherence.json')
