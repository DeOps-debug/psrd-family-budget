package ru.psrd.familybudget.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object FinanceBackup {
    private const val FORMAT = "PSRD_FAMILY_BACKUP"
    private const val VERSION = 4

    suspend fun export(context: Context, uri: Uri, database: PsrdDatabase) = withContext(Dispatchers.IO) {
        val root = database.withTransaction {
            val entries = database.financeEntryDao().allForBackup()
            val refs = database.referenceDao()
            JSONObject()
                .put("format", FORMAT)
                .put("version", VERSION)
                .put("createdAt", System.currentTimeMillis())
                .put("entries", JSONArray().apply { entries.forEach { put(it.toJson()) } })
                .put("categories", JSONArray().apply { refs.allCategories().forEach { put(it.toJson()) } })
                .put("accounts", JSONArray().apply { refs.allAccounts().forEach { put(it.toJson()) } })
                .put("debts", JSONArray().apply { refs.allDebts().forEach { put(it.toJson()) } })
                .put("goals", JSONArray().apply { refs.allGoals().forEach { put(it.toJson()) } })
                .put("plans", JSONArray().apply { refs.allPlans().forEach { put(it.toJson()) } })
                .put("budgets", JSONArray().apply { refs.allBudgets().forEach { put(it.toJson()) } })
                .put("recurringRules", JSONArray().apply { refs.allRecurringRules().forEach { put(it.toJson()) } })
        }

        val output = context.contentResolver.openOutputStream(uri) ?: error("Не удалось открыть файл для записи")
        output.bufferedWriter(Charsets.UTF_8).use { it.write(root.toString(2)) }
    }

    suspend fun restore(context: Context, uri: Uri, database: PsrdDatabase) = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: error("Не удалось открыть файл резервной копии")
        val root = input.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        require(root.getString("format") == FORMAT) { "Это не файл резервной копии ПСРД" }
        val backupVersion = root.getInt("version")
        require(backupVersion in 3..VERSION) { "Версия резервной копии не поддерживается" }

        val entries = root.getJSONArray("entries").items { FinanceEntry(
            id = it.getString("id"), title = it.getString("title"), amountMinor = it.getLong("amountMinor"),
            kind = it.getString("kind"), occurredAt = it.getLong("occurredAt"), updatedAt = it.getLong("updatedAt"),
            deleted = it.getBoolean("deleted"), categoryId = it.nullableString("categoryId"),
            accountId = it.nullableString("accountId"), note = it.optString("note", "")
        ) }
        val categories = root.getJSONArray("categories").items { FinanceCategory(
            it.getString("id"), it.getString("name"), it.getString("kind"), it.getLong("color"), it.getLong("createdAt")
        ) }
        val accounts = root.getJSONArray("accounts").items { FinanceAccount(
            it.getString("id"), it.getString("name"), it.getLong("openingBalanceMinor"), it.getLong("createdAt")
        ) }
        val debts = root.getJSONArray("debts").items { FinanceDebt(
            it.getString("id"), it.getString("name"), it.optString("creditor", ""),
            it.getLong("initialAmountMinor"), it.getLong("remainingAmountMinor"),
            if (it.isNull("paymentDay")) null else it.getInt("paymentDay"),
            it.optString("note", ""), it.getLong("updatedAt")
        ) }
        val goals = root.getJSONArray("goals").items { FinanceGoal(
            it.getString("id"), it.getString("name"), it.getLong("targetAmountMinor"),
            it.getLong("savedAmountMinor"), if (it.isNull("targetDate")) null else it.getLong("targetDate"),
            it.getLong("updatedAt")
        ) }
        val plans = root.getJSONArray("plans").items { PlannedPayment(
            it.getString("id"), it.getString("title"), it.getLong("amountMinor"), it.getString("kind"),
            it.getLong("dueAt"), it.optString("note", ""), it.getBoolean("paid"), it.getLong("updatedAt")
        ) }

        val budgets = (root.optJSONArray("budgets") ?: JSONArray()).items { BudgetLimit(
            it.getString("id"), it.getString("name"), it.nullableString("categoryId"),
            it.getLong("amountMinor"), it.getString("period"), it.getLong("createdAt")
        ) }
        val recurringRules = (root.optJSONArray("recurringRules") ?: JSONArray()).items { RecurringRule(
            it.getString("id"), it.getString("title"), it.getLong("amountMinor"), it.getString("kind"),
            it.getString("interval"), it.getInt("intervalCount"), it.getLong("nextRunAt"),
            it.nullableString("categoryId"), it.nullableString("accountId"), it.optString("note", ""),
            it.getBoolean("active"), it.getLong("updatedAt")
        ) }

        require(budgets.all { it.amountMinor > 0 && it.period in listOf("MONTH", "WEEK") }) { "Некорректные лимиты бюджета" }
        require(recurringRules.all { it.amountMinor > 0 && it.kind in listOf("INCOME", "EXPENSE") && it.interval in listOf("DAY", "WEEK", "MONTH", "YEAR") && it.intervalCount in 1..365 }) { "Некорректные повторяющиеся операции" }
        require(entries.all { it.amountMinor >= 0 && (it.kind == "INCOME" || it.kind == "EXPENSE") }) { "В резервной копии есть некорректные операции" }
        require(debts.all { it.initialAmountMinor >= 0 && it.remainingAmountMinor >= 0 }) { "Некорректные данные долгов" }
        require(goals.all { it.targetAmountMinor > 0 && it.savedAmountMinor >= 0 }) { "Некорректные данные целей" }
        require(plans.all { it.amountMinor > 0 && (it.kind == "INCOME" || it.kind == "EXPENSE") }) { "Некорректные данные плана" }

        database.withTransaction {
            val entryDao = database.financeEntryDao()
            val dao = database.referenceDao()
            entryDao.clearForRestore()
            dao.clearCategories(); dao.clearAccounts(); dao.clearDebts(); dao.clearGoals(); dao.clearPlans(); dao.clearBudgets(); dao.clearRecurringRules()
            if (entries.isNotEmpty()) entryDao.insertAll(entries)
            if (categories.isNotEmpty()) dao.insertCategories(categories)
            if (accounts.isNotEmpty()) dao.insertAccounts(accounts)
            if (debts.isNotEmpty()) dao.insertDebts(debts)
            if (goals.isNotEmpty()) dao.insertGoals(goals)
            if (plans.isNotEmpty()) dao.insertPlans(plans)
            if (budgets.isNotEmpty()) dao.insertBudgets(budgets)
            if (recurringRules.isNotEmpty()) dao.insertRecurringRules(recurringRules)
        }
    }

    private fun FinanceEntry.toJson() = JSONObject()
        .put("id", id).put("title", title).put("amountMinor", amountMinor).put("kind", kind)
        .put("occurredAt", occurredAt).put("updatedAt", updatedAt).put("deleted", deleted)
        .put("categoryId", categoryId ?: JSONObject.NULL).put("accountId", accountId ?: JSONObject.NULL).put("note", note)

    private fun FinanceCategory.toJson() = JSONObject()
        .put("id", id).put("name", name).put("kind", kind).put("color", color).put("createdAt", createdAt)

    private fun FinanceAccount.toJson() = JSONObject()
        .put("id", id).put("name", name).put("openingBalanceMinor", openingBalanceMinor).put("createdAt", createdAt)

    private fun FinanceDebt.toJson() = JSONObject()
        .put("id", id).put("name", name).put("creditor", creditor).put("initialAmountMinor", initialAmountMinor)
        .put("remainingAmountMinor", remainingAmountMinor).put("paymentDay", paymentDay ?: JSONObject.NULL)
        .put("note", note).put("updatedAt", updatedAt)

    private fun FinanceGoal.toJson() = JSONObject()
        .put("id", id).put("name", name).put("targetAmountMinor", targetAmountMinor)
        .put("savedAmountMinor", savedAmountMinor).put("targetDate", targetDate ?: JSONObject.NULL).put("updatedAt", updatedAt)

    private fun PlannedPayment.toJson() = JSONObject()
        .put("id", id).put("title", title).put("amountMinor", amountMinor).put("kind", kind)
        .put("dueAt", dueAt).put("note", note).put("paid", paid).put("updatedAt", updatedAt)

    private fun BudgetLimit.toJson() = JSONObject()
        .put("id", id).put("name", name).put("categoryId", categoryId ?: JSONObject.NULL)
        .put("amountMinor", amountMinor).put("period", period).put("createdAt", createdAt)

    private fun RecurringRule.toJson() = JSONObject()
        .put("id", id).put("title", title).put("amountMinor", amountMinor).put("kind", kind)
        .put("interval", interval).put("intervalCount", intervalCount).put("nextRunAt", nextRunAt)
        .put("categoryId", categoryId ?: JSONObject.NULL).put("accountId", accountId ?: JSONObject.NULL)
        .put("note", note).put("active", active).put("updatedAt", updatedAt)

    private fun JSONObject.nullableString(key: String): String? =
        if (isNull(key)) null else getString(key)

    private inline fun <T> JSONArray.items(map: (JSONObject) -> T): List<T> =
        (0 until length()).map { map(getJSONObject(it)) }
}
