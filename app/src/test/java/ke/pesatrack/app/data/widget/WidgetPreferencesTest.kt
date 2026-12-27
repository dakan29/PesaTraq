package ke.pesatrack.app.data.widget

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class WidgetPreferencesTest {
    @Test
    fun widgetAmountsAreHiddenByDefaultAndPreferencePersists() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = WidgetPreferences(context)

        assertTrue(preferences.isHideAmounts())

        preferences.setHideAmounts(false)
        assertFalse(preferences.isHideAmounts())

        preferences.setHideAmounts(true)
        assertTrue(preferences.isHideAmounts())
    }
}
