def log = new File(basedir, 'build.log').text

assert new File(basedir, 'target/coherence/report.json').isFile()
assert new File(basedir, 'target/coherence/index.html').isFile()
assert !new File(basedir, 'target/coherence/history.json').exists()
assert !new File(basedir, 'target/coherence/validation.json').exists()
assert !(log =~ /coherence:[^:]+:(history|validate) /)
return true
