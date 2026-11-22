package ke.pesatrack.app.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ke.pesatrack.app.data.parser.ParserPipeline
import ke.pesatrack.app.data.sms.ContentSmsReader
import ke.pesatrack.app.data.sms.RoomSmsMessageStore
import ke.pesatrack.app.data.sms.SenderAllowlist
import ke.pesatrack.app.data.sms.SmsMessageStore
import ke.pesatrack.app.data.sms.SmsReader

@Module
@InstallIn(SingletonComponent::class)
object SmsModule {
    @Provides
    @Singleton
    fun provideSenderAllowlist(@ApplicationContext context: Context) =
        SenderAllowlist(context)

    @Provides
    @Singleton
    fun provideSmsReader(
        @ApplicationContext context: Context,
        allowlist: SenderAllowlist
    ): SmsReader = ContentSmsReader(context, allowlist)

    @Provides
    @Singleton
    fun provideParserPipeline() = ParserPipeline()

    @Provides
    @Singleton
    fun provideSmsMessageStore(store: RoomSmsMessageStore): SmsMessageStore = store
}
