def commit = (new File(basedir, 'target/coherence/report.json').text =~ /"commit": "([0-9a-f]{7})/)[0][1]
def page = new File(basedir, 'target/site/coherence.html').text.replaceAll(/<[^>]+>/, ' ').replaceAll(/\s+/, ' ')

assert page.contains("commit $commit")
assert page.contains('profile coherence.json')
assert page.contains('skipped files: 0 (0.0%)')
assert page.contains('Component Types Lines Mixed Worst mix Suppr/kLOC')
assert page.contains('com.acme.shop.modules.orders 6 18 1 1.00 database, db 0.00')
assert page.contains('Where competing ways mix (worst first)')
assert page.contains('com.acme.shop.modules.orders / db / database datasource 50% jdbc 50% 1.00')
assert new File(basedir, 'target/site/project-reports.html').text.contains('href="coherence.html"')
return true
