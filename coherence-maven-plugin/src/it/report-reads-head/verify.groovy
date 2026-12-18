def report = new File(basedir, 'target/coherence/report.json').text

assert report.contains('"jdbc": 1.0')
assert !report.contains('datasource')
