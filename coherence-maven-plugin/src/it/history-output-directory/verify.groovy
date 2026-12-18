assert new File(basedir, 'target/out/history.json').isFile()
assert new File(basedir, 'target/out/history.html').isFile()
assert !new File(basedir, 'target/coherence/history.json').exists()
assert !new File(basedir, 'target/coherence/history.html').exists()
return true
