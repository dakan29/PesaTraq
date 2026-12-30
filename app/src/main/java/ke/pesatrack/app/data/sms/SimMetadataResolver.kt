package ke.pesatrack.app.data.sms

import android.content.Context
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.simLabelStore by preferencesDataStore(name = "sim_labels")

data class SimMetadata(
    val slotIndex: Int?,
    val label: String?
)

/**
 * Maps Android subscription ids to a zero-based SIM slot and a friendly label. All platform
 * calls are best-effort because some devices and SIM states expose only partial data.
 */
object SimMetadataResolver {
    fun resolve(context: Context, subscriptionId: Int?): SimMetadata {
        val slot = subscriptionId?.let { id ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    SubscriptionManager.getSlotIndex(id)
                } else {
                    @Suppress("DEPRECATION")
                    SubscriptionManager.getSlotIndex(id)
                }
            }.getOrNull()?.takeIf { it >= 0 }
        }
        val carrier = subscriptionId?.let { id ->
            runCatching {
                val manager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
                    as? SubscriptionManager
                manager?.getActiveSubscriptionInfo(id)?.carrierName?.toString()
                    ?.trim()?.takeIf(String::isNotEmpty)
            }.getOrNull()
        }
        val fallbackSlot = slot ?: runCatching {
            val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            @Suppress("DEPRECATION")
            telephony?.phoneCount?.takeIf { it > 0 }?.let { count ->
                if (count == 1) 0 else null
            }
        }.getOrNull()
        val label = carrier ?: fallbackSlot?.let { "SIM ${it + 1}" }
        return SimMetadata(slotIndex = fallbackSlot, label = label)
    }

    fun resolveLabel(slotIndex: Int?, subscriptionId: Int?): String? {
        if (slotIndex != null) return "SIM ${slotIndex + 1}"
        if (subscriptionId != null) return "SIM ${subscriptionId + 1}"
        return null
    }
}

/** User-editable names for SIM slots, e.g. "Personal" and "Work". */
class SimLabelStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun labels(): Map<Int, String> = context.simLabelStore.data.first().let { preferences ->
        preferences.asMap().mapNotNull { (key, value) ->
            val slot = key.name.removePrefix("slot_").toIntOrNull() ?: return@mapNotNull null
            val label = value.toString().trim()
            if (slot >= 0 && label.isNotEmpty()) slot to label else null
        }.toMap()
    }

    suspend fun setLabel(slotIndex: Int, label: String) {
        context.simLabelStore.edit { preferences ->
            val trimmed = label.trim()
            if (trimmed.isEmpty()) {
                preferences.remove(stringPreferencesKey("slot_$slotIndex"))
            } else {
                preferences[stringPreferencesKey("slot_$slotIndex")] = trimmed
            }
        }
    }

    suspend fun labelFor(slotIndex: Int?): String? =
        slotIndex?.let { labels()[it] }
}
