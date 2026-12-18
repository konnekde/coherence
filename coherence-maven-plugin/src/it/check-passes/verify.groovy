assert !new File(basedir, 'build.log').text.contains('Coherence check failed')
assert new File(basedir, 'target/coherence/report.json').isFile()
return true
