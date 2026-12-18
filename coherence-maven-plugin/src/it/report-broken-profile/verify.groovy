def log = new File(basedir, 'build.log').text

assert log.contains('cause: coherence.json: way "jpa" has no rationale')
assert log.contains('next: write why the way exists')
assert !new File(basedir, 'target/coherence').exists()
