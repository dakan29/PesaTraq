package ke.pesatrack.app.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.DbKeyProvider
import ke.pesatrack.app.data.db.SeedDatabaseCallback
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import kotlinx.coroutines.runBlocking

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDbKeyProvider(@ApplicationContext context: Context) = DbKeyProvider(context)

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyProvider: DbKeyProvider
    ): AppDatabase {
        val passphrase = runBlocking { keyProvider.passphrase() }
        return Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .addCallback(SeedDatabaseCallback())
            .build()
    }

    private const val DATABASE_NAME = "pesatrack.db"
}
