assert new File(basedir, 'target/coherence/validation.json').isFile()
assert new File(basedir, 'target/coherence/validation.html').isFile()
assert !new File(basedir, 'target/coherence/history.json').exists()
return true
