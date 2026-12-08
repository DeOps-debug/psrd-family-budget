package ru.psrd.familybudget.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceReferenceDao {
    @Query("SELECT * FROM budget_limits ORDER BY name COLLATE NOCASE")
    fun observeBudgets(): Flow<List<BudgetLimit>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBudget(item: BudgetLimit)
    @Query("SELECT * FROM budget_limits")
    suspend fun allBudgets(): List<BudgetLimit>
    @Query("DELETE FROM budget_limits WHERE id = :id")
    suspend fun deleteBudget(id: String)
    @Query("DELETE FROM budget_limits")
    suspend fun clearBudgets()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgets(items: List<BudgetLimit>)

    @Query("SELECT * FROM recurring_rules ORDER BY active DESC, nextRunAt ASC")
    fun observeRecurringRules(): Flow<List<RecurringRule>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRecurringRule(item: RecurringRule)
    @Query("SELECT * FROM recurring_rules")
    suspend fun allRecurringRules(): List<RecurringRule>
    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteRecurringRule(id: String)
    @Query("DELETE FROM recurring_rules")
    suspend fun clearRecurringRules()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringRules(items: List<RecurringRule>)
    @Query("UPDATE recurring_rules SET nextRunAt = :nextRunAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun advanceRecurringRule(id: String, nextRunAt: Long, updatedAt: Long): Int

    @Query("SELECT * FROM planned_payments ORDER BY paid ASC, dueAt ASC")
    fun observePlans(): Flow<List<PlannedPayment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlan(item: PlannedPayment)

    @Query("UPDATE planned_payments SET paid = 1, updatedAt = :updatedAt WHERE id = :id AND paid = 0")
    suspend fun markPlanPaid(id: String, updatedAt: Long): Int
    @Query("DELETE FROM planned_payments WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    fun observeCategories(): Flow<List<FinanceCategory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCategory(item: FinanceCategory)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("SELECT * FROM accounts ORDER BY name COLLATE NOCASE")
    fun observeAccounts(): Flow<List<FinanceAccount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAccount(item: FinanceAccount)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccount(id: String)

    @Query("UPDATE debts SET remainingAmountMinor = remainingAmountMinor - :amount, updatedAt = :updatedAt WHERE id = :id AND remainingAmountMinor >= :amount")
    suspend fun reduceDebt(id: String, amount: Long, updatedAt: Long): Int

    @Query("UPDATE goals SET savedAmountMinor = savedAmountMinor + :amount, updatedAt = :updatedAt WHERE id = :id")
    suspend fun addGoalSavings(id: String, amount: Long, updatedAt: Long): Int

    @Query("SELECT * FROM debts ORDER BY updatedAt DESC")
    fun observeDebts(): Flow<List<FinanceDebt>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDebt(item: FinanceDebt)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebt(id: String)

    @Query("SELECT * FROM goals ORDER BY updatedAt DESC")
    fun observeGoals(): Flow<List<FinanceGoal>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveGoal(item: FinanceGoal)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoal(id: String)
    @Query("SELECT * FROM categories")
    suspend fun allCategories(): List<FinanceCategory>
    @Query("DELETE FROM categories")
    suspend fun clearCategories()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<FinanceCategory>)

    @Query("SELECT * FROM accounts")
    suspend fun allAccounts(): List<FinanceAccount>
    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(items: List<FinanceAccount>)

    @Query("SELECT * FROM debts")
    suspend fun allDebts(): List<FinanceDebt>
    @Query("DELETE FROM debts")
    suspend fun clearDebts()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebts(items: List<FinanceDebt>)

    @Query("SELECT * FROM goals")
    suspend fun allGoals(): List<FinanceGoal>
    @Query("DELETE FROM goals")
    suspend fun clearGoals()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(items: List<FinanceGoal>)

    @Query("SELECT * FROM planned_payments")
    suspend fun allPlans(): List<PlannedPayment>
    @Query("DELETE FROM planned_payments")
    suspend fun clearPlans()
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(items: List<PlannedPayment>)

}
