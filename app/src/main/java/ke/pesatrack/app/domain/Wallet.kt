package ke.pesatrack.app.domain

/**
 * A money wallet that a transaction moved through. Most transactions come from M-PESA,
 * but the same app also receives Airtel Money alerts, PesaLink notices sent by banks, and
 * Equitel messages. Anything that is not a wallet alert (utility bills, card purchases,
 * loan apps) falls into [OTHER] so wallet totals stay meaningful.
 */
enum class Wallet {
    MPESA,
    AIRTEL_MONEY,
    PESALINK,
    EQUITEL,
    BANK,
    OTHER
}

fun walletOf(
    sender: String,
    source: TxSource,
    counterparty: String,
    body: String
): Wallet {
    val compactSender = sender.compactForWalletMatching()
    val compactCounterparty = counterparty.compactForWalletMatching()
    val compactBody = body.compactForWalletMatching()
    return when {
        source == TxSource.MPESA -> Wallet.MPESA
        source == TxSource.AIRTEL -> Wallet.AIRTEL_MONEY
        compactSender.contains("EQUITEL") -> Wallet.EQUITEL
        compactSender.contains("PESALINK") ||
            compactCounterparty.contains("PESALINK") ||
            compactBody.contains("PESALINK") -> Wallet.PESALINK
        compactSender.contains("AIRTEL") -> Wallet.AIRTEL_MONEY
        compactSender.contains("MPESA") -> Wallet.MPESA
        BANK_SENDER_KEYS.any(compactSender::contains) -> Wallet.BANK
        else -> Wallet.OTHER
    }
}

private val NON_ALPHANUMERIC = Regex("[^A-Z0-9]")

private fun String.compactForWalletMatching(): String =
    uppercase().replace(NON_ALPHANUMERIC, "")

/**
 * Senders that belong to a bank. Guards against labelling utility or telecom senders as
 * banks, because the parser treats unknown senders as bank alerts.
 */
private val BANK_SENDER_KEYS = listOf(
    "KCB", "EQUITY", "EQTY", "COOP", "ABSA", "STANBIC", "NCBA", "DTB", "FAMILY",
    "IANDM", "STANCHART", "STANDARDCHARTERED", "HFGROUP", "SIDIAN", "FAULU",
    "BARCLAYS", "BANK"
)
