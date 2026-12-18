def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.crossFamilyShop(basedir)
fixture.profileWithMaxima(basedir, '{"normalized_entropy": "off", "suppressions_per_kloc": "off", "fan_out_p90": "off", "reach_p90_normalized": "off", "cross_family_reach": "off"}')
fixture.commit(basedir)
return true
