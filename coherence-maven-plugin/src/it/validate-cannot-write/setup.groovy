def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.profile(basedir)
fixture.history(basedir, basedir, 25)
fixture.commandHistory(basedir, cliJar, new File(basedir, 'target/shop-history/history.json'))
new File(basedir, 'target/blocker').text = 'a file, not a folder'
return true
