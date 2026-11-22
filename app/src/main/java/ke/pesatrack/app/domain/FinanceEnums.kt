package ke.pesatrack.app.domain

enum class TxSource {
    MPESA, AIRTEL, BANK, LOAN_APP, OTHER
}

enum class TxType {
    RECEIVED, SENT, PAYBILL, TILL, AIRTIME, WITHDRAWAL, DEPOSIT,
    FULIZA_DRAW, FULIZA_REPAY, LOAN_DRAW, LOAN_REPAY, BANK_CREDIT,
    BANK_DEBIT, REVERSAL, UNKNOWN
}

enum class CategoryKind {
    INCOME, EXPENSE, TRANSFER
}

enum class MatchType {
    CONTAINS, EXACT
}

enum class RuleOrigin {
    DEFAULT, LEARNED
}
