def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.profile(basedir)
fixture.history(basedir, new File(basedir, 'first'), 25)
return true
