def cliOutput = File.createTempDir('coherence-cli', '')
def java = new File(System.getProperty('java.home'), 'bin/java').path
def process = new ProcessBuilder(java, '-jar', cliJar, 'measure', '--repo', '.', '--profile', 'coherence.json',
        '--out', cliOutput.path).directory(basedir).redirectErrorStream(true).start()
def output = process.inputStream.text
assert process.waitFor() == 0: output

def withoutTime = { File report -> report.text.replaceAll(/"generated_at": "[^"]*"/, '"generated_at": "-"') }
def built = withoutTime(new File(basedir, 'target/coherence/report.json'))

assert built.contains('"datasource": 0.5')
assert built == withoutTime(new File(cliOutput, 'report.json'))
cliOutput.deleteDir()
