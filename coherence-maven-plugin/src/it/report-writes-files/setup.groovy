def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
def first = new File(basedir, 'first')
def second = new File(basedir, 'second')
fixture.types(first, 'orders', 'java.sql.Connection', 'OrderQueries', 'OrderMapper', 'OrderExport')
fixture.types(first, 'orders', 'javax.sql.DataSource', 'OrderPool', 'OrderSource', 'OrderTimeouts')
fixture.types(second, 'billing', 'java.sql.Connection', 'InvoiceQueries', 'InvoiceMapper')
fixture.profile(basedir)
fixture.commit(basedir)
return true
