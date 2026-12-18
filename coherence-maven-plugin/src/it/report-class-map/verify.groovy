import groovy.xml.XmlSlurper

def folder = new File(basedir, 'target/coherence')
def map = new XmlSlurper().parse(new File(folder, 'graph.svg'))

assert map.circle.findAll { it.@class == 'class' }.size() == 2
assert map.rect.any { it.@class == 'package' && it.@'data-name' == 'com.acme.shop.modules.orders.db' }
assert new File(folder, 'coherence.css').text.contains('#2e3a8c')
assert new File(folder, 'index.html').text.contains('<img src="graph.svg" alt="Class map: 2 classes')
assert new File(basedir, 'build.log').readLines().count { it.endsWith('/target/coherence/graph.svg') } == 1
return true
