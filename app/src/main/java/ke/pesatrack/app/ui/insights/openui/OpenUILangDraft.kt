package ke.pesatrack.app.ui.insights.openui

/** Builds deterministic OpenUI Lang statements and quoted string literals. */
internal class OpenUILangDraft {
    private val statements = mutableListOf<String>()
    private var sequence = 0

    fun name(prefix: String): String {
        sequence += 1
        return "$prefix$sequence"
    }

    fun line(statement: String) {
        statements += statement
    }

    fun string(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch < ' ') append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
        append('"')
    }

    fun render(rootStatement: String): String = buildString {
        appendLine(rootStatement)
        statements.forEach { appendLine(it) }
    }.trimEnd()
}
