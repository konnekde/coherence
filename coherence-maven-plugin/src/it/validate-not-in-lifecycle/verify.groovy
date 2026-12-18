assert !new File(basedir, 'target/coherence/validation.json').exists()
assert !(new File(basedir, 'build.log').text =~ /coherence:[^:]+:validate /)
return true
