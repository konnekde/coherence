def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.types(basedir, 'orders', 'java.sql.Connection', 'OrderQueries', 'OrderMapper', 'OrderExport', 'OrderStore',
        'OrderCache')
fixture.profile(basedir)
fixture.commit(basedir)
fixture.types(basedir, 'orders', 'javax.sql.DataSource', 'OrderQueries', 'OrderMapper', 'OrderExport')
return true
