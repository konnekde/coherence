def log = new File(basedir, 'build.log').text

assert log.contains('Coherence check failed: score 1.40 > 1.00 (worst; mean 1.40)')
assert log.contains('  com.acme.shop.modules.orders  fan-out p90 7 > 5  (whole component)')
assert new File(basedir, 'target/coherence/report.json').text.contains('"fan_out_p90": 7')
return true
