def report = new groovy.json.JsonSlurper().parse(new File(basedir, 'target/coherence/report.json'))

assert report.score.value <= 1.00
assert report.score.worst_component == 'com.acme.shop.modules.billing'
assert report.score.worst_measure == 'suppressions_per_kloc'
return true
