def log = new File(basedir, 'build.log').text

assert log.contains('cause: coherence.score must be worst or mean')
assert log.contains('next: set worst or mean, or remove the parameter')
return true
