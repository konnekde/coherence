def log = new File(basedir, 'build.log').text

assert log.contains('cause: 3 of 100 files cannot be read and --strict is set')
assert log.contains('next: fix or exclude the unreadable files, or run without -Dcoherence.strict=true')
assert !new File(basedir, 'target/coherence/report.json').exists()
assert !new File(basedir, 'target/coherence/index.html').exists()
