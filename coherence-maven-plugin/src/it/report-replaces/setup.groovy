def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.types(basedir, 'orders', 'java.sql.Connection', 'OrderQueries', 'OrderMapper', 'OrderExport')
fixture.profile(basedir)
fixture.commit(basedir)
new File(basedir, 'target/coherence').mkdirs()
new File(basedir, 'target/coherence/report.json').text = '{"stale": true}\n'
return true
