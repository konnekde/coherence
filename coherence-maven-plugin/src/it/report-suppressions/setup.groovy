def fixture = evaluate(new File(basedir, '../parent/fixture.groovy'))
fixture.types(basedir, 'orders', 'java.sql.Connection', 'OrderQueries', 'OrderMapper')
new File(basedir, 'src/main/java/com/acme/shop/modules/orders/db/OrderExport.java').text = '''\
package com.acme.shop.modules.orders.db;
import java.sql.Connection;
@SuppressWarnings("unchecked")
public class OrderExport {} // NOPMD
'''
fixture.profile(basedir)
def profile = new File(basedir, 'coherence.json')
profile.text = profile.text.replace('"roles"', '"suppressions": ["SuppressWarnings", "NOPMD"], "roles"')
fixture.commit(basedir)
return true
