package ke.pesatrack.app.data.widget

import android.app.Application
import android.content.Context
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ke.pesatrack.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class WidgetFormattingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private val snapshot = WidgetSnapshot(
        spentCents = 1_234_500,
        budgetCents = 3_000_000,
        remainingBudgetCents = 1_765_500,
        safeDailyCents = 58_850
    )

    @Test
    fun hiddenModeNeverExposesAmountsOrCurrency() {
        val spent = WidgetUpdater.spentText(context, snapshot, hideAmounts = true)
        val safeDaily = WidgetUpdater.safeDailyText(context, snapshot, hideAmounts = true)

        assertEquals("Spent •••• of ••••", spent)
        assertEquals("Safe daily ••••", safeDaily)
        assertFalse(spent.contains("KES"))
        assertFalse(spent.contains("12,345"))
        assertFalse(safeDaily.contains("KES"))
    }

    @Test
    fun visibleModeShowsSpentVersusBudgetAndSafeDailyAmount() {
        val spent = WidgetUpdater.spentText(context, snapshot, hideAmounts = false)
        val safeDaily = WidgetUpdater.safeDailyText(context, snapshot, hideAmounts = false)

        assertEquals("Spent KES 12,345 of KES 30,000", spent)
        assertEquals("Safe daily KES 588.5", safeDaily)
    }

    @Test
    fun noBudgetStringsKeepSpendingPrivateInHiddenMode() {
        val noBudget = WidgetCalculator.compute(
            spentCents = 25_000,
            monthlyBudgetCents = null,
            today = java.time.LocalDate.of(2026, 12, 27)
        )

        val hiddenSpent = WidgetUpdater.spentText(context, noBudget, hideAmounts = true)
        val hiddenDaily = WidgetUpdater.safeDailyText(context, noBudget, hideAmounts = true)

        assertEquals("Spent •••• · No budget set", hiddenSpent)
        assertEquals("Safe daily —", hiddenDaily)
        assertEquals(
            "Spent KES 250 · No budget set",
            WidgetUpdater.spentText(context, noBudget, hideAmounts = false)
        )
    }

    @Test
    fun formatsCentsWithoutUnnecessaryDecimals() {
        assertEquals("KES 0", WidgetUpdater.formatCents(0))
        assertEquals("KES 50", WidgetUpdater.formatCents(5_000))
        assertEquals("KES 1,234.56", WidgetUpdater.formatCents(123_456))
    }

    @Test
    fun layoutTextAndContentDescriptionHideAmountsWhenPrivate() {
        val parent = FrameLayout(context)
        val views = WidgetUpdater.buildViews(context, snapshot, hideAmounts = true)
        val root = views.apply(context, parent)

        val spent = root.findViewById<TextView>(R.id.widget_spent).text.toString()
        val safeDaily = root.findViewById<TextView>(R.id.widget_safe_daily).text.toString()
        val description = root.contentDescription?.toString().orEmpty()

        assertTrue(spent.contains("••••"))
        assertTrue(safeDaily.contains("••••"))
        assertTrue(description.contains("••••"))
        assertFalse(spent.contains("KES"))
        assertFalse(safeDaily.contains("KES"))
        assertFalse(description.contains("12,345"))
    }

    @Test
    fun layoutShowsAmountsWhenUserOptsIn() {
        val parent = FrameLayout(context)
        val views = WidgetUpdater.buildViews(context, snapshot, hideAmounts = false)
        val root = views.apply(context, parent)

        assertEquals(
            "Spent KES 12,345 of KES 30,000",
            root.findViewById<TextView>(R.id.widget_spent).text.toString()
        )
        assertEquals(
            "Safe daily KES 588.5",
            root.findViewById<TextView>(R.id.widget_safe_daily).text.toString()
        )
    }
}
