def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.shop(basedir, 6, 2, 15)
new File(basedir, 'target/coherence').mkdirs()
new File(basedir, 'target/coherence/report.json').text = """{"schema_version": 1, "repository": "check-skip", "commit": "4f2a9c1000000000000000000000000000000000",
 "profile_name": "coherence.json", "profile_hash": "sha256:0", "excluded": [], "files": 1, "skipped": [],
 "components": [{"name": "com.acme.shop.modules.orders", "group": null, "module": ".",
   "size": {"lines": 1000, "types": 1}, "paradigm_mix": [],
   "suppressions": {"per_kloc": 99.0, "by_kind": {}}}]}"""
new File(basedir, 'coherence.json').text = '''\
{"schema_version": 1,
 "scan": {"source_roots": ["src/main/java"]},
 "components": {"rules": [{"prefix": "com.acme.shop.modules", "depth": 1}]},
 "families": {"database": {"jpa": {"matchers": [{"import_prefix": "jakarta.persistence"}]}}}}
'''
fixture.commit(basedir)
return true
