package ru.psrd.familybudget.data

import java.util.UUID
import kotlinx.coroutines.flow.combine
import androidx.room.withTransaction
import java.util.Calendar

class FinanceRepository(private val database: PsrdDatabase) {
    private val dao = database.financeEntryDao()
    private val referenceDao = database.referenceDao()
    val entries = dao.observeAll()
    val balance = combine(dao.observeBalance(), referenceDao.observeAccounts()) { operations, accounts ->
        accounts.fold(operations) { total, account -> total + account.openingBalanceMinor }
    }
    val categories = referenceDao.observeCategories()
    val accounts = referenceDao.observeAccounts()
    val debts = referenceDao.observeDebts()
    val goals = referenceDao.observeGoals()
    val plans = referenceDao.observePlans()
    val budgets = referenceDao.observeBudgets()
    val recurringRules = referenceDao.observeRecurringRules()

    suspend fun add(title: String, amountMinor: Long, kind: String, categoryId: String?, accountId: String?, note: String, occurredAt: Long) {
        require(title.isNotBlank())
        require(amountMinor > 0)
        require(kind == "INCOME" || kind == "EXPENSE")
        val now = System.currentTimeMillis()
        dao.upsert(FinanceEntry(UUID.randomUUID().toString(), title.trim(), amountMinor, kind, occurredAt, now,
            categoryId = categoryId, accountId = accountId, note = note.trim()))
    }

    suspend fun delete(id: String) = dao.softDelete(id, System.currentTimeMillis())
    suspend fun deleteCategory(id: String) = referenceDao.deleteCategory(id)
    suspend fun deleteAccount(id: String) = referenceDao.deleteAccount(id)
    suspend fun deleteDebt(id: String) = referenceDao.deleteDebt(id)
    suspend fun deleteGoal(id: String) = referenceDao.deleteGoal(id)
    suspend fun deletePlan(id: String) = referenceDao.deletePlan(id)
    suspend fun deleteBudget(id: String) = referenceDao.deleteBudget(id)
    suspend fun deleteRecurringRule(id: String) = referenceDao.deleteRecurringRule(id)

    suspend fun addCategory(name: String, kind: String) {
        require(name.isNotBlank() && (kind == "INCOME" || kind == "EXPENSE" || kind == "BOTH"))
        referenceDao.saveCategory(FinanceCategory(UUID.randomUUID().toString(), name.trim(), kind))
    }

    suspend fun addAccount(name: String, openingBalanceMinor: Long) {
        require(name.isNotBlank())
        referenceDao.saveAccount(FinanceAccount(UUID.randomUUID().toString(), name.trim(), openingBalanceMinor))
    }

    suspend fun addDebt(name: String, creditor: String, amountMinor: Long, paymentDay: Int?, note: String) {
        require(name.isNotBlank() && amountMinor > 0 && (paymentDay == null || paymentDay in 1..31))
        val now = System.currentTimeMillis()
        referenceDao.saveDebt(FinanceDebt(UUID.randomUUID().toString(), name.trim(), creditor.trim(), amountMinor, amountMinor, paymentDay, note.trim(), now))
    }

    suspend fun addPlan(title: String, amountMinor: Long, kind: String, dueAt: Long, note: String) {
        require(title.isNotBlank() && amountMinor > 0 && (kind == "INCOME" || kind == "EXPENSE"))
        val now = System.currentTimeMillis()
        referenceDao.savePlan(PlannedPayment(UUID.randomUUID().toString(), title.trim(), amountMinor, kind, dueAt, note.trim(), false, now))
    }

    suspend fun markPlanPaid(plan: PlannedPayment) = database.withTransaction {
        if (!plan.paid) {
            val now = System.currentTimeMillis()
            val changed = referenceDao.markPlanPaid(plan.id, now)
            if (changed > 0) dao.upsert(FinanceEntry(UUID.randomUUID().toString(), plan.title, plan.amountMinor, plan.kind, now, now, note = plan.note))
        }
    }

    suspend fun payDebt(debt: FinanceDebt, amountMinor: Long) = database.withTransaction {
        require(amountMinor > 0 && amountMinor <= debt.remainingAmountMinor)
        val now = System.currentTimeMillis()
        val changed = referenceDao.reduceDebt(debt.id, amountMinor, now)
        check(changed > 0) { "Debt balance changed" }
        dao.upsert(FinanceEntry(UUID.randomUUID().toString(), "Платёж: " + debt.name, amountMinor, "EXPENSE", now, now, note = "Погашение обязательства"))
    }

    suspend fun addGoalSavings(goal: FinanceGoal, amountMinor: Long) {
        require(amountMinor > 0)
        referenceDao.addGoalSavings(goal.id, amountMinor, System.currentTimeMillis())
    }


    suspend fun addBudget(name: String, categoryId: String?, amountMinor: Long, period: String) {
        require(name.isNotBlank() && amountMinor > 0 && period in listOf("MONTH", "WEEK"))
        referenceDao.saveBudget(BudgetLimit(UUID.randomUUID().toString(), name.trim(), categoryId, amountMinor, period))
    }

    suspend fun addRecurringRule(title: String, amountMinor: Long, kind: String, interval: String, intervalCount: Int, firstRunAt: Long, categoryId: String?, accountId: String?, note: String) {
        require(title.isNotBlank() && amountMinor > 0 && kind in listOf("INCOME", "EXPENSE"))
        require(interval in listOf("DAY", "WEEK", "MONTH", "YEAR") && intervalCount in 1..365)
        referenceDao.saveRecurringRule(RecurringRule(UUID.randomUUID().toString(), title.trim(), amountMinor, kind, interval, intervalCount, firstRunAt, categoryId, accountId, note.trim()))
    }

    suspend fun processDueRecurring(now: Long = System.currentTimeMillis()) = database.withTransaction {
        val rules = referenceDao.allRecurringRules().filter { it.active && it.nextRunAt <= now }
        rules.forEach { rule ->
            var next = rule.nextRunAt
            var generated = 0
            while (next <= now && generated < 120) {
                val paymentId = UUID.randomUUID().toString()
                referenceDao.savePlan(PlannedPayment(paymentId, rule.title, rule.amountMinor, rule.kind, next, rule.note))
                next = advanceDate(next, rule.interval, rule.intervalCount)
                generated++
            }
            referenceDao.advanceRecurringRule(rule.id, next, now)
        }
    }

    private fun advanceDate(timestamp: Long, interval: String, count: Int): Long {
        val calendar = Calendar.getInstance().apply { timeInMillis = timestamp }
        val field = when (interval) {
            "DAY" -> Calendar.DAY_OF_YEAR
            "WEEK" -> Calendar.WEEK_OF_YEAR
            "MONTH" -> Calendar.MONTH
            else -> Calendar.YEAR
        }
        calendar.add(field, count)
        return calendar.timeInMillis
    }

    suspend fun addGoal(name: String, targetMinor: Long) {
        require(name.isNotBlank() && targetMinor > 0)
        referenceDao.saveGoal(FinanceGoal(UUID.randomUUID().toString(), name.trim(), targetMinor))
    }
}
