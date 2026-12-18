assert new File(basedir, 'target/coherence/report.json').isFile()
assert new File(basedir, 'target/coherence/index.html').isFile()
assert !new File(basedir, 'first/target/coherence').exists()
assert !new File(basedir, 'second/target/coherence').exists()
assert new File(basedir, 'build.log').readLines().count { it.endsWith('/target/coherence/report.json') } == 1
