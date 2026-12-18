def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.unreadable(basedir, 100, 0)
fixture.profile(basedir)
fixture.commit(basedir)
return true
