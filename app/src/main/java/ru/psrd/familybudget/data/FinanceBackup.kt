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
    private const val VERSION = 3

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
        }

        val output = context.contentResolver.openOutputStream(uri) ?: error("Не удалось открыть файл для записи")
        output.bufferedWriter(Charsets.UTF_8).use { it.write(root.toString(2)) }
    }

    suspend fun restore(context: Context, uri: Uri, database: PsrdDatabase) = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: error("Не удалось открыть файл резервной копии")
        val root = input.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        require(root.getString("format") == FORMAT) { "Это не файл резервной копии ПСРД" }
        require(root.getInt("version") == VERSION) { "Версия резервной копии не поддерживается" }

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

        require(entries.all { it.amountMinor >= 0 && (it.kind == "INCOME" || it.kind == "EXPENSE") }) { "В резервной копии есть некорректные операции" }
        require(debts.all { it.initialAmountMinor >= 0 && it.remainingAmountMinor >= 0 }) { "Некорректные данные долгов" }
        require(goals.all { it.targetAmountMinor > 0 && it.savedAmountMinor >= 0 }) { "Некорректные данные целей" }
        require(plans.all { it.amountMinor > 0 && (it.kind == "INCOME" || it.kind == "EXPENSE") }) { "Некорректные данные плана" }

        database.withTransaction {
            val entryDao = database.financeEntryDao()
            val dao = database.referenceDao()
            entryDao.clearForRestore()
            dao.clearCategories(); dao.clearAccounts(); dao.clearDebts(); dao.clearGoals(); dao.clearPlans()
            if (entries.isNotEmpty()) entryDao.insertAll(entries)
            if (categories.isNotEmpty()) dao.insertCategories(categories)
            if (accounts.isNotEmpty()) dao.insertAccounts(accounts)
            if (debts.isNotEmpty()) dao.insertDebts(debts)
            if (goals.isNotEmpty()) dao.insertGoals(goals)
            if (plans.isNotEmpty()) dao.insertPlans(plans)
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

    private fun JSONObject.nullableString(key: String): String? =
        if (isNull(key)) null else getString(key)

    private inline fun <T> JSONArray.items(map: (JSONObject) -> T): List<T> =
        (0 until length()).map { map(getJSONObject(it)) }
}
