package ke.pesatrack.app.ui.insights.openui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.openui.compose.OpenUIView
import com.openui.lang.OpenUIError
import ke.pesatrack.app.ui.theme.PesaTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h1600dp", application = Application::class)
class InsightsOpenUIRenderingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val dashboard = InsightsOpenUIFixture.dashboard()

    @Test
    fun `renders the generated brief cleanly and runs its actions`() {
        val errorReports = mutableListOf<List<OpenUIError>>()
        var refreshes = 0
        var openedTransactions = 0

        composeRule.setContent {
            PesaTrackTheme(darkTheme = false) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    InsightsOpenUIBrief(
                        dashboard = dashboard,
                        filter = null,
                        budgetCents = 0L,
                        recurring = listOf(InsightBriefRecurring("Rent", 750_000L)),
                        onOpenTransactions = { openedTransactions += 1 },
                        onRefresh = { refreshes += 1 },
                        modifier = Modifier.fillMaxWidth(),
                        onError = { errorReports += it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Money brief").assertIsDisplayed()
        composeRule.onNodeWithText("Spent this period").assertIsDisplayed()
        composeRule.onNodeWithText("22,500 KES").assertIsDisplayed()
        composeRule.onNodeWithText("Top 5 spending").performScrollTo().assertIsDisplayed()
        assertTrue("Unexpected OpenUI errors: ${errorReports.lastOrNull()}", errorReports.all { it.isEmpty() })

        composeRule.onNodeWithText("Refresh brief").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, refreshes)

        composeRule.onNodeWithText("Open transactions").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, openedTransactions)
        assertTrue("Unexpected OpenUI errors: ${errorReports.lastOrNull()}", errorReports.all { it.isEmpty() })
    }

    @Test
    fun `broken program reports errors`() {
        val errorReports = mutableListOf<List<OpenUIError>>()

        composeRule.setContent {
            PesaTrackTheme(darkTheme = false) {
                OpenUIView(
                    source = "root = InsightSummary(\"Broken\"",
                    isStreaming = false,
                    library = AppLibrary,
                    onError = { errorReports += it },
                )
            }
        }
        composeRule.waitUntil(5_000) { errorReports.any { it.isNotEmpty() } }

        assertTrue("Expected parse errors for a broken program", errorReports.last().isNotEmpty())
    }
}
