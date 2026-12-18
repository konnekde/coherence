def log = new File(basedir, 'build.log').text

assert log.contains('cause: cannot write to target/blocker/out')
assert log.contains('next: choose an output folder you can write to')
assert new File(basedir, 'target/blocker').isFile()
assert new File(basedir, 'target').list().toList().sort() == ['blocker', 'shop-history']
assert new File(basedir, 'target/shop-history').list().toList() == ['history.json']
return true
