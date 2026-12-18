def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.shop(basedir, 18, 2, 8)
fixture.profileWithMaxima(basedir, '{"normalized_entropy": 0.50, "suppressions_per_kloc": 5.00}')
fixture.commit(basedir)
return true
