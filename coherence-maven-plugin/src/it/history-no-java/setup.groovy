def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.profile(basedir)
fixture.git(basedir, 'init', '-q', '-b', 'main')
(1..25).each { change ->
    new File(basedir, 'notes.txt').text = "change ${change}\n"
    fixture.git(basedir, 'add', '--all')
    fixture.git(basedir, 'commit', '-q', '-m', "change ${change}")
}
return true
