def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/history.json has schema_version 99, expected 1')
assert log.contains('next: run history again with the same tool version')
assert !new File(basedir, 'target/coherence/validation.json').exists()
assert !new File(basedir, 'target/coherence/validation.html').exists()
return true
