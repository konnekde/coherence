def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/history.json is not valid JSON')
assert log.contains('next: run history again')
assert !new File(basedir, 'target/coherence/validation.json').exists()
assert !new File(basedir, 'target/coherence/validation.html').exists()
return true
