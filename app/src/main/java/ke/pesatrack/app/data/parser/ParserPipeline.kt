package ke.pesatrack.app.data.parser

class ParserPipeline(
    private val mpesaParser: MessageParser = MpesaParser(),
    private val airtelParser: MessageParser = AirtelParser(),
    private val bankTemplateParser: MessageParser = BankTemplateParser(),
    private val genericParser: MessageParser = GenericParser()
) {
    fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        ignoredReason(body)?.let { return ParseResult.Ignored(it) }
        val parsers = listOf(mpesaParser, airtelParser, bankTemplateParser, genericParser)
        val failures = mutableListOf<String>()
        parsers.forEach { parser ->
            when (val result = parser.parse(sender, body, receivedAt)) {
                is ParseResult.Success -> return result
                is ParseResult.Ignored -> return result
                is ParseResult.Failed -> failures += result.reason
            }
        }
        return ParseResult.Failed(failures.lastOrNull() ?: "Message could not be parsed")
    }

    private fun ignoredReason(body: String): String? = when {
        otpRegex.containsMatchIn(body) -> "One-time password or verification message"
        promotionRegex.containsMatchIn(body) -> "Promotional message"
        balanceOnlyRegex.containsMatchIn(body) -> "Balance-only enquiry"
        else -> null
    }

    private companion object {
        val otpRegex = Regex(
            """\b(?:OTP|one[- ]time password|verification code)\b""",
            RegexOption.IGNORE_CASE
        )
        val promotionRegex = Regex(
            """\b(?:special offer|limited time offer|buy now|subscribe now|win a prize|discount)\b""",
            RegexOption.IGNORE_CASE
        )
        val balanceOnlyRegex = Regex(
            """\b(?:your balance is|balance enquiry|available balance is)\b""",
            RegexOption.IGNORE_CASE
        )
    }
}
