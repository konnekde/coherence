def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/history.json was made from another repository')
assert log.contains('next: run history again on this repository')
assert !new File(basedir, 'target/coherence/validation.json').exists()
assert !new File(basedir, 'target/coherence/validation.html').exists()
return true
