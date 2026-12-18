import groovy.json.JsonSlurper

def validation = new JsonSlurper().parse(new File(basedir, 'target/coherence/validation.json'))

assert validation.measures*.measure.sort() == ['change spread', 'cross-family reach', 'degree', 'migrations', 'mix',
                                               'reach', 'size', 'suppressions']
assert new File(basedir, 'target/coherence/validation.html').isFile()
assert new File(basedir, 'target/coherence/history.html').isFile()

def log = new File(basedir, 'build.log').readLines()
assert log.contains('[INFO] wrote target/coherence/validation.json')
assert log.contains('[INFO] wrote target/coherence/validation.html')
assert log.any { it.startsWith('[INFO] 8 measures: ') }
return true
