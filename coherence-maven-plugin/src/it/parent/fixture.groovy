def gitWith = { File repository, Map environment, String... arguments ->
    def command = ['git', '-c', 'user.name=Mira', '-c', 'user.email=mira@example.com',
                   '-c', 'commit.gpgsign=false', '-c', 'core.hooksPath=/dev/null'] + arguments.toList()
    def builder = new ProcessBuilder(command).directory(repository).redirectErrorStream(true)
    builder.environment().put('GIT_CONFIG_GLOBAL', '/dev/null')
    builder.environment().putAll(environment)
    def process = builder.start()
    def output = process.inputStream.text
    assert process.waitFor() == 0: output
    output
}

def git = { File repository, String... arguments -> gitWith(repository, [:], arguments) }

def types = { File module, String component, String imported, String... names ->
    def folder = new File(module, "src/main/java/com/acme/shop/modules/${component}/db")
    folder.mkdirs()
    names.each { name ->
        new File(folder, "${name}.java").text =
                "package com.acme.shop.modules.${component}.db;\nimport ${imported};\npublic class ${name} {}\n"
    }
}

def unreadable = { File module, int readable, int broken ->
    types(module, 'orders', 'java.sql.Connection', *(1..readable).collect { "Readable${it}".toString() })
    def folder = new File(module, 'src/main/java/com/acme/shop/modules/orders/db')
    (1..broken).each { new File(folder, "Broken${it}.java").text = 'package com.acme.shop.modules.orders.db;\npublic class {\n' }
}

def profile = { File repository ->
    new File(repository, 'coherence.json').text = new File(basedir, '../parent/coherence.json').text
}

def profileWithMaxima = { File repository, String maxima ->
    new File(repository, 'coherence.json').text = new File(basedir, '../parent/coherence.json').text
            .replaceFirst('"roles"', '"maxima": ' + maxima + ', "roles"')
}

// The shop of the check scenarios: orders mixes jdbc and datasource in its layer db; billing has 2000 lines.
// 6 and 2 types give shares of 75% and 25% (entropy 0.81); 15 suppressions in 2000 lines are 7.50 per 1000 lines.
def shop = { File repository, int jdbcTypes, int datasourceTypes, int billingSuppressions ->
    types(repository, 'orders', 'java.sql.Connection', *(1..jdbcTypes).collect { "Jdbc${it}".toString() })
    types(repository, 'orders', 'javax.sql.DataSource', *(1..datasourceTypes).collect { "Pooled${it}".toString() })
    def folder = new File(repository, 'src/main/java/com/acme/shop/modules/billing')
    folder.mkdirs()
    def rules = (1..billingSuppressions).collect { "\"rule${it}\"" }.join(', ')
    def source = "package com.acme.shop.modules.billing;\n@SuppressWarnings({${rules}})\npublic class Billing {}\n"
    new File(folder, 'Billing.java').text = source + '\n' * (2000 - source.readLines().size())
}

// The shop of the score scenarios: the shop above with orders padded to 4000 lines and a catalog of 7350 lines and no
// suppression. Against the maxima 0.50 and 5.00 the worst component is orders at 1.62 and the mean is 0.71.
def scoredShop = { File repository ->
    shop(repository, 6, 2, 15)
    def padded = new File(repository, 'src/main/java/com/acme/shop/modules/orders/db/Jdbc1.java')
    padded.text = padded.text + '\n' * (3979 - padded.text.readLines().size())
    def folder = new File(repository, 'src/main/java/com/acme/shop/modules/catalog')
    folder.mkdirs()
    def source = 'package com.acme.shop.modules.catalog;\npublic class Catalog {}\n'
    new File(folder, 'Catalog.java').text = source + '\n' * (7350 - source.readLines().size())
}

// Eleven types of orders: U1 and U2 use L1 to L7, L8 and L9 are used by nobody. Fan-out p90 is 7, reach p90 is 7 of
// 11 types (0.64).
def fanOutShop = { File repository ->
    def folder = new File(repository, 'src/main/java/com/acme/shop/modules/orders')
    folder.mkdirs()
    def fields = (1..7).collect { "L${it} l${it};" }.join(' ')
    ['U1', 'U2'].each {
        new File(folder, "${it}.java").text = "package com.acme.shop.modules.orders;\npublic class ${it} { ${fields} }\n"
    }
    (1..9).each {
        new File(folder, "L${it}.java").text = "package com.acme.shop.modules.orders;\npublic class L${it} {}\n"
    }
}

// Four types of orders: the magnet Json is used by A, B and C. Fan-in p90 is 3 (Json's), fan-out p90 is 1.
def fanInShop = { File repository ->
    def folder = new File(repository, 'src/main/java/com/acme/shop/modules/orders')
    folder.mkdirs()
    new File(folder, 'Json.java').text = "package com.acme.shop.modules.orders;\npublic class Json {}\n"
    ['A', 'B', 'C'].each {
        new File(folder, "${it}.java").text =
                "package com.acme.shop.modules.orders;\npublic class ${it} { Json json; }\n"
    }
}

// Four types of orders in the layer db: A (jdbc) uses B (datasource) and C (jdbc), D (jdbc) stands alone. Only A
// reaches both ways: cross-family reach 0.25 of 4 classified types, edge share 0.50 (1 of 2 eligible edges).
def crossFamilyShop = { File repository ->
    def folder = new File(repository, 'src/main/java/com/acme/shop/modules/orders/db')
    folder.mkdirs()
    def type = { String name, String imported, String uses ->
        new File(folder, "${name}.java").text =
                "package com.acme.shop.modules.orders.db;\nimport ${imported};\npublic class ${name} { ${uses} }\n"
    }
    type('A', 'java.sql.Connection', 'B b; C c;')
    type('B', 'javax.sql.DataSource', '')
    type('C', 'java.sql.Connection', '')
    type('D', 'java.sql.Connection', '')
}

def commit = { File repository ->
    git(repository, 'init', '-q', '-b', 'main')
    git(repository, 'add', '--all')
    git(repository, 'commit', '-q', '-m', 'the project')
}

// The history of the history scenarios: change n adds the type T<n> to orders in the module. Changes 9 to 16 add
// the second way (datasource), all the others the first (jdbc), so the second way grows and then stops.
def history = { File repository, File module, int changes ->
    git(repository, 'init', '-q', '-b', 'main')
    (1..changes).each { change ->
        def imported = change in 9..16 ? 'javax.sql.DataSource' : 'java.sql.Connection'
        types(module, 'orders', imported, "T${change}".toString())
        git(repository, 'add', '--all')
        git(repository, 'commit', '-q', '-m', "change ${change}")
    }
}

// The history of the period scenarios: one change per date, each adding a type T<n> to orders in the module and
// committed at that date (an ISO instant), so that a change falls in the day, week and month of its date.
def datedHistory = { File repository, File module, List<String> isoDates ->
    git(repository, 'init', '-q', '-b', 'main')
    isoDates.eachWithIndex { date, index ->
        types(module, 'orders', 'java.sql.Connection', "T${index + 1}".toString())
        git(repository, 'add', '--all')
        gitWith(repository, [GIT_COMMITTER_DATE: date], 'commit', '-q', '-m', "change ${index + 1}")
    }
}

// Cuts the repository down to its last changes, as a clone from a file:// URL with --depth does (D6).
def shallow = { File repository, int depth ->
    def source = new File(repository, 'target/source.git')
    source.parentFile.mkdirs()
    java.nio.file.Files.move(new File(repository, '.git').toPath(), source.toPath())
    git(repository, 'init', '-q', '-b', 'main')
    git(repository, 'fetch', '-q', '--depth', "${depth}".toString(), "file://${source}".toString(), 'main')
    git(repository, 'update-ref', 'refs/heads/main', 'FETCH_HEAD')
    git(repository, 'reset', '-q')
}

// A history.json made by the command, sampled every 10 changes, as it stands in a build that ran history earlier.
def commandHistory = { File repository, String cliJar, File file ->
    def out = File.createTempDir('coherence-history', '')
    def java = new File(System.getProperty('java.home'), 'bin/java').path
    def process = new ProcessBuilder(java, '-jar', cliJar, 'history', '--repo', '.', '--profile', 'coherence.json',
            '--out', out.path, '--every', '10').directory(repository).redirectErrorStream(true).start()
    def output = process.inputStream.text
    assert process.waitFor() == 0: output
    file.parentFile.mkdirs()
    file.text = new File(out, 'history.json').text
    out.deleteDir()
}

// The history.json of the output folder, as the text says.
def writeHistory = { File repository, String text ->
    def file = new File(repository, 'target/coherence/history.json')
    file.parentFile.mkdirs()
    file.text = text
}

// A history.json made by the command, in which the string value of the key is another one.
def tamperedHistory = { File repository, String cliJar, String key ->
    def file = new File(repository, 'target/coherence/history.json')
    commandHistory(repository, cliJar, file)
    file.text = file.text.replaceFirst("\"${key}\": \"[^\"]*\"", "\"${key}\": \"another\"")
}

// A git in <repository>/bin that fails the one command and passes every other to the git behind it on the PATH; the
// invoker.properties put bin first on the PATH.
def failingGit = { File repository, String command ->
    def script = new File(repository, 'bin/git')
    script.parentFile.mkdirs()
    script.text = """#!/bin/sh
for argument in "\$@"; do
  if [ "\$argument" = ${command} ]; then echo "fatal: bad object" >&2; exit 128; fi
done
PATH="\${PATH#*:}" exec git "\$@"
"""
    script.setExecutable(true)
}

return [git: git, types: types, failingGit: failingGit, commandHistory: commandHistory,
        writeHistory: writeHistory, tamperedHistory: tamperedHistory, unreadable: unreadable, profile: profile, profileWithMaxima: profileWithMaxima,
        shop: shop, scoredShop: scoredShop, fanOutShop: fanOutShop, fanInShop: fanInShop, crossFamilyShop: crossFamilyShop, commit: commit,
        history: history, datedHistory: datedHistory, shallow: shallow]
