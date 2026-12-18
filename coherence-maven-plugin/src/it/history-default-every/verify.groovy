import groovy.json.JsonSlurper

def history = new JsonSlurper().parse(new File(basedir, 'target/coherence/history.json'))

assert history.samples*.ordinal == [100, 200, 250]
return true
