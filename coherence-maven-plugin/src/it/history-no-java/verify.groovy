def log = new File(basedir, 'build.log').text

assert log.contains('cause: no Java sources in any sample')
assert log.contains('next: name the folders that hold your code in the scan section of the profile')
assert !new File(basedir, 'target/coherence').exists()
return true
