package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ApexDao {
    // Workspaces
    @Query("SELECT * FROM workspaces WHERE isDeleted = 0 ORDER BY createdAt ASC")
    fun observeWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces WHERE id = :id LIMIT 1")
    suspend fun getWorkspaceById(id: String): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspace(workspace: WorkspaceEntity)

    // Accounts
    @Query("SELECT * FROM financial_accounts WHERE workspaceId = :workspaceId AND isActive = 1 ORDER BY name ASC")
    fun observeAccounts(workspaceId: String): Flow<List<FinancialAccountEntity>>

    @Query("SELECT * FROM financial_accounts WHERE isActive = 1 ORDER BY name ASC")
    fun observeAllAccounts(): Flow<List<FinancialAccountEntity>>

    @Query("SELECT * FROM financial_accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): FinancialAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: FinancialAccountEntity)

    @Query("UPDATE financial_accounts SET balancePaise = balancePaise + :deltaPaise, updatedAt = :ts WHERE id = :accountId")
    suspend fun adjustAccountBalance(accountId: String, deltaPaise: Long, ts: Long = System.currentTimeMillis())

    // Billers & Recurring Rules
    @Query("SELECT * FROM biller_rules WHERE workspaceId = :workspaceId AND isCancelled = 0 ORDER BY dayOfMonth ASC")
    fun observeBillerRules(workspaceId: String): Flow<List<BillerRuleEntity>>

    @Query("SELECT * FROM biller_rules WHERE workspaceId = :workspaceId ORDER BY isCancelled ASC, name ASC")
    fun observeAllBillerRules(workspaceId: String): Flow<List<BillerRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBillerRule(rule: BillerRuleEntity)

    // Bill Occurrences
    @Query("SELECT * FROM bill_occurrences WHERE workspaceId = :workspaceId ORDER BY dueDateIso ASC")
    fun observeBills(workspaceId: String): Flow<List<BillOccurrenceEntity>>

    @Query("SELECT * FROM bill_occurrences WHERE id = :id LIMIT 1")
    suspend fun getBillById(id: String): BillOccurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBill(bill: BillOccurrenceEntity)

    // Income Records
    @Query("SELECT * FROM income_records WHERE workspaceId = :workspaceId ORDER BY expectedDateIso DESC")
    fun observeIncome(workspaceId: String): Flow<List<IncomeRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIncome(income: IncomeRecordEntity)

    // Transactions
    @Query("SELECT * FROM financial_transactions WHERE workspaceId = :workspaceId AND isReversed = 0 ORDER BY dateIso DESC, createdAt DESC")
    fun observeTransactions(workspaceId: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: TransactionEntity)

    // Budgets
    @Query("SELECT * FROM budgets WHERE workspaceId = :workspaceId AND isActive = 1 ORDER BY name ASC")
    fun observeBudgets(workspaceId: String): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudget(id: String)

    // Savings Goals
    @Query("SELECT * FROM savings_goals WHERE workspaceId = :workspaceId ORDER BY targetDateIso ASC")
    fun observeSavingsGoals(workspaceId: String): Flow<List<SavingsGoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavingsGoal(goal: SavingsGoalEntity)

    // Loans
    @Query("SELECT * FROM loans WHERE workspaceId = :workspaceId ORDER BY isClosed ASC, name ASC")
    fun observeLoans(workspaceId: String): Flow<List<LoanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(loan: LoanEntity)

    // Parties (Customers & Suppliers)
    @Query("SELECT * FROM parties WHERE workspaceId = :workspaceId AND isActive = 1 ORDER BY name ASC")
    fun observeParties(workspaceId: String): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE id = :id LIMIT 1")
    suspend fun getPartyById(id: String): PartyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParty(party: PartyEntity)

    // Ledger Entries
    @Query("SELECT * FROM party_ledger_entries WHERE workspaceId = :workspaceId ORDER BY dateIso DESC, createdAt DESC")
    fun observeAllLedgerEntries(workspaceId: String): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM party_ledger_entries WHERE partyId = :partyId ORDER BY dateIso DESC, createdAt DESC")
    fun observePartyLedger(partyId: String): Flow<List<LedgerEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLedgerEntry(entry: LedgerEntryEntity)

    // Products & Inventory
    @Query("SELECT * FROM products WHERE workspaceId = :workspaceId AND isActive = 1 ORDER BY name ASC")
    fun observeProducts(workspaceId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Query("SELECT * FROM stock_movements WHERE workspaceId = :workspaceId ORDER BY createdAt DESC LIMIT 200")
    fun observeStockMovements(workspaceId: String): Flow<List<StockMovementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovement(movement: StockMovementEntity)

    // Invoices & Items
    @Query("SELECT * FROM invoices WHERE workspaceId = :workspaceId ORDER BY invoiceDateIso DESC, createdAt DESC")
    fun observeInvoices(workspaceId: String): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1")
    suspend fun getInvoiceById(id: String): InvoiceEntity?

    @Query("SELECT * FROM invoice_items WHERE invoiceId = :invoiceId")
    suspend fun getInvoiceItems(invoiceId: String): List<InvoiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoice(invoice: InvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoiceItems(items: List<InvoiceItemEntity>)

    // Accounting Journal
    @Query("SELECT * FROM journal_entries WHERE workspaceId = :workspaceId ORDER BY dateIso DESC, createdAt DESC LIMIT 200")
    fun observeJournalEntries(workspaceId: String): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_lines WHERE workspaceId = :workspaceId")
    fun observeJournalLines(workspaceId: String): Flow<List<JournalLineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntry(entry: JournalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalLines(lines: List<JournalLineEntity>)

    // Forecast Scenarios
    @Query("SELECT * FROM forecast_scenarios WHERE workspaceId = :workspaceId ORDER BY createdAt DESC")
    fun observeForecastScenarios(workspaceId: String): Flow<List<ForecastScenarioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertForecastScenario(scenario: ForecastScenarioEntity)

    @Query("DELETE FROM forecast_scenarios WHERE id = :id")
    suspend fun deleteForecastScenario(id: String)

    // Staff Members
    @Query("SELECT * FROM staff_members WHERE workspaceId = :workspaceId ORDER BY createdAt ASC")
    fun observeStaff(workspaceId: String): Flow<List<StaffMemberEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaff(staff: StaffMemberEntity)

    @Query("DELETE FROM staff_members WHERE id = :id")
    suspend fun deleteStaff(id: String)

    // Sync Outbox & Audit Log
    @Query("SELECT * FROM sync_outbox ORDER BY createdAt DESC LIMIT 100")
    fun observeOutbox(): Flow<List<SyncOutboxEntity>>

    @Query("SELECT * FROM sync_outbox WHERE status = 'PENDING' ORDER BY createdAt ASC LIMIT 50")
    suspend fun getPendingOutbox(): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutbox(item: SyncOutboxEntity)

    @Query("UPDATE sync_outbox SET status = :status, retryCount = retryCount + 1 WHERE id = :id")
    suspend fun updateOutboxStatus(id: String, status: String)

    @Query("SELECT * FROM audit_logs WHERE workspaceId = :workspaceId ORDER BY timestamp DESC LIMIT 100")
    fun observeAuditLogs(workspaceId: String): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)
}
