package ke.pesatrack.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLaunchParserTest {
    @Test
    fun parsesEachShortcutAction() {
        assertEquals(
            AppLaunchSpec(AppLaunchKind.IMPORT_SMS),
            AppLaunchParser.parse(AppActions.IMPORT_SMS, null, null)
        )
        assertEquals(
            AppLaunchSpec(AppLaunchKind.ADD_EXPENSE),
            AppLaunchParser.parse(AppActions.ADD_EXPENSE, null, null)
        )
        assertEquals(
            AppLaunchSpec(AppLaunchKind.OPEN_INSIGHTS),
            AppLaunchParser.parse(AppActions.OPEN_INSIGHTS, null, null)
        )
        assertEquals(
            AppLaunchSpec(AppLaunchKind.OPEN_FREEDOM),
            AppLaunchParser.parse(AppActions.OPEN_FREEDOM, null, null)
        )
    }

    @Test
    fun parsesSharedPlainTextAndHandlesMissingExtra() {
        assertEquals(
            AppLaunchSpec(AppLaunchKind.SHARE_TEXT, "Paid Ksh 250 to NAIVAS"),
            AppLaunchParser.parse(AppActions.SEND, "text/plain", "Paid Ksh 250 to NAIVAS")
        )
        assertEquals(
            AppLaunchSpec(AppLaunchKind.SHARE_TEXT, ""),
            AppLaunchParser.parse(AppActions.SEND, "text/plain", null)
        )
        assertEquals(
            AppLaunchSpec(AppLaunchKind.SHARE_TEXT, "hello"),
            AppLaunchParser.parse(AppActions.SEND, "TEXT/HTML", "hello")
        )
    }

    @Test
    fun ignoresUnrelatedActionsAndNonTextShares() {
        assertNull(AppLaunchParser.parse("android.intent.action.MAIN", null, null))
        assertNull(AppLaunchParser.parse(AppActions.SEND, "image/png", "ignored"))
        assertNull(AppLaunchParser.parse(null, "text/plain", "ignored"))
    }
}
