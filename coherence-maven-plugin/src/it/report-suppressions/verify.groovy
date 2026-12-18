def index = new File(basedir, 'target/coherence/index.html').text
def page = new File(basedir, 'target/site/coherence.html').text

[index, page].each { text ->
    assert text.contains('Suppressions')
    assert text.contains('Suppr/kLOC')
}
assert page.contains('<table')
return true
