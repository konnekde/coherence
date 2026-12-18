def report = new File(basedir, 'target/coherence/report.json').text

assert !report.contains('stale')
assert report.contains('"schema_version": 1')
