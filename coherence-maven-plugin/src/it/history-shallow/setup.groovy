def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.profile(basedir)
fixture.history(basedir, basedir, 25)
fixture.shallow(basedir, 5)
return true
