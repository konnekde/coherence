def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.unreadable(basedir, 97, 3)
fixture.profile(basedir)
fixture.commit(basedir)
return true
