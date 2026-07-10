package com.example.myledger.ui.navigation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.worker.RecurringReconciliationWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val ledgerRepository: LedgerRepository,
) : ViewModel() {
    init {
        viewModelScope.launch {
            ledgerRepository.seedDefaultsIfNeeded()
            ledgerRepository.reconcileRecurring()
        }

        val work = PeriodicWorkRequestBuilder<RecurringReconciliationWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "recurring-transaction-reconciliation",
            ExistingPeriodicWorkPolicy.KEEP,
            work,
        )
    }
}
