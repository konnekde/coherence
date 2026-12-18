def log = new File(basedir, 'build.log').text

assert log.contains('Coherence check failed: score 1.25 > 1.00 (worst; mean 1.25)')
assert log.contains('  com.acme.shop.modules.orders  cross-family reach 0.25 > 0.20  (database)')
assert new File(basedir, 'target/coherence/report.json').text.contains('"share": 0.25')
return true
