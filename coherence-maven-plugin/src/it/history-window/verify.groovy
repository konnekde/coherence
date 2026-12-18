import groovy.json.JsonSlurper

def history = new JsonSlurper().parse(new File(basedir, 'target/coherence/history.json'))

assert history.change_spread.collect { [it.from_ordinal, it.to_ordinal] } == [[1, 10], [11, 20], [21, 25]]
return true
