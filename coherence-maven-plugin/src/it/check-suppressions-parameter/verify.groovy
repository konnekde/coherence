def log = new File(basedir, 'build.log').text

assert log.count('Coherence check failed') == 1
assert log.contains('Coherence check failed: score 1.62 > 1.00 (worst; mean 0.95)')
assert log.contains('com.acme.shop.modules.orders  normalized entropy 0.81 > 0.50  (database, layer db)')
assert !log.contains('com.acme.shop.modules.billing  suppressions per 1000 lines')
return true
