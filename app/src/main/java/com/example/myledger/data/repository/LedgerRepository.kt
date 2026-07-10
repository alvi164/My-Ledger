package com.example.myledger.data.repository

import androidx.room.withTransaction
import com.example.myledger.core.util.TagUtils
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.core.util.UriListUtils
import com.example.myledger.data.local.dao.AccountDao
import com.example.myledger.data.local.dao.BudgetDao
import com.example.myledger.data.local.dao.CategoryDao
import com.example.myledger.data.local.dao.LiabilityDao
import com.example.myledger.data.local.dao.LoanDao
import com.example.myledger.data.local.dao.RecurringTransactionDao
import com.example.myledger.data.local.dao.TransactionDao
import com.example.myledger.data.local.database.AppDatabase
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.BudgetEntity
import com.example.myledger.data.local.entity.CategoryEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.data.local.entity.LoanEntity
import com.example.myledger.data.local.entity.RecurringTransactionEntity
import com.example.myledger.data.local.entity.TransactionEntity
import com.example.myledger.domain.calculation.RecurringCalculator
import com.example.myledger.domain.model.AccountType
import com.example.myledger.domain.model.CategoryType
import com.example.myledger.domain.model.LiabilityType
import com.example.myledger.domain.model.RecurrenceFrequency
import com.example.myledger.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

data class TransactionInput(
    val id: Long = 0,
    val type: TransactionType,
    val amountMinor: Long,
    val currency: String,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val dateTime: Long,
    val note: String = "",
    val tags: List<String> = emptyList(),
    val receiptPhotoUris: List<String> = emptyList(),
    val recurringFrequency: RecurrenceFrequency? = null,
)

data class AccountInput(
    val id: Long = 0,
    val name: String,
    val type: AccountType,
    val openingBalanceMinor: Long,
    val manualBalanceMinor: Long? = null,
    val currency: String,
    val note: String = "",
)

data class LiabilityInput(
    val id: Long = 0,
    val name: String,
    val type: LiabilityType,
    val principalAmountMinor: Long,
    val remainingAmountMinor: Long,
    val currency: String,
    val interestRatePercent: Double? = null,
    val dueDate: Long? = null,
    val note: String = "",
)

data class LoanInput(
    val id: Long = 0,
    val borrowerName: String,
    val amountMinor: Long,
    val currency: String,
    val lentAt: Long,
    val returnDate: Long,
    val note: String = "",
    val isReturned: Boolean = false,
    val returnedAt: Long? = null,
)

data class BudgetInput(
    val id: Long = 0,
    val categoryId: Long,
    val amountMinor: Long,
    val month: Int,
    val year: Int,
    val alertThresholdPercent: Int,
)

@Singleton
class LedgerRepository @Inject constructor(
    private val database: AppDatabase,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val accountDao: AccountDao,
    private val liabilityDao: LiabilityDao,
    private val loanDao: LoanDao,
    private val budgetDao: BudgetDao,
    private val recurringTransactionDao: RecurringTransactionDao,
) {
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val accounts: Flow<List<AccountEntity>> = accountDao.observeAll()
    val liabilities: Flow<List<LiabilityEntity>> = liabilityDao.observeAll()
    val loans: Flow<List<LoanEntity>> = loanDao.observeAll()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAll()
    val recurringTransactions: Flow<List<RecurringTransactionEntity>> = recurringTransactionDao.observeAll()

    fun observeTransaction(id: Long): Flow<TransactionEntity?> = transactionDao.observeById(id)

    suspend fun seedDefaultsIfNeeded() {
        val now = TimeUtils.now()
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(defaultCategories(now))
        }
        if (accountDao.count() == 0) {
            accountDao.insert(
                AccountEntity(
                    name = "Cash",
                    type = AccountType.CASH.name,
                    openingBalanceMinor = 0L,
                    currency = "USD",
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
    }

    suspend fun saveTransaction(input: TransactionInput): Long {
        val now = TimeUtils.now()
        val category = input.categoryId?.let { categoryDao.getById(it) }
        val account = input.accountId?.let { accountDao.getById(it) }
        val existing = if (input.id == 0L) null else transactionDao.getById(input.id)
        val base = TransactionEntity(
            id = input.id,
            type = input.type.name,
            amountMinor = input.amountMinor.coerceAtLeast(0L),
            currency = input.currency.uppercase().take(3).ifBlank { "USD" },
            categoryId = input.categoryId,
            categoryNameSnapshot = category?.name.orEmpty(),
            accountId = input.accountId,
            accountNameSnapshot = account?.name.orEmpty(),
            dateTime = input.dateTime,
            note = input.note.trim(),
            tags = TagUtils.toCsv(input.tags),
            receiptPhotoUris = UriListUtils.toStored(input.receiptPhotoUris),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )

        return if (existing == null) {
            if (input.recurringFrequency != null) {
                val templateId = recurringTransactionDao.insert(
                    RecurringTransactionEntity(
                        type = input.type.name,
                        amountMinor = input.amountMinor.coerceAtLeast(0L),
                        currency = input.currency.uppercase().take(3).ifBlank { "USD" },
                        categoryId = input.categoryId,
                        categoryNameSnapshot = category?.name.orEmpty(),
                        accountId = input.accountId,
                        accountNameSnapshot = account?.name.orEmpty(),
                        note = input.note.trim(),
                        tags = TagUtils.toCsv(input.tags),
                        frequency = input.recurringFrequency.name,
                        startDate = input.dateTime,
                        nextDueAt = RecurringCalculator.nextDueAfter(input.dateTime, input.recurringFrequency),
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                transactionDao.insert(base.copy(isRecurring = true, recurringTemplateId = templateId))
            } else {
                transactionDao.insert(base)
            }
        } else {
            transactionDao.update(
                base.copy(
                    isRecurring = existing.isRecurring,
                    recurringTemplateId = existing.recurringTemplateId,
                    recurrenceInstanceKey = existing.recurrenceInstanceKey,
                ),
            )
            input.id
        }
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    suspend fun saveCategory(id: Long = 0, name: String, type: CategoryType, sortOrder: Int = 0) {
        val now = TimeUtils.now()
        if (id == 0L) {
            categoryDao.insert(
                CategoryEntity(
                    name = name.trim(),
                    type = type.name,
                    sortOrder = sortOrder,
                    isDefault = false,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        } else {
            val existing = categoryDao.getById(id) ?: return
            categoryDao.update(existing.copy(name = name.trim(), type = type.name, sortOrder = sortOrder, updatedAt = now))
        }
    }

    suspend fun deleteCustomCategory(id: Long) {
        categoryDao.deleteCustomById(id)
    }

    suspend fun saveAccount(input: AccountInput): Long {
        val now = TimeUtils.now()
        val existing = if (input.id == 0L) null else accountDao.getById(input.id)
        val entity = AccountEntity(
            id = input.id,
            name = input.name.trim(),
            type = input.type.name,
            openingBalanceMinor = input.openingBalanceMinor,
            manualBalanceMinor = input.manualBalanceMinor,
            currency = input.currency.uppercase().take(3).ifBlank { "USD" },
            note = input.note.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        return if (existing == null) accountDao.insert(entity) else {
            accountDao.update(entity)
            input.id
        }
    }

    suspend fun deleteAccount(id: Long) {
        accountDao.deleteById(id)
    }

    suspend fun saveLiability(input: LiabilityInput): Long {
        val now = TimeUtils.now()
        val entity = LiabilityEntity(
            id = input.id,
            name = input.name.trim(),
            type = input.type.name,
            principalAmountMinor = input.principalAmountMinor,
            remainingAmountMinor = input.remainingAmountMinor,
            currency = input.currency.uppercase().take(3).ifBlank { "USD" },
            interestRatePercent = input.interestRatePercent,
            dueDate = input.dueDate,
            note = input.note.trim(),
            createdAt = liabilityDao.getAll().firstOrNull { it.id == input.id }?.createdAt ?: now,
            updatedAt = now,
        )
        return if (input.id == 0L) liabilityDao.insert(entity) else {
            liabilityDao.update(entity)
            input.id
        }
    }

    suspend fun deleteLiability(id: Long) {
        liabilityDao.deleteById(id)
    }

    suspend fun saveLoan(input: LoanInput): Long {
        val now = TimeUtils.now()
        val existing = loanDao.getAll().firstOrNull { it.id == input.id }
        val entity = LoanEntity(
            id = input.id,
            borrowerName = input.borrowerName.trim(),
            amountMinor = input.amountMinor,
            currency = input.currency.uppercase().take(3).ifBlank { "USD" },
            lentAt = input.lentAt,
            returnDate = input.returnDate,
            note = input.note.trim(),
            isReturned = input.isReturned,
            returnedAt = input.returnedAt,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        return if (input.id == 0L) loanDao.insert(entity) else {
            loanDao.update(entity)
            input.id
        }
    }

    suspend fun markLoanReturned(id: Long, returned: Boolean) {
        val existing = loanDao.getAll().firstOrNull { it.id == id } ?: return
        val now = TimeUtils.now()
        loanDao.update(
            existing.copy(
                isReturned = returned,
                returnedAt = if (returned) now else null,
                updatedAt = now,
            ),
        )
    }

    suspend fun deleteLoan(id: Long) {
        loanDao.deleteById(id)
    }

    suspend fun saveBudget(input: BudgetInput): Long {
        val now = TimeUtils.now()
        val category = categoryDao.getById(input.categoryId) ?: return 0L
        val entity = BudgetEntity(
            id = input.id,
            categoryId = input.categoryId,
            categoryNameSnapshot = category.name,
            amountMinor = input.amountMinor,
            month = input.month,
            year = input.year,
            alertThresholdPercent = input.alertThresholdPercent.coerceIn(1, 100),
            createdAt = now,
            updatedAt = now,
        )
        return budgetDao.insert(entity)
    }

    suspend fun deleteBudget(id: Long) {
        budgetDao.deleteById(id)
    }

    suspend fun reconcileRecurring(now: Long = TimeUtils.now()) {
        recurringTransactionDao.getActive().forEach { template ->
            val frequency = runCatching { RecurrenceFrequency.valueOf(template.frequency) }.getOrNull() ?: return@forEach
            var nextDue = template.nextDueAt
            val occurrences = RecurringCalculator.dueOccurrences(template.id, nextDue, now, frequency)
            occurrences.forEach { occurrence ->
                transactionDao.insertIgnoring(
                    TransactionEntity(
                        type = template.type,
                        amountMinor = template.amountMinor,
                        currency = template.currency,
                        categoryId = template.categoryId,
                        categoryNameSnapshot = template.categoryNameSnapshot,
                        accountId = template.accountId,
                        accountNameSnapshot = template.accountNameSnapshot,
                        dateTime = occurrence.dueAt,
                        note = template.note,
                        tags = template.tags,
                        isRecurring = true,
                        recurringTemplateId = template.id,
                        recurrenceInstanceKey = occurrence.key,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                nextDue = RecurringCalculator.nextDueAfter(occurrence.dueAt, frequency)
            }
            if (occurrences.isNotEmpty()) {
                recurringTransactionDao.update(template.copy(nextDueAt = nextDue, updatedAt = now))
            }
        }
    }

    suspend fun resetAllData() {
        database.withTransaction {
            transactionDao.clear()
            recurringTransactionDao.clear()
            budgetDao.clear()
            loanDao.clear()
            liabilityDao.clear()
            accountDao.clear()
            categoryDao.clear()
        }
        seedDefaultsIfNeeded()
    }

    suspend fun seedDebugSampleData() {
        seedDefaultsIfNeeded()
        if (transactionDao.count() > 0) return
        val now = TimeUtils.now()
        val categories = categoryDao.getAll()
        val accounts = accountDao.getAll()
        val cash = accounts.firstOrNull()?.id
        val salary = categories.firstOrNull { it.name == "Salary" }?.id
        val food = categories.firstOrNull { it.name == "Food" }?.id
        val transport = categories.firstOrNull { it.name == "Transport" }?.id
        val shopping = categories.firstOrNull { it.name == "Shopping" }?.id
        val samples = listOf(
            TransactionInput(type = TransactionType.INCOME, amountMinor = 320000L, currency = "USD", categoryId = salary, accountId = cash, dateTime = now - 8L * DAY, note = "Monthly salary"),
            TransactionInput(type = TransactionType.EXPENSE, amountMinor = 4550L, currency = "USD", categoryId = food, accountId = cash, dateTime = now - 1L * DAY, note = "Groceries", tags = listOf("home")),
            TransactionInput(type = TransactionType.EXPENSE, amountMinor = 1225L, currency = "USD", categoryId = transport, accountId = cash, dateTime = now - 2L * DAY, note = "Ride share"),
            TransactionInput(type = TransactionType.EXPENSE, amountMinor = 8900L, currency = "USD", categoryId = shopping, accountId = cash, dateTime = now - 5L * DAY, note = "Clothes"),
            TransactionInput(type = TransactionType.INCOME, amountMinor = 45000L, currency = "USD", categoryId = categories.firstOrNull { it.name == "Freelance" }?.id, accountId = cash, dateTime = now - 12L * DAY, note = "Design work"),
        )
        samples.forEach { saveTransaction(it) }
    }

    private fun defaultCategories(now: Long): List<CategoryEntity> {
        val income = listOf("Salary", "Business", "Freelance", "Gift", "Investment", "Other income")
        val expense = listOf("Food", "Transport", "Rent", "Bills", "Shopping", "Health", "Education", "Entertainment", "Family", "Travel", "Other expense")
        return income.mapIndexed { index, name ->
            CategoryEntity(name = name, type = CategoryType.INCOME.name, sortOrder = index, isDefault = true, createdAt = now, updatedAt = now)
        } + expense.mapIndexed { index, name ->
            CategoryEntity(name = name, type = CategoryType.EXPENSE.name, sortOrder = index, isDefault = true, createdAt = now, updatedAt = now)
        }
    }

    private companion object {
        const val DAY = 24L * 60L * 60L * 1000L
    }
}
