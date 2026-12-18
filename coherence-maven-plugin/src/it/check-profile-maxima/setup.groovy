def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.shop(basedir, 6, 2, 15)
fixture.profileWithMaxima(basedir, '{"normalized_entropy": 0.9, "suppressions_per_kloc": 8.0}')
fixture.commit(basedir)
return true
