def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/report.json not found')
assert log.contains('next: add the report goal before check')
assert !new File(basedir, 'target/coherence').exists()
return true
