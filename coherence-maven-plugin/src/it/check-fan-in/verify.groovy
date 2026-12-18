def log = new File(basedir, 'build.log').text

// the log holds both builds: the first fails on the fan-in maximum, the second has it off
assert log.count('Coherence check failed: score 1.50 > 1.00 (worst; mean 1.50)') == 1
assert log.count('  com.acme.shop.modules.orders  fan-in p90 3 > 2  (whole component)') == 1
assert log.count('Coherence check failed') == 1
assert new File(basedir, 'target/coherence/report.json').text.contains('"fan_in_p90": 3')
return true
