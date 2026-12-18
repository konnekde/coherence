import groovy.json.JsonSlurper

def history = new JsonSlurper().parse(new File(basedir, 'target/coherence/history.json'))

assert history.shallow == true
assert new File(basedir, 'build.log').readLines().contains(
        '[WARNING] warning: shallow clone; history sees only the last 5 changes')
return true
