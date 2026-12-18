def log = new File(basedir, 'build.log').text

assert log.contains('cause: coherence.maxCrossFamilyReach must be a number above 0 or off')
assert log.contains('next: set a number above 0 or off, or remove the parameter')
return true
