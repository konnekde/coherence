def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.types(basedir, 'orders', 'java.sql.Connection', 'OrderQueries', 'OrderMapper')
new File(basedir, 'config').mkdirs()
fixture.profile(new File(basedir, 'config'))
fixture.commit(basedir)
return true
