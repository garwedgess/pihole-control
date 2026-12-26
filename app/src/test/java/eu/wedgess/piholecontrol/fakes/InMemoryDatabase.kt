package eu.wedgess.piholecontrol.fakes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.PiHoleControlDatabase
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.db.ConnectionSecurity
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.utils.sqldelight.portAdapter
import eu.wedgess.piholecontrol.data.utils.sqldelight.protocolAdapter
import eu.wedgess.piholecontrol.data.utils.sqldelight.uuidAdapter
import eu.wedgess.piholecontrol.utils.DispatcherProvider

/** The real schema on real SQLite, gone when [driver] is closed. Needs Robolectric. */
class InMemoryDatabase(wrap: (SqlDriver) -> SqlDriver = { it }) {
    val driver: SqlDriver = wrap(
        AndroidSqliteDriver(
            PiHoleControlDatabase.Schema,
            ApplicationProvider.getApplicationContext<Context>(),
            null
        )
    )
    val database = PiHoleControlDatabase(
        driver = driver,
        ConnectionAdapter = Connection.Adapter(
            IdAdapter = uuidAdapter,
            ProtocolAdapter = protocolAdapter,
            PortAdapter = portAdapter
        )
    )

    val keys = InMemoryKeys()
    val cipher = SecretCipher(keys)
    val security = ConnectionSecurity(database, driver, cipher)

    fun connectionDao(dispatchers: DispatcherProvider) = ConnectionDao(database, cipher, security, dispatchers)
}
