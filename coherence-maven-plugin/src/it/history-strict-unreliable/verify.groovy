def log = new File(basedir, 'build.log').text

assert log.contains('cause: 2 of 3 samples are not reliable and --strict is set')
assert log.contains('next: fix or exclude the unreadable files, or run without -Dcoherence.strict=true')
assert !new File(basedir, 'target/coherence').exists()
return true
