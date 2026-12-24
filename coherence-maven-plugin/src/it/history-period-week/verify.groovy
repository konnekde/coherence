import groovy.json.JsonSlurper

def history = new JsonSlurper().parse(new File(basedir, 'target/coherence/history.json'))
def log = new File(basedir, 'build.log').text

assert history.period == 'week'
assert history.samples*.period == ['2026-W10', '2026-W12']
assert history.change_spread*.period == ['2026-W10', '2026-W12']
assert log.contains('2 samples, one per week')
return true
