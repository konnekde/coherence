def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.shop(basedir, 6, 2, 15)
fixture.profileWithMaxima(basedir, '{"normalized_entropy": 0.50, "suppressions_per_kloc": 5.00}')
new File(basedir, 'target/coherence').mkdirs()
new File(basedir, 'target/coherence/report.json').text = '{"schema_version": 1,'
fixture.commit(basedir)
return true
