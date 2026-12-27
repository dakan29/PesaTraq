package ke.pesatrack.app

/**
 * Explicit intent actions used by launcher shortcuts, the home-screen widget and
 * share-to-PesaTraQ flows. Keeping them in one place avoids drift between the manifest,
 * shortcuts XML and the activity.
 */
object AppActions {
    const val IMPORT_SMS = "ke.pesatrack.app.action.IMPORT_SMS"
    const val ADD_EXPENSE = "ke.pesatrack.app.action.ADD_EXPENSE"
    const val OPEN_INSIGHTS = "ke.pesatrack.app.action.OPEN_INSIGHTS"
    const val OPEN_FREEDOM = "ke.pesatrack.app.action.OPEN_FREEDOM"
    const val SEND = "android.intent.action.SEND"
}

enum class AppLaunchKind {
    IMPORT_SMS,
    ADD_EXPENSE,
    OPEN_INSIGHTS,
    OPEN_FREEDOM,
    SHARE_TEXT
}

data class AppLaunchSpec(
    val kind: AppLaunchKind,
    val sharedText: String? = null
)

data class AppLaunchRequest(
    val id: Long,
    val kind: AppLaunchKind,
    val sharedText: String? = null
)

object AppLaunchParser {
    fun parse(action: String?, type: String?, sharedText: String?): AppLaunchSpec? = when (action) {
        AppActions.IMPORT_SMS -> AppLaunchSpec(AppLaunchKind.IMPORT_SMS)
        AppActions.ADD_EXPENSE -> AppLaunchSpec(AppLaunchKind.ADD_EXPENSE)
        AppActions.OPEN_INSIGHTS -> AppLaunchSpec(AppLaunchKind.OPEN_INSIGHTS)
        AppActions.OPEN_FREEDOM -> AppLaunchSpec(AppLaunchKind.OPEN_FREEDOM)
        AppActions.SEND -> if (type?.startsWith("text/", ignoreCase = true) == true) {
            AppLaunchSpec(AppLaunchKind.SHARE_TEXT, sharedText.orEmpty())
        } else {
            null
        }
        else -> null
    }
}
