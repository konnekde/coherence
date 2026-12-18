def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/report.json has schema_version 2, expected 1')
assert log.contains('next: run the report goal of the same plugin version before check')
return true
