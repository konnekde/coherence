def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.crossFamilyShop(basedir)
[[name: 'at-0.2', maximum: '0.2'], [name: 'at-0.3', maximum: '0.3'], [name: 'off', maximum: '"off"']].each {
    def folder = new File(basedir, "config/${it.name}")
    folder.mkdirs()
    fixture.profileWithMaxima(folder, '{"normalized_entropy": "off", "suppressions_per_kloc": "off", "fan_out_p90": "off", "reach_p90_normalized": "off", "cross_family_reach": ' + it.maximum + '}')
}
fixture.commit(basedir)
return true
