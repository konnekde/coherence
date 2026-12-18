def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.scoredShop(basedir)
fixture.profileWithMaxima(basedir, '{"normalized_entropy": 0.50, "suppressions_per_kloc": 5.00}')
fixture.commit(basedir)
return true
