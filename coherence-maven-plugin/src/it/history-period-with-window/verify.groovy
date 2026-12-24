def log = new File(basedir, 'build.log').text

assert log.contains('cause: coherence.period cannot be combined with coherence.every or coherence.window')
assert log.contains('next: set coherence.period alone, or coherence.every and coherence.window')
assert !new File(basedir, 'target/coherence/history.json').exists()
return true
