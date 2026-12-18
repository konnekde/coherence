assert new File(basedir, 'target/coherence/report.json').text.contains('"reliable": false')
assert new File(basedir, 'target/site/coherence.html').text.contains('skipped files: 3 (3.0%), not reliable')
return true
