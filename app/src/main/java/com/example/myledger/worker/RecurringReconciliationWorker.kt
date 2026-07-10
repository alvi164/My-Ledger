package com.example.myledger.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.myledger.data.repository.LedgerRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class RecurringReconciliationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParameters: WorkerParameters,
    private val ledgerRepository: LedgerRepository,
) : CoroutineWorker(context, workerParameters) {
    override suspend fun doWork(): Result =
        runCatching {
            ledgerRepository.reconcileRecurring()
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { Result.retry() },
        )
}
