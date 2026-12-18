import groovy.json.JsonSlurper

def history = new JsonSlurper().parse(new File(basedir, 'target/coherence/history.json'))

assert history.samples*.ordinal == [10, 20, 25]
assert new File(basedir, 'target/coherence/history.html').isFile()
assert !new File(basedir, 'first/target/coherence').exists()
assert !new File(basedir, 'second/target/coherence').exists()

def log = new File(basedir, 'build.log').readLines()
def goal = log.findIndexOf { it ==~ /\[INFO\] --- coherence:[^:]+:history \(default-cli\) @ shop ---/ }
def lines = log.drop(goal + 1).takeWhile { !it.startsWith('[INFO] ----') }

assert goal >= 0
assert lines.size() == 5
assert lines.take(4) == ['[INFO] 3 samples, every 10 changes',
                         '[INFO] wrote target/coherence/history.json',
                         '[INFO] wrote target/coherence/history.html',
                         '[INFO] wrote target/coherence/coherence.css']
assert lines.last().startsWith('[INFO] 3 samples (3 ok')
return true
