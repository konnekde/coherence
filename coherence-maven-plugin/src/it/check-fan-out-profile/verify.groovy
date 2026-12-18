def log = new File(basedir, 'build.log').text

// the log holds all four builds: both lines, the reach line, nothing, the fan-out line
assert log.count('Coherence check failed') == 3
assert log.count('com.acme.shop.modules.orders  fan-out p90 7 > 5  (whole component)') == 2
assert log.count('com.acme.shop.modules.orders  reach p90 normalized 0.64 > 0.50  (whole component)') == 2
return true
