def log = new File(basedir, 'build.log').text

assert log.contains('Coherence check passed: score 0.71 <= 1.00 (mean; worst 1.62)')
assert log.contains('com.acme.shop.modules.orders   normalized entropy 0.81 > 0.50  (database, layer db)')
assert log.contains('com.acme.shop.modules.billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)')
assert log.contains('Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)')
return true
