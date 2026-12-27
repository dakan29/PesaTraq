package ke.pesatrack.app.di

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ke.pesatrack.app.data.alerts.AlertNotifications
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.parser.ParserPipeline
import ke.pesatrack.app.data.sms.ImportState
import ke.pesatrack.app.data.sms.BudgetNotifications
import ke.pesatrack.app.data.sms.SenderAllowlist
import ke.pesatrack.app.data.sms.SmsMessageStore
import ke.pesatrack.app.data.sms.SmsReader
import ke.pesatrack.app.data.widget.WidgetUpdater

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SmsWorkerDependencies {
    fun database(): AppDatabase
    fun parserPipeline(): ParserPipeline
    fun senderAllowlist(): SenderAllowlist
    fun smsReader(): SmsReader
    fun smsMessageStore(): SmsMessageStore
    fun importState(): ImportState
    fun budgetNotifications(): BudgetNotifications
    fun alertNotifications(): AlertNotifications
    fun widgetUpdater(): WidgetUpdater
}
