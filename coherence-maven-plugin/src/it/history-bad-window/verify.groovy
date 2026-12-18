def log = new File(basedir, 'build.log').text

assert log.contains('cause: coherence.window must be a whole number of at least 1')
assert log.contains('next: set coherence.window to a number such as 100')
assert !new File(basedir, 'target/coherence/history.json').exists()
assert !new File(basedir, 'target/coherence/history.html').exists()
return true
