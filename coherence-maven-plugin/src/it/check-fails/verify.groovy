def log = new File(basedir, 'build.log').text

assert log.contains('Coherence check failed: score 1.62 > 1.00 (worst; mean 0.71)')
assert log.contains('com.acme.shop.modules.orders   normalized entropy 0.81 > 0.50  (database, layer db)')
assert log.contains('com.acme.shop.modules.billing  suppressions per 1000 lines 7.50 > 5.00  (whole component)')
assert new File(basedir, 'target/coherence/report.json').isFile()
assert new File(basedir, 'target/coherence/index.html').text.contains('<tr><td>normalized entropy</td><td data-sort="0.50">0.50</td></tr>')
return true
