package ke.pesatrack.app.data.parser

import ke.pesatrack.app.data.db.ParserTemplateEntity
import ke.pesatrack.app.domain.TxType

object BuiltInParserTemplates {
    private val banks = listOf(
        "KCB" to "KCB|KCBMPESA",
        "Equity" to "EQUITYBANK|EQUITY",
        "Co-op" to "COOPBANK|CO-OP BANK",
        "Absa" to "ABSA|ABSABANK",
        "Stanbic" to "STANBIC",
        "NCBA" to "NCBA",
        "DTB" to "DTB",
        "I&M" to "IANDMBANK|IANDM|I&M(?:\\s*BANK)?|I\\s*&\\s*M(?:\\s*BANK)?"
    )

    val all: List<ParserTemplateEntity> = banks.flatMap { (name, sender) ->
        listOf(
            template(name, sender, TxType.BANK_CREDIT, "credited"),
            template(name, sender, TxType.BANK_DEBIT, "debited")
        )
    }

    private fun template(
        bank: String,
        sender: String,
        type: TxType,
        direction: String
    ) = ParserTemplateEntity(
        name = "$bank ${if (type == TxType.BANK_CREDIT) "credit" else "debit"}",
        senderPattern = "(?i).*(?:$sender).*",
        bodyRegex = """(?is).*?(?:account|acc)\s+[A-Z0-9*]+\s+$direction with\s+(?:KES|Kshs?)\.?\s*([\d,]+(?:\.\d{1,2})?).*?\bon\s+(\d{1,2}/\d{1,2}/\d{4})(?:\.\s*Ref(?:erence)?\s+([^.\r\n]+))?(?:\.\s*Bal(?:ance)?\s+(?:KES|Kshs?)\.?\s*([\d,]+(?:\.\d{1,2})?))?""",
        type = type,
        amountGroup = 1,
        feeGroup = null,
        balanceGroup = 4,
        counterpartyGroup = 3,
        referenceGroup = 3,
        codeGroup = null,
        dateGroup = 2,
        dateFormat = "d/M/yyyy",
        enabled = true,
        builtIn = true
    )
}
