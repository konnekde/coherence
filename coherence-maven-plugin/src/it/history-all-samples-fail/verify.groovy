def log = new File(basedir, 'build.log').text

assert log.contains('cause: all 3 samples failed to measure')
assert log.contains('next: run measure on the newest commit to see the error')
assert !new File(basedir, 'target/coherence').exists()
return true
