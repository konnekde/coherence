def log = new File(basedir, 'build.log').text

assert log.count('cause: coherence.maxNormalizedEntropy must be a number above 0 or off') == 3
assert log.count('cause: coherence.maxSuppressionsPerKloc must be a number above 0 or off') == 1
assert log.count('cause: coherence.maxFanOutP90 must be a number above 0 or off') == 1
assert log.count('cause: coherence.maxFanInP90 must be a number above 0 or off') == 1
assert log.count('cause: coherence.maxReachP90Normalized must be a number above 0 or off') == 1
assert log.count('next: set a number above 0 or off, or remove the parameter') == 7
return true
