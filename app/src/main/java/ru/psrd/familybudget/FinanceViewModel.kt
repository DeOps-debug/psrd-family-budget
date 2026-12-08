package ru.psrd.familybudget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ru.psrd.familybudget.data.FinanceRepository
import ru.psrd.familybudget.data.PsrdDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import android.net.Uri
import ru.psrd.familybudget.data.FinanceBackup

class FinanceViewModel(app: Application) : AndroidViewModel(app) {
    private val database = PsrdDatabase.get(app)
    private val repository = FinanceRepository(database)

    val entries = repository.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val balance = repository.balance.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)
    val categories = repository.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts = repository.accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val debts = repository.debts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val goals = repository.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val plans = repository.plans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val budgets = repository.budgets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recurringRules = repository.recurringRules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init { viewModelScope.launch { runCatching { repository.processDueRecurring() } } }

    fun add(title: String, amount: String, income: Boolean, categoryId: String? = null, accountId: String? = null, note: String = "", date: String = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.ROOT).format(java.util.Date()), onError: (String) -> Unit) {
        val minor = parseMoney(amount)
        val occurredAt = try { java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.ROOT).apply { isLenient = false }.parse(date)?.time } catch (_: Exception) { null }
        if (title.isBlank() || minor == null || minor <= 0 || occurredAt == null) {
            onError("Укажи название и положительную сумму (до двух знаков после запятой)")
            return
        }
        viewModelScope.launch {
            runCatching { repository.add(title, minor, if (income) "INCOME" else "EXPENSE", categoryId, accountId, note, occurredAt) }
                .onFailure { onError("Не удалось сохранить операцию: проверь сумму и данные") }
        }
    }

    fun addCategory(name: String, kind: String, onError: (String) -> Unit) {
        viewModelScope.launch { runCatching { repository.addCategory(name, kind) }.onFailure { onError("Не удалось создать категорию") } }
    }

    fun addAccount(name: String, openingBalance: String, onError: (String) -> Unit) {
        val amount = parseSignedMoney(openingBalance.ifBlank { "0" })
        if (name.isBlank() || amount == null) { onError("Проверь название и начальный остаток"); return }
        viewModelScope.launch { runCatching { repository.addAccount(name, amount) }.onFailure { onError("Не удалось создать счёт") } }
    }

    fun addDebt(name: String, creditor: String, amount: String, paymentDay: String, note: String, onError: (String) -> Unit) {
        val minor = parseMoney(amount)
        val day = paymentDay.toIntOrNull()
        if (name.isBlank() || minor == null || minor <= 0 || (paymentDay.isNotBlank() && (day == null || day !in 1..31))) {
            onError("Проверь название, сумму и день платежа (1–31)"); return
        }
        viewModelScope.launch { runCatching { repository.addDebt(name, creditor, minor, day, note) }.onFailure { onError("Не удалось сохранить обязательство") } }
    }

    fun addPlan(title: String, amount: String, income: Boolean, date: String, note: String, onError: (String) -> Unit) {
        val minor = parseMoney(amount)
        val dueAt = try { java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.ROOT).apply { isLenient = false }.parse(date)?.time } catch (_: Exception) { null }
        if (title.isBlank() || minor == null || minor <= 0 || dueAt == null) { onError("Проверь название, сумму и дату в формате ДД.ММ.ГГГГ"); return }
        viewModelScope.launch { runCatching { repository.addPlan(title, minor, if (income) "INCOME" else "EXPENSE", dueAt, note) }.onFailure { onError("Не удалось сохранить запланированную операцию") } }
    }

    fun markPlanPaid(plan: ru.psrd.familybudget.data.PlannedPayment, onError: (String) -> Unit) {
        viewModelScope.launch { runCatching { repository.markPlanPaid(plan) }.onFailure { onError("Не удалось отметить платёж выполненным") } }
    }

    fun payDebt(debt: ru.psrd.familybudget.data.FinanceDebt, amount: String, onError: (String) -> Unit) {
        val minor = parseMoney(amount)
        if (minor == null || minor <= 0 || minor > debt.remainingAmountMinor) { onError("Сумма должна быть больше нуля и не превышать остаток долга"); return }
        viewModelScope.launch { runCatching { repository.payDebt(debt, minor) }.onFailure { onError("Не удалось провести платёж по долгу") } }
    }

    fun addGoalSavings(goal: ru.psrd.familybudget.data.FinanceGoal, amount: String, onError: (String) -> Unit) {
        val minor = parseMoney(amount)
        if (minor == null || minor <= 0) { onError("Укажи сумму больше нуля"); return }
        viewModelScope.launch { runCatching { repository.addGoalSavings(goal, minor) }.onFailure { onError("Не удалось обновить накопления") } }
    }

    fun addGoal(name: String, target: String, onError: (String) -> Unit) {
        val minor = parseMoney(target)
        if (name.isBlank() || minor == null || minor <= 0) { onError("Укажи цель и сумму больше нуля"); return }
        viewModelScope.launch { runCatching { repository.addGoal(name, minor) }.onFailure { onError("Не удалось сохранить цель") } }
    }

    fun exportBackup(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { FinanceBackup.export(getApplication(), uri, database) }
                .onFailure { onError("Не удалось создать резервную копию") }
        }
    }

    fun restoreBackup(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { FinanceBackup.restore(getApplication(), uri, database) }
                .onFailure { onError(it.message ?: "Не удалось восстановить резервную копию") }
        }
    }


    fun addBudget(name: String, categoryId: String?, amount: String, period: String, onError: (String) -> Unit) {
        val minor = parseMoney(amount)
        if (name.isBlank() || minor == null || minor <= 0) { onError("Укажи название и лимит больше нуля"); return }
        viewModelScope.launch { runCatching { repository.addBudget(name, categoryId, minor, period) }.onFailure { onError("Не удалось сохранить бюджет") } }
    }

    fun addRecurring(title: String, amount: String, income: Boolean, interval: String, count: String, firstDate: String, note: String, onError: (String) -> Unit) {
        val minor = parseMoney(amount)
        val intervalCount = count.toIntOrNull()
        val date = try { java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.ROOT).apply { isLenient = false }.parse(firstDate)?.time } catch (_: Exception) { null }
        if (title.isBlank() || minor == null || minor <= 0 || intervalCount == null || intervalCount !in 1..365 || date == null) { onError("Проверь название, сумму, интервал и дату"); return }
        viewModelScope.launch { runCatching { repository.addRecurringRule(title, minor, if (income) "INCOME" else "EXPENSE", interval, intervalCount, date, null, null, note) }.onFailure { onError("Не удалось создать повторение") } }
    }

    fun delete(id: String) { viewModelScope.launch { repository.delete(id) } }
    fun deleteCategory(id: String) { viewModelScope.launch { repository.deleteCategory(id) } }
    fun deleteAccount(id: String) { viewModelScope.launch { repository.deleteAccount(id) } }
    fun deleteDebt(id: String) { viewModelScope.launch { repository.deleteDebt(id) } }
    fun deleteGoal(id: String) { viewModelScope.launch { repository.deleteGoal(id) } }
    fun deletePlan(id: String) { viewModelScope.launch { repository.deletePlan(id) } }
    fun deleteBudget(id: String) { viewModelScope.launch { repository.deleteBudget(id) } }
    fun deleteRecurringRule(id: String) { viewModelScope.launch { repository.deleteRecurringRule(id) } }

    private fun parseSignedMoney(raw: String): Long? = try {
        raw.trim().replace(" ", "").replace(',', '.').toBigDecimalOrNull()
            ?.movePointRight(2)?.longValueExact()
    } catch (_: Exception) { null }

    private fun parseMoney(raw: String): Long? = try {
        raw.trim().replace(" ", "").replace(',', '.').toBigDecimalOrNull()
            ?.takeIf { it > BigDecimal.ZERO || it.compareTo(BigDecimal.ZERO) == 0 }
            ?.movePointRight(2)?.longValueExact()
    } catch (_: Exception) { null }
}
