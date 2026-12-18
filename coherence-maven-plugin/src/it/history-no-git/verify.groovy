def log = new File(basedir, 'build.log').text

assert log =~ /cause: \S*target\/it\/history-no-git is not a git repository/
assert log.contains('next: run the build inside a git repository')
assert !new File(basedir, 'target/coherence').exists()
return true
