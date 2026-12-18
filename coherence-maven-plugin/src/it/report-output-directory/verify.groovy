assert new File(basedir, 'target/reports/coherence/report.json').isFile()
assert new File(basedir, 'target/reports/coherence/index.html').isFile()
assert !new File(basedir, 'target/coherence').exists()
