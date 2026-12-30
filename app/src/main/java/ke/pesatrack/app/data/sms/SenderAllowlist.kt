package ke.pesatrack.app.data.sms

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.senderAllowlistStore by preferencesDataStore(name = "sender_allowlist")

class SenderAllowlist @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun senders(): Set<String> =
        context.senderAllowlistStore.data.map { preferences ->
            ((preferences[SENDERS_KEY] ?: defaultFinancialSenders()) + REQUIRED_SENDERS)
                .mapNotNull(::normalize)
                .toSet()
        }.first()

    suspend fun isAllowed(address: String?): Boolean {
        val normalized = normalizeSender(address) ?: return false
        val compactAddress = normalized.compactForMatching()
        return expandKnownSenderAliases(senders()).any { allowed ->
            val compactAllowed = allowed.compactForMatching()
            compactAllowed == compactAddress ||
                (compactAllowed.length >= PREFIX_MATCH_MIN_LENGTH &&
                    compactAddress.startsWith(compactAllowed))
        }
    }

    suspend fun add(address: String) {
        val normalized = normalize(address) ?: error("Sender address cannot be blank")
        context.senderAllowlistStore.edit { preferences ->
            preferences[SENDERS_KEY] = currentSenders(preferences).apply { add(normalized) }
        }
    }

    suspend fun remove(address: String) {
        val normalized = normalize(address) ?: return
        context.senderAllowlistStore.edit { preferences ->
            val updated = currentSenders(preferences).apply { remove(normalized) }
            require(updated.isNotEmpty()) { "At least one financial sender must remain allowed" }
            preferences[SENDERS_KEY] = updated
        }
    }

    suspend fun replace(addresses: Set<String>) {
        val normalized = addresses.mapNotNull(::normalize).toSet()
        require(normalized.isNotEmpty()) { "At least one financial sender must remain allowed" }
        context.senderAllowlistStore.edit { preferences ->
            preferences[SENDERS_KEY] = normalized
        }
    }

    private fun currentSenders(preferences: androidx.datastore.preferences.core.Preferences): MutableSet<String> =
        ((preferences[SENDERS_KEY] ?: defaultFinancialSenders()) + REQUIRED_SENDERS)
            .mapNotNull(::normalize)
            .toMutableSet()

    private companion object {
        val SENDERS_KEY = stringSetPreferencesKey("senders")
        const val PREFIX_MATCH_MIN_LENGTH = 4
    }
}

/**
 * Senders that must always be read so utility and telecom alerts are not silently
 * dropped. They are merged with any previously stored allowlist, which keeps existing
 * installs working without asking the user to re-add them.
 */
internal val REQUIRED_SENDERS = setOf(
    "KENYA POWER", "KPLC", "SAFARICOM", "PESA LINK", "PESALINK", "EQUITEL", "LOOP"
)

private val BASE_DEFAULT_SENDERS = setOf(
    "MPESA", "M-PESA", "AIRTELMONEY", "AIRTEL MONEY", "KCB", "KCBMPESA",
    "EQUITYBANK", "EQUITY", "EQTY", "COOPBANK", "CO-OP BANK", "ABSA", "ABSABANK",
    "STANBIC", "NCBA", "DTB", "FAMILYBANK", "I&M", "STANCHART", "TALA",
    "BRANCH", "FULIZA", "MSHWARI", "M-SHWARI", "HF GROUP", "SIDIAN", "FAULU",
    "ZENKA", "OKASH", "OPESA", "FINSA", "KASH", "PEZESHA", "LOOP",
    "PESALINK", "PESA LINK"
)

internal fun defaultFinancialSenders(): Set<String> = BASE_DEFAULT_SENDERS + REQUIRED_SENDERS

internal fun String.compactForMatching(): String =
    uppercase().replace(Regex("[^A-Z0-9]"), "")

internal fun expandKnownSenderAliases(senders: Set<String>): Set<String> {
    val normalizedSenders = senders.mapNotNull(::normalizeSender).toSet()
    val expandedSenders = normalizedSenders.toMutableSet()
    BANK_SENDER_ALIASES.forEach { aliases ->
        if (aliases.any(normalizedSenders::contains)) {
            expandedSenders += aliases
        }
    }
    return expandedSenders
}

private val BANK_SENDER_ALIASES = listOf(
    setOf("EQUITY", "EQUITYBANK", "EQUITY BANK", "EQUITYBK", "EQTY", "EQUITY BANK KENYA"),
    setOf("KCB", "KCBMPESA", "KCB BANK", "KCB M-PESA"),
    setOf("COOPBANK", "CO-OP BANK", "COOPERATIVE BANK", "CO-OPERATIVE BANK"),
    setOf("ABSA", "ABSABANK", "ABSA BANK"),
    setOf("STANBIC", "STANBIC BANK"),
    setOf("NCBA", "NCBA BANK"),
    setOf("DTB", "DTB BANK", "DIAMOND TRUST"),
    setOf("FAMILYBANK", "FAMILY BANK"),
    setOf("I&M", "I&M BANK", "IANDM", "IANDM BANK", "IANDMBANK"),
    setOf("STANCHART", "STANDARD CHARTERED", "STANCHART BANK"),
    setOf("PESALINK", "PESA LINK", "PESA LINK KENYA")
)

internal fun normalizeSender(address: String?): String? =
    address?.trim()?.replace(Regex("\\s+"), " ")?.uppercase()
        ?.takeIf(String::isNotEmpty)

private fun normalize(address: String): String? = normalizeSender(address)
