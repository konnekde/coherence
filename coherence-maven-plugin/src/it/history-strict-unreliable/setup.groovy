def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.profile(basedir)
fixture.git(basedir, 'init', '-q', '-b', 'main')
// 5 types in each of the first 19 changes; change 20 adds 2 readable and 3 unreadable files (100 files, 3 broken);
// each later change adds 1.
(1..25).each { change ->
    def readable = change < 20 ? 5 : change == 20 ? 2 : 1
    fixture.types(basedir, 'orders', 'java.sql.Connection', *(1..readable).collect { "T${change}x${it}".toString() })
    if (change == 20) {
        (1..3).each {
            new File(basedir, "src/main/java/com/acme/shop/modules/orders/db/Broken${it}.java").text =
                    'package com.acme.shop.modules.orders.db;\npublic class {\n'
        }
    }
    fixture.git(basedir, 'add', '--all')
    fixture.git(basedir, 'commit', '-q', '-m', "change ${change}")
}
return true
