def log = new File(basedir, 'build.log').text

// the log holds all four builds: the profile's 0.2 fails, 0.3 passes, off beats 0.2, the pom's 0.20 beats off
assert log.count('Coherence check failed') == 2
assert log.count('com.acme.shop.modules.orders  cross-family reach 0.25 > 0.20  (database)') == 2
return true
