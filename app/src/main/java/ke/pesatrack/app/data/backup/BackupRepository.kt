package ke.pesatrack.app.data.backup

import androidx.room.withTransaction
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.sms.BudgetNotifications
import ke.pesatrack.app.data.sms.SenderAllowlist

/** Shared snapshot/restore logic for manual backups and update safety snapshots. */
object BackupRepository {
    suspend fun load(
        database: AppDatabase,
        senderAllowlist: SenderAllowlist,
        budgetNotifications: BudgetNotifications
    ): BackupSnapshot {
        val goals = database.savingsGoalDao().all()
        val goalContributions = goals.flatMap { database.goalContributionDao().forGoal(it.id) }
        return BackupSnapshot(
            transactions = database.transactionDao().forBackup(),
            budgets = database.budgetDao().all(),
            goals = goals,
            goalContributions = goalContributions,
            recurring = database.recurringItemDao().active(),
            senderNames = senderAllowlist.senders().sorted(),
            budgetAlertsEnabled = budgetNotifications.isEnabled(),
            incomeEntries = database.incomeDao().all(),
            incomeDocuments = database.incomeDao().documents(),
            freedomProfile = database.freedomDao().profile(),
            debts = database.freedomDao().debts(),
            alertStates = database.alertStateDao().all(),
            categories = database.categoryDao().all(),
            merchantRules = database.merchantRuleDao().all(),
            parserTemplates = database.parserTemplateDao().all(),
            budgetItems = database.budgetItemDao().all(),
            payoutPlans = database.payoutPlanDao().all(),
            insightRules = database.insightKeywordRuleDao().all(),
            aiInsights = database.aiInsightDao().all()
        )
    }

    suspend fun restore(
        database: AppDatabase,
        snapshot: BackupSnapshot,
        senderAllowlist: SenderAllowlist? = null,
        budgetNotifications: BudgetNotifications? = null
    ): Int {
        val inserted = database.withTransaction {
            // Categories and saved options are restored first so transaction category ids
            // and custom user choices survive the restore as well as future app updates.
            snapshot.categories.forEach { database.categoryDao().save(it) }
            snapshot.merchantRules.forEach { database.merchantRuleDao().save(it) }
            snapshot.parserTemplates.forEach { database.parserTemplateDao().save(it) }
            snapshot.budgetItems.forEach { database.budgetItemDao().save(it) }
            snapshot.payoutPlans.forEach { database.payoutPlanDao().save(it) }
            snapshot.insightRules.forEach { database.insightKeywordRuleDao().save(it) }
            snapshot.aiInsights.forEach { database.aiInsightDao().save(it) }
            val transactionCount = snapshot.transactions.chunked(500).sumOf { batch ->
                database.transactionDao().insertAll(batch).count { it >= 0 }
            }
            snapshot.budgets.forEach { database.budgetDao().save(it) }
            snapshot.goals.forEach { database.savingsGoalDao().save(it) }
            snapshot.goalContributions.forEach { database.goalContributionDao().insert(it) }
            snapshot.recurring.forEach { database.recurringItemDao().save(it) }
            snapshot.incomeDocuments.forEach { database.incomeDao().restoreDocument(it) }
            snapshot.incomeEntries.chunked(500).forEach { batch ->
                database.incomeDao().restoreAll(batch)
            }
            snapshot.freedomProfile?.let { database.freedomDao().saveProfile(it) }
            snapshot.debts.forEach { database.freedomDao().saveDebt(it) }
            snapshot.alertStates.forEach { database.alertStateDao().save(it) }
            transactionCount
        }
        if (senderAllowlist != null && snapshot.senderNames.isNotEmpty()) {
            senderAllowlist.replace(snapshot.senderNames.toSet())
        }
        if (budgetNotifications != null) {
            budgetNotifications.setEnabled(snapshot.budgetAlertsEnabled)
        }
        return inserted
    }

    suspend fun counts(database: AppDatabase): Map<String, Int> = mapOf(
        "transactions" to database.transactionDao().countAll(),
        "categories" to database.categoryDao().all().size,
        "budgets" to database.budgetDao().all().size,
        "debts" to database.freedomDao().debts().size,
        "incomes" to database.incomeDao().all().size
    )
}
