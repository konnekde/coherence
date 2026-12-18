def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/history.json was made with another profile')
assert log.contains('next: run history again with this profile')
assert !new File(basedir, 'target/coherence/validation.json').exists()
assert !new File(basedir, 'target/coherence/validation.html').exists()
return true
