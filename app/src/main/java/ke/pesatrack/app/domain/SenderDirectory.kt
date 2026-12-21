package ke.pesatrack.app.domain

enum class SenderGroup { MOBILE_MONEY, BANK, LENDER, OTHER }

data class SenderProfile(val displayName: String, val group: SenderGroup)

object SenderDirectory {
    private val known = mapOf(
        "MPESA" to SenderProfile("M-PESA", SenderGroup.MOBILE_MONEY),
        "AIRTEL" to SenderProfile("Airtel Money", SenderGroup.MOBILE_MONEY),
        "AIRTELMONEY" to SenderProfile("Airtel Money", SenderGroup.MOBILE_MONEY),
        "FULIZA" to SenderProfile("Fuliza", SenderGroup.MOBILE_MONEY),
        "MSHWARI" to SenderProfile("M-Shwari", SenderGroup.MOBILE_MONEY),
        "KCB" to SenderProfile("KCB", SenderGroup.BANK),
        "KCBMPESA" to SenderProfile("KCB M-PESA", SenderGroup.BANK),
        "EQUITY" to SenderProfile("Equity Bank", SenderGroup.BANK),
        "EQUITYBANK" to SenderProfile("Equity Bank", SenderGroup.BANK),
        "EQTY" to SenderProfile("Equity Bank", SenderGroup.BANK),
        "COOPBANK" to SenderProfile("Co-operative Bank", SenderGroup.BANK),
        "ABSA" to SenderProfile("Absa", SenderGroup.BANK),
        "ABSABANK" to SenderProfile("Absa", SenderGroup.BANK),
        "STANBIC" to SenderProfile("Stanbic Bank", SenderGroup.BANK),
        "NCBA" to SenderProfile("NCBA", SenderGroup.BANK),
        "DTB" to SenderProfile("DTB", SenderGroup.BANK),
        "FAMILYBANK" to SenderProfile("Family Bank", SenderGroup.BANK),
        "IM" to SenderProfile("I&M Bank", SenderGroup.BANK),
        "IANDM" to SenderProfile("I&M Bank", SenderGroup.BANK),
        "IANDMBANK" to SenderProfile("I&M Bank", SenderGroup.BANK),
        "STANCHART" to SenderProfile("Standard Chartered", SenderGroup.BANK),
        "HFGROUP" to SenderProfile("HF Group", SenderGroup.BANK),
        "SIDIAN" to SenderProfile("Sidian Bank", SenderGroup.BANK),
        "TALA" to SenderProfile("Tala", SenderGroup.LENDER),
        "BRANCH" to SenderProfile("Branch", SenderGroup.LENDER),
        "FAULU" to SenderProfile("Faulu", SenderGroup.LENDER),
        "ZENKA" to SenderProfile("Zenka", SenderGroup.LENDER),
        "OKASH" to SenderProfile("Okash", SenderGroup.LENDER),
        "OPESA" to SenderProfile("Opesa", SenderGroup.LENDER),
        "FINSA" to SenderProfile("Finsa", SenderGroup.LENDER),
        "KASH" to SenderProfile("Kash", SenderGroup.LENDER),
        "PEZESHA" to SenderProfile("Pezesha", SenderGroup.LENDER)
    )

    fun profile(raw: String): SenderProfile {
        val trimmed = raw.trim()
        return known[compact(trimmed)] ?: SenderProfile(friendly(trimmed), SenderGroup.OTHER)
    }

    fun compact(raw: String): String = raw.uppercase().replace(Regex("[^A-Z0-9]"), "")

    private fun friendly(raw: String): String =
        raw.split(Regex("\\s+"))
            .filter(String::isNotBlank)
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { character -> character.uppercase() }
            }
}
