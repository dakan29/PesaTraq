package ke.pesatrack.app.data.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.util.Log
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetDependencies {
    fun widgetUpdater(): WidgetUpdater
}

internal fun widgetUpdater(context: Context): WidgetUpdater =
    EntryPointAccessors.fromApplication(
        context.applicationContext,
        WidgetDependencies::class.java
    ).widgetUpdater()

class PesaWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                widgetUpdater(context).update(appWidgetIds)
            } catch (error: Exception) {
                Log.e(TAG, "Could not refresh PesaTraQ widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        requestWidgetUpdate(context)
    }

    companion object {
        private const val TAG = "PesaTraQ.Widget"

        fun requestWidgetUpdate(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    widgetUpdater(context).updateAll()
                } catch (error: Exception) {
                    Log.e(TAG, "Could not update PesaTraQ widgets", error)
                }
            }
        }
    }
}
