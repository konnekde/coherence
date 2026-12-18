def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.types(basedir, 'orders', 'java.sql.Connection', 'OrderQueries', 'OrderMapper')
new File(basedir, 'coherence.json').text = '''\
{"schema_version": 1,
 "scan": {"source_roots": ["src/main/java"]},
 "components": {"rules": [{"prefix": "com.acme.shop.modules", "depth": 1}]},
 "families": {"database": {"jpa": {"matchers": [{"import_prefix": "jakarta.persistence"}]}}}}
'''
fixture.commit(basedir)
return true
