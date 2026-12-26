package eu.wedgess.piholecontrol.journeys

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.PiHoleControlDatabase
import eu.wedgess.piholecontrol.data.db.ConnectionDao
import eu.wedgess.piholecontrol.data.db.ConnectionSecurity
import eu.wedgess.piholecontrol.data.model.UserPreferences
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.utils.serializers.UserPreferencesSerializer
import eu.wedgess.piholecontrol.data.utils.sqldelight.portAdapter
import eu.wedgess.piholecontrol.data.utils.sqldelight.protocolAdapter
import eu.wedgess.piholecontrol.data.utils.sqldelight.uuidAdapter
import eu.wedgess.piholecontrol.di.DataModule
import eu.wedgess.piholecontrol.di.DatabaseModule
import eu.wedgess.piholecontrol.fakes.InMemoryKeys
import eu.wedgess.piholecontrol.utils.DefaultDispatchers
import eu.wedgess.piholecontrol.utils.DispatcherProvider
import java.io.File
import java.util.UUID
import javax.inject.Singleton

/**
 * The app's storage for one test: the real schema, encryption and preference format, but the database in memory
 * and the key outside the Android Keystore, which does not exist here. Everything else is the app's own.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class, DataModule::class])
object TestStorageModule {

    @Singleton
    @Provides
    fun driver(@ApplicationContext context: Context): AndroidSqliteDriver =
        AndroidSqliteDriver(PiHoleControlDatabase.Schema, context, null)

    @Singleton
    @Provides
    fun database(driver: AndroidSqliteDriver) = PiHoleControlDatabase(
        driver,
        ConnectionAdapter = Connection.Adapter(
            ProtocolAdapter = protocolAdapter,
            PortAdapter = portAdapter,
            IdAdapter = uuidAdapter
        )
    )

    @Provides
    fun dispatchers(): DispatcherProvider = DefaultDispatchers()

    @Singleton
    @Provides
    fun cipher() = SecretCipher(InMemoryKeys())

    @Singleton
    @Provides
    fun security(database: PiHoleControlDatabase, driver: AndroidSqliteDriver, cipher: SecretCipher) =
        ConnectionSecurity(database, driver, cipher)

    @Singleton
    @Provides
    fun dao(
        database: PiHoleControlDatabase,
        cipher: SecretCipher,
        security: ConnectionSecurity,
        dispatchers: DispatcherProvider
    ) = ConnectionDao(database, cipher, security, dispatchers)

    @Singleton
    @Provides
    fun preferences(@ApplicationContext context: Context): DataStore<UserPreferences> = DataStoreFactory.create(
        serializer = UserPreferencesSerializer,
        produceFile = { File(context.cacheDir, "preferences-${UUID.randomUUID()}.pb") }
    )
}
