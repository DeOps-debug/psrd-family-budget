package ru.psrd.familybudget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ru.psrd.familybudget.data.FinanceRepository
import ru.psrd.familybudget.data.PsrdDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FinanceViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = FinanceRepository(PsrdDatabase.get(app).financeEntryDao())
    val entries = repository.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val balance = repository.balance.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    fun add(title: String, amount: String, income: Boolean, onError: (String) -> Unit) {
        val normalized = amount.trim().replace(',', '.')
        val value = normalized.toBigDecimalOrNull()
        if (title.isBlank() || value == null || value <= java.math.BigDecimal.ZERO) {
            onError("Укажи название и положительную сумму")
            return
        }
        val minor = try { value.movePointRight(2).longValueExact() }
        catch (_: Exception) { onError("Слишком большая или точная сумма"); return }
        viewModelScope.launch {
            runCatching { repository.add(title, minor, if (income) "INCOME" else "EXPENSE") }
                .onFailure { onError("Не удалось сохранить запись") }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }
}
