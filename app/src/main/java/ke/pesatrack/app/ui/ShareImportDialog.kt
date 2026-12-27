package ke.pesatrack.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import ke.pesatrack.app.R
import ke.pesatrack.app.data.share.SharedImportPreview
import ke.pesatrack.app.data.share.SharedImportRejection
import ke.pesatrack.app.data.share.SharedTransactionDraft
import ke.pesatrack.app.domain.TxType

sealed interface SharedImportUiState {
    data object Loading : SharedImportUiState
    data class Confirm(val draft: SharedTransactionDraft) : SharedImportUiState
    data class Message(
        @StringRes val titleRes: Int,
        @StringRes val messageRes: Int
    ) : SharedImportUiState
}

internal fun SharedImportPreview.toUiState(): SharedImportUiState = when (this) {
    is SharedImportPreview.Ready -> SharedImportUiState.Confirm(draft)
    is SharedImportPreview.Rejected -> when (reason) {
        SharedImportRejection.Empty -> SharedImportUiState.Message(
            R.string.shared_import_failed_title,
            R.string.shared_import_no_text
        )
        SharedImportRejection.TooLong -> SharedImportUiState.Message(
            R.string.shared_import_failed_title,
            R.string.shared_import_too_long
        )
        SharedImportRejection.Ignored -> SharedImportUiState.Message(
            R.string.shared_import_failed_title,
            R.string.shared_import_ignored_message
        )
        SharedImportRejection.Unreadable -> SharedImportUiState.Message(
            R.string.shared_import_failed_title,
            R.string.shared_import_failed_message
        )
        SharedImportRejection.Duplicate -> SharedImportUiState.Message(
            R.string.shared_import_duplicate_title,
            R.string.shared_import_duplicate
        )
    }
}

@Composable
internal fun SharedImportDialog(
    state: SharedImportUiState,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    when (state) {
        SharedImportUiState.Loading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.shared_import_title)) },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            },
            confirmButton = {}
        )
        is SharedImportUiState.Confirm -> {
            val draft = state.draft
            val category = if (isSwahili()) {
                draft.categoryNameSw.ifBlank { draft.categoryName }
            } else {
                draft.categoryName.ifBlank { draft.categoryNameSw }
            }.ifBlank { stringResource(R.string.uncategorized) }
            AlertDialog(
                onDismissRequest = { if (!saving) onDismiss() },
                title = { Text(stringResource(R.string.shared_import_title)) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 440.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(stringResource(R.string.shared_import_description))
                        DetailRow(
                            label = stringResource(R.string.shared_import_amount),
                            value = formatMoney(
                                draft.parsed.amountCents,
                                draft.parsed.currency
                            )
                        )
                        if (draft.parsed.feeCents > 0L) {
                            DetailRow(
                                label = stringResource(R.string.shared_import_fee),
                                value = formatMoney(draft.parsed.feeCents, draft.parsed.currency)
                            )
                        }
                        DetailRow(
                            label = stringResource(R.string.shared_import_type),
                            value = stringResource(draft.parsed.type.labelRes())
                        )
                        DetailRow(
                            label = stringResource(R.string.shared_import_counterparty),
                            value = draft.parsed.counterparty
                        )
                        DetailRow(
                            label = stringResource(R.string.shared_import_date),
                            value = formatSharedDate(draft.parsed.timestamp)
                        )
                        DetailRow(
                            label = stringResource(R.string.shared_import_category),
                            value = category
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onSave, enabled = !saving) {
                        if (saving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(stringResource(R.string.shared_import_save))
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss, enabled = !saving) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        }
        is SharedImportUiState.Message -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(state.titleRes)) },
            text = { Text(stringResource(state.messageRes)) },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

internal fun formatSharedDate(timestamp: Long): String =
    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("Africa/Nairobi")
    }.format(Date(timestamp))

@StringRes
private fun TxType.labelRes(): Int = when (this) {
    TxType.RECEIVED -> R.string.tx_type_received
    TxType.SENT -> R.string.tx_type_sent
    TxType.PAYBILL -> R.string.tx_type_paybill
    TxType.TILL -> R.string.tx_type_till
    TxType.AIRTIME -> R.string.tx_type_airtime
    TxType.WITHDRAWAL -> R.string.tx_type_withdrawal
    TxType.DEPOSIT -> R.string.tx_type_deposit
    TxType.FULIZA_DRAW -> R.string.tx_type_fuliza_draw
    TxType.FULIZA_REPAY -> R.string.tx_type_fuliza_repay
    TxType.LOAN_DRAW -> R.string.tx_type_loan_draw
    TxType.LOAN_REPAY -> R.string.tx_type_loan_repay
    TxType.BANK_CREDIT -> R.string.tx_type_bank_credit
    TxType.BANK_DEBIT -> R.string.tx_type_bank_debit
    TxType.REVERSAL -> R.string.tx_type_reversal
    TxType.UNKNOWN -> R.string.tx_type_unknown
}
