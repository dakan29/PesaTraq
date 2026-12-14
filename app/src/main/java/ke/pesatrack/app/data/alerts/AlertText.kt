package ke.pesatrack.app.data.alerts

import android.content.Context
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import ke.pesatrack.app.R
import ke.pesatrack.app.domain.alerts.AlertAction
import ke.pesatrack.app.domain.alerts.AlertType
import ke.pesatrack.app.domain.alerts.MoneyAlert

object AlertText {
    private val currency: ThreadLocal<NumberFormat> = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat =
            NumberFormat.getCurrencyInstance(Locale("en", "KE"))
    }

    fun money(cents: Long): String =
        currency.get()!!.format(BigDecimal.valueOf(cents, 2))

    fun title(context: Context, alert: MoneyAlert, categoryName: String? = null): String {
        val name = categoryName ?: alert.categoryName.orEmpty()
        return when (alert.type) {
            AlertType.CATEGORY_BUDGET -> context.getString(R.string.alert_title_category_budget, name)
            AlertType.CATEGORY_PACE -> context.getString(R.string.alert_title_category_pace, name)
            AlertType.CATEGORY_GROWTH -> context.getString(R.string.alert_title_category_growth, name)
            AlertType.NEEDS_BUDGET -> context.getString(R.string.alert_title_needs)
            AlertType.WANTS_BUDGET -> context.getString(R.string.alert_title_wants)
            AlertType.SAVINGS_SHORT -> context.getString(R.string.alert_title_savings)
            AlertType.INCOME_PACE -> context.getString(R.string.alert_title_income_pace)
            AlertType.INCOME_EXCEEDED -> context.getString(R.string.alert_title_income_exceeded)
            AlertType.FIXED_COSTS_HIGH -> context.getString(R.string.alert_title_fixed)
            AlertType.DEBT_PAYMENTS_HIGH -> context.getString(R.string.alert_title_debt)
            AlertType.INCOME_DROP -> context.getString(R.string.alert_title_income_drop)
        }
    }

    fun message(context: Context, alert: MoneyAlert): String = when (alert.type) {
        AlertType.CATEGORY_BUDGET, AlertType.NEEDS_BUDGET, AlertType.WANTS_BUDGET ->
            context.getString(
                R.string.alert_msg_split,
                money(alert.currentCents),
                money(alert.limitCents)
            )
        AlertType.CATEGORY_PACE ->
            context.getString(
                R.string.alert_msg_pace,
                money(alert.currentCents),
                money(alert.limitCents)
            )
        AlertType.CATEGORY_GROWTH -> {
            val percent = if (alert.limitCents > 0) {
                ((alert.currentCents.toDouble() / alert.limitCents - 1.0) * 100.0).toInt()
            } else 0
            context.getString(R.string.alert_msg_growth, percent)
        }
        AlertType.SAVINGS_SHORT ->
            context.getString(
                R.string.alert_msg_savings,
                money(alert.currentCents),
                money(alert.limitCents)
            )
        AlertType.INCOME_PACE ->
            context.getString(
                R.string.alert_msg_income_pace,
                money(alert.currentCents),
                money(alert.limitCents)
            )
        AlertType.INCOME_EXCEEDED ->
            context.getString(
                R.string.alert_msg_income_exceeded,
                money(alert.currentCents),
                money(alert.limitCents)
            )
        AlertType.FIXED_COSTS_HIGH ->
            context.getString(
                R.string.alert_msg_fixed,
                money(alert.currentCents),
                money(alert.limitCents)
            )
        AlertType.DEBT_PAYMENTS_HIGH ->
            context.getString(
                R.string.alert_msg_debt,
                money(alert.currentCents),
                money(alert.limitCents)
            )
        AlertType.INCOME_DROP ->
            context.getString(
                R.string.alert_msg_income_drop,
                money(alert.currentCents),
                money(alert.limitCents)
            )
    }

    fun action(context: Context, alert: MoneyAlert): String = when (alert.action) {
        AlertAction.CUT_DAILY -> if (alert.dailyCutCents > 0) {
            context.getString(R.string.alert_action_cut, money(alert.dailyCutCents))
        } else context.getString(R.string.alert_action_reduce)
        AlertAction.REVIEW_BUDGET -> context.getString(R.string.alert_action_review)
        AlertAction.REDUCE_SPEND -> context.getString(R.string.alert_action_reduce)
        AlertAction.PAY_DEBT -> context.getString(R.string.alert_action_debt)
        AlertAction.REVIEW_FIXED -> context.getString(R.string.alert_action_fixed)
    }
}
