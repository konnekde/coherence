def log = new File(basedir, 'build.log').text

assert log.contains('cause: target/coherence/history.json not found')
assert log.contains('next: add the history goal before validate, or set coherence.historyFile')
assert !new File(basedir, 'target/coherence').exists()
return true
