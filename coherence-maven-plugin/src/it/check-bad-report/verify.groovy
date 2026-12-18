def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/report.json is not valid JSON')
assert log.contains('next: run the report goal again before check')
return true
