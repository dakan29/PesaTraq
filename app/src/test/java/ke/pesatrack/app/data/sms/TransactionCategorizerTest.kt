package ke.pesatrack.app.data.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ke.pesatrack.app.data.db.MerchantRuleEntity
import ke.pesatrack.app.domain.MatchType
import ke.pesatrack.app.domain.RuleOrigin

class TransactionCategorizerTest {
    @Test
    fun matchesMerchantWithoutPunctuationOrCaseSensitivity() {
        val rules = listOf(rule("JAVA HOUSE", 2))

        assertEquals(2L, matchingCategory("Java-House Westlands", rules))
    }

    @Test
    fun exactRuleDoesNotMatchLongerMerchantName() {
        val rules = listOf(rule("SHELL", 4, MatchType.EXACT))

        assertNull(matchingCategory("Shell Westlands", rules))
    }

    @Test
    fun firstHighestPriorityRuleWins() {
        val rules = listOf(rule("JAVA HOUSE", 2), rule("JAVA", 13))

        assertEquals(2L, matchingCategory("Java House", rules))
    }

    private fun rule(pattern: String, categoryId: Long, matchType: MatchType = MatchType.CONTAINS) =
        MerchantRuleEntity(
            pattern = pattern,
            matchType = matchType,
            categoryId = categoryId,
            origin = RuleOrigin.DEFAULT,
            priority = 0
        )
}
