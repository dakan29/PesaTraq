package ke.pesatrack.app.domain

/**
 * How an income line counts towards planning. Loan inflows and transfers between the
 * user's own accounts are recorded but never treated as earned income.
 */
enum class IncomeCategory {
    SALARY,
    ALLOWANCE,
    BONUS,
    BUSINESS_REVENUE,
    BUSINESS_PROFIT,
    RENTAL,
    INTEREST,
    DIVIDEND,
    GIFT,
    LOAN_INFLOW,
    OWN_TRANSFER,
    OTHER;

    val countsAsIncome: Boolean
        get() = this != LOAN_INFLOW && this != OWN_TRANSFER

    /** One-off payments should not inflate the recurring average. */
    val isOneOff: Boolean
        get() = this == BONUS || this == GIFT
}
