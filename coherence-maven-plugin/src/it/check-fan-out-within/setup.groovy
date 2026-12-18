def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.fanOutShop(basedir)
fixture.profileWithMaxima(basedir, '{"normalized_entropy": "off", "suppressions_per_kloc": "off", "fan_out_p90": 8, "reach_p90_normalized": 0.7}')
fixture.commit(basedir)
return true
