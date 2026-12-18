def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.types(basedir, 'orders', 'java.sql.Connection', 'OrderQueries', 'OrderMapper', 'OrderExport')
fixture.types(basedir, 'orders', 'javax.sql.DataSource', 'OrderPool', 'OrderSource', 'OrderTimeouts')
fixture.profile(basedir)
fixture.commit(basedir)
return true
