def log = new File(basedir, 'build.log').text

assert log.count('cause: coherence.period must be day, week or month') == 3
assert log.count('next: set coherence.period to day, week or month') == 3
assert !new File(basedir, 'target/coherence/history.json').exists()
assert !new File(basedir, 'target/coherence/history.html').exists()
return true
