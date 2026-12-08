package ru.psrd.familybudget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ru.psrd.familybudget.data.FinanceRepository
import ru.psrd.familybudget.data.PsrdDatabase

class RecurringPaymentsWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        FinanceRepository(PsrdDatabase.get(applicationContext)).processDueRecurring()
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}
