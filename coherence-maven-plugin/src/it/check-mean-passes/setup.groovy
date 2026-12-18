def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.scoredShop(basedir)
fixture.profileWithMaxima(basedir, '{"normalized_entropy": 0.50, "suppressions_per_kloc": 5.00}')
new File(basedir, 'coherence-mean.json').text = new File(basedir, 'coherence.json').text
        .replaceFirst('"roles"', '"score": "mean", "roles"')
fixture.commit(basedir)
return true
