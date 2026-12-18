def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.profile(basedir)
fixture.history(basedir, basedir, 25)
fixture.writeHistory(basedir, '{"schema_version": 99}')
return true
