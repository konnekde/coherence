def log = new File(basedir, 'build.log').text

assert log.contains('cause: profile file coherence.json not found')
assert log.contains('next: put coherence.json at the project root or set coherence.profile')
assert !new File(basedir, 'target/coherence').exists()
return true
