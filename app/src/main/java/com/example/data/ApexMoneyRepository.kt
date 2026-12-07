package com.example.data

import androidx.room.withTransaction
import com.example.core.accounting.AccountingEngine
import com.example.core.accounting.GstCalculator
import com.example.core.accounting.InvoiceLineInput
import com.example.core.accounting.JournalEntrySpec
import com.example.core.accounting.LoanCalculator
import com.example.core.common.ApexDate
import com.example.core.database.*
import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth repository managing Room persistence, Double-Entry Accounting,
 * Immutable Inventory Stock Movements, Audit Logs, and Sync Outbox queuing.
 */
class ApexMoneyRepository(private val db: ApexDatabase) {
    private val dao = db.dao()

    // Reactive streams
    fun observeWorkspaces(): Flow<List<WorkspaceEntity>> = dao.observeWorkspaces()
    fun observeAllAccounts(): Flow<List<FinancialAccountEntity>> = dao.observeAllAccounts()
    fun observeAccounts(workspaceId: String): Flow<List<FinancialAccountEntity>> = dao.observeAccounts(workspaceId)
    fun observeBillerRules(workspaceId: String): Flow<List<BillerRuleEntity>> = dao.observeAllBillerRules(workspaceId)
    fun observeBills(workspaceId: String): Flow<List<BillOccurrenceEntity>> = dao.observeBills(workspaceId)
    fun observeIncome(workspaceId: String): Flow<List<IncomeRecordEntity>> = dao.observeIncome(workspaceId)
    fun observeTransactions(workspaceId: String): Flow<List<TransactionEntity>> = dao.observeTransactions(workspaceId)
    fun observeBudgets(workspaceId: String): Flow<List<BudgetEntity>> = dao.observeBudgets(workspaceId)
    fun observeSavingsGoals(workspaceId: String): Flow<List<SavingsGoalEntity>> = dao.observeSavingsGoals(workspaceId)
    fun observeLoans(workspaceId: String): Flow<List<LoanEntity>> = dao.observeLoans(workspaceId)
    fun observeParties(workspaceId: String): Flow<List<PartyEntity>> = dao.observeParties(workspaceId)
    fun observeAllLedgerEntries(workspaceId: String): Flow<List<LedgerEntryEntity>> = dao.observeAllLedgerEntries(workspaceId)
    fun observePartyLedger(partyId: String): Flow<List<LedgerEntryEntity>> = dao.observePartyLedger(partyId)
    fun observeProducts(workspaceId: String): Flow<List<ProductEntity>> = dao.observeProducts(workspaceId)
    fun observeStockMovements(workspaceId: String): Flow<List<StockMovementEntity>> = dao.observeStockMovements(workspaceId)
    fun observeInvoices(workspaceId: String): Flow<List<InvoiceEntity>> = dao.observeInvoices(workspaceId)
    fun observeJournalEntries(workspaceId: String): Flow<List<JournalEntryEntity>> = dao.observeJournalEntries(workspaceId)
    fun observeJournalLines(workspaceId: String): Flow<List<JournalLineEntity>> = dao.observeJournalLines(workspaceId)
    fun observeForecastScenarios(workspaceId: String): Flow<List<ForecastScenarioEntity>> = dao.observeForecastScenarios(workspaceId)
    fun observeStaff(workspaceId: String): Flow<List<StaffMemberEntity>> = dao.observeStaff(workspaceId)
    fun observeOutbox(): Flow<List<SyncOutboxEntity>> = dao.observeOutbox()
    fun observeAuditLogs(workspaceId: String): Flow<List<AuditLogEntity>> = dao.observeAuditLogs(workspaceId)

    suspend fun getInvoiceItems(invoiceId: String): List<InvoiceItemEntity> = dao.getInvoiceItems(invoiceId)

    // ==========================================
    // Workspace & Onboarding Setup
    // ==========================================

    suspend fun createInitialWorkspaces(
        setupPersonal: Boolean,
        setupBusiness: Boolean,
        personalName: String,
        businessName: String,
        currencyCode: String,
        monthlySalaryPaise: Long,
        salaryDay: Int,
        openingBankPaise: Long,
        openingCashPaise: Long,
        businessUpiId: String = "",
        businessGstin: String = ""
    ): String {
        var primaryWorkspaceId = ""
        val today = ApexDate.today()

        db.withTransaction {
            if (setupPersonal) {
                val pWs = WorkspaceEntity(
                    name = personalName.ifBlank { "My Personal Finance" },
                    type = "PERSONAL",
                    currencyCode = currencyCode,
                    salaryCreditDay = salaryDay.coerceIn(1, 28)
                )
                dao.upsertWorkspace(pWs)
                primaryWorkspaceId = pWs.id

                val bankAcc = FinancialAccountEntity(
                    workspaceId = pWs.id,
                    name = "Primary Bank",
                    bankName = "Savings Bank",
                    accountType = "SAVINGS",
                    balancePaise = openingBankPaise,
                    openingBalancePaise = openingBankPaise
                )
                val cashAcc = FinancialAccountEntity(
                    workspaceId = pWs.id,
                    name = "Cash Wallet",
                    accountType = "CASH",
                    balancePaise = openingCashPaise,
                    openingBalancePaise = openingCashPaise
                )
                dao.upsertAccount(bankAcc)
                dao.upsertAccount(cashAcc)

                if (monthlySalaryPaise > 0L) {
                    val salDate = ApexDate.ofClamped(today.year, today.month, salaryDay.coerceIn(1, 28))
                    dao.upsertIncome(
                        IncomeRecordEntity(
                            workspaceId = pWs.id,
                            sourceName = "Monthly Salary",
                            category = "Salary",
                            expectedAmountPaise = monthlySalaryPaise,
                            actualAmountPaise = 0L,
                            expectedDateIso = salDate.toIsoString(),
                            isRecurring = true,
                            frequency = "MONTHLY",
                            status = "EXPECTED",
                            destinationAccountId = bankAcc.id
                        )
                    )
                }

                dao.insertAuditLog(
                    AuditLogEntity(
                        workspaceId = pWs.id,
                        action = "CREATE",
                        entityType = "WORKSPACE",
                        entityId = pWs.id,
                        summary = "Initialized Personal Workspace '${pWs.name}'"
                    )
                )
            }

            if (setupBusiness) {
                val bWs = WorkspaceEntity(
                    name = businessName.ifBlank { "My Business" },
                    type = "BUSINESS",
                    currencyCode = currencyCode,
                    gstin = businessGstin,
                    upiId = businessUpiId,
                    invoicePrefix = "INV"
                )
                dao.upsertWorkspace(bWs)
                if (primaryWorkspaceId.isEmpty()) primaryWorkspaceId = bWs.id

                dao.upsertAccount(
                    FinancialAccountEntity(
                        workspaceId = bWs.id,
                        name = "Business Current A/C",
                        accountType = "CURRENT",
                        balancePaise = if (setupPersonal) 0L else openingBankPaise,
                        openingBalancePaise = if (setupPersonal) 0L else openingBankPaise
                    )
                )
                dao.upsertAccount(
                    FinancialAccountEntity(
                        workspaceId = bWs.id,
                        name = "Shop Cash Counter",
                        accountType = "CASH",
                        balancePaise = if (setupPersonal) 0L else openingCashPaise,
                        openingBalancePaise = if (setupPersonal) 0L else openingCashPaise
                    )
                )
                dao.upsertStaff(
                    StaffMemberEntity(
                        workspaceId = bWs.id,
                        name = "Business Owner",
                        emailOrPhone = "Primary Account",
                        role = "OWNER"
                    )
                )
                dao.insertAuditLog(
                    AuditLogEntity(
                        workspaceId = bWs.id,
                        action = "CREATE",
                        entityType = "WORKSPACE",
                        entityId = bWs.id,
                        summary = "Initialized Business Workspace '${bWs.name}'"
                    )
                )
            }
        }
        return primaryWorkspaceId
    }

    suspend fun createWorkspace(workspace: WorkspaceEntity): String {
        db.withTransaction {
            dao.upsertWorkspace(workspace)
            dao.upsertAccount(
                FinancialAccountEntity(
                    workspaceId = workspace.id,
                    name = if (workspace.type == "BUSINESS") "Business Bank" else "Primary Bank",
                    accountType = if (workspace.type == "BUSINESS") "CURRENT" else "SAVINGS",
                    balancePaise = 0L
                )
            )
            dao.upsertAccount(
                FinancialAccountEntity(
                    workspaceId = workspace.id,
                    name = "Cash",
                    accountType = "CASH",
                    balancePaise = 0L
                )
            )
            if (workspace.type == "BUSINESS") {
                dao.upsertStaff(
                    StaffMemberEntity(
                        workspaceId = workspace.id,
                        name = workspace.ownerName.ifBlank { "Owner" },
                        emailOrPhone = workspace.phone.ifBlank { workspace.email },
                        role = "OWNER"
                    )
                )
            }
            enqueueOutbox(workspace.id, "WORKSPACE", workspace.id, "UPSERT", "{\"name\":\"${workspace.name}\"}")
        }
        return workspace.id
    }

    suspend fun updateWorkspace(workspace: WorkspaceEntity) {
        db.withTransaction {
            dao.upsertWorkspace(workspace.copy(updatedAt = System.currentTimeMillis()))
            enqueueOutbox(workspace.id, "WORKSPACE", workspace.id, "UPSERT", "{\"name\":\"${workspace.name}\"}")
        }
    }

    // ==========================================
    // Financial Accounts & Double-Entry Transfers
    // ==========================================

    suspend fun saveAccount(account: FinancialAccountEntity) {
        db.withTransaction {
            dao.upsertAccount(account)
            enqueueOutbox(account.workspaceId, "ACCOUNT", account.id, "UPSERT", "{\"name\":\"${account.name}\"}")
        }
    }

    suspend fun transferBetweenAccounts(
        workspaceId: String,
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        dateIso: String,
        notes: String
    ) {
        if (amountPaise <= 0L || fromAccountId == toAccountId) return
        db.withTransaction {
            val fromAcc = dao.getAccountById(fromAccountId) ?: return@withTransaction
            val toAcc = dao.getAccountById(toAccountId) ?: return@withTransaction
            val isCcRepayment = toAcc.accountType == "CREDIT_CARD"

            // Debit from source; credit destination (for credit card, repayment reduces negative/liability balance)
            dao.adjustAccountBalance(fromAccountId, -amountPaise)
            if (isCcRepayment) {
                dao.adjustAccountBalance(toAccountId, -amountPaise)
            } else {
                dao.adjustAccountBalance(toAccountId, amountPaise)
            }

            val tx = TransactionEntity(
                workspaceId = workspaceId,
                title = if (isCcRepayment) "Card Repayment: ${toAcc.name}" else "Transfer: ${fromAcc.name} -> ${toAcc.name}",
                category = if (isCcRepayment) "Credit Card Payment" else "Transfer",
                type = if (isCcRepayment) "CC_REPAYMENT" else "TRANSFER",
                amountPaise = amountPaise,
                dateIso = dateIso,
                accountId = fromAccountId,
                toAccountId = toAccountId,
                notes = notes
            )
            dao.upsertTransaction(tx)

            val journal = AccountingEngine.recordAccountTransfer(
                date = ApexDate.parseIso(dateIso),
                refId = tx.id,
                amountPaise = amountPaise,
                fromAccountName = fromAcc.name,
                toAccountName = toAcc.name,
                isCreditCardRepayment = isCcRepayment
            )
            persistJournal(workspaceId, journal)
            enqueueOutbox(workspaceId, "TRANSFER", tx.id, "UPSERT", "{\"amount\":$amountPaise}")
        }
    }

    // ==========================================
    // Personal Finance: Income, Expenses, Bills
    // ==========================================

    suspend fun recordExpense(
        workspaceId: String,
        title: String,
        category: String,
        amountPaise: Long,
        dateIso: String,
        accountId: String?,
        paymentMethod: String,
        merchant: String = "",
        notes: String = "",
        isBusiness: Boolean = false
    ) {
        if (amountPaise <= 0L) return
        db.withTransaction {
            val account = accountId?.let { dao.getAccountById(it) }
            val isCreditCard = account?.accountType == "CREDIT_CARD"

            if (account != null) {
                // For credit cards, spending increases outstanding liability balance
                val delta = if (isCreditCard) amountPaise else -amountPaise
                dao.adjustAccountBalance(account.id, delta)
            }

            val tx = TransactionEntity(
                workspaceId = workspaceId,
                title = title,
                category = category,
                type = if (isBusiness) "BUSINESS_EXPENSE" else "EXPENSE",
                amountPaise = amountPaise,
                dateIso = dateIso,
                accountId = accountId,
                paymentMethod = paymentMethod,
                merchant = merchant,
                notes = notes
            )
            dao.upsertTransaction(tx)

            val journal = AccountingEngine.recordExpense(
                date = ApexDate.parseIso(dateIso),
                refId = tx.id,
                amountPaise = amountPaise,
                narration = "$title ($category)",
                isCreditCard = isCreditCard,
                isBusiness = isBusiness
            )
            persistJournal(workspaceId, journal)
            enqueueOutbox(workspaceId, "EXPENSE", tx.id, "UPSERT", "{\"amount\":$amountPaise}")
        }
    }

    suspend fun saveIncome(income: IncomeRecordEntity, receiveImmediately: Boolean) {
        db.withTransaction {
            val finalRecord = if (receiveImmediately) {
                val amt = if (income.actualAmountPaise > 0L) income.actualAmountPaise else income.expectedAmountPaise
                income.copy(
                    actualAmountPaise = amt,
                    receivedDateIso = income.receivedDateIso ?: income.expectedDateIso,
                    status = "RECEIVED"
                )
            } else {
                income
            }
            dao.upsertIncome(finalRecord)

            if (receiveImmediately && finalRecord.actualAmountPaise > 0L) {
                finalRecord.destinationAccountId?.let { accId ->
                    dao.adjustAccountBalance(accId, finalRecord.actualAmountPaise)
                }
                val tx = TransactionEntity(
                    workspaceId = finalRecord.workspaceId,
                    title = finalRecord.sourceName,
                    category = finalRecord.category,
                    type = "INCOME",
                    amountPaise = finalRecord.actualAmountPaise,
                    dateIso = finalRecord.receivedDateIso ?: finalRecord.expectedDateIso,
                    accountId = finalRecord.destinationAccountId,
                    notes = finalRecord.notes
                )
                dao.upsertTransaction(tx)
                val acc = finalRecord.destinationAccountId?.let { dao.getAccountById(it) }
                persistJournal(
                    finalRecord.workspaceId,
                    AccountingEngine.recordIncome(
                        date = ApexDate.parseIso(tx.dateIso),
                        refId = tx.id,
                        amountPaise = finalRecord.actualAmountPaise,
                        narration = "Income: ${finalRecord.sourceName}",
                        toCash = acc?.accountType == "CASH"
                    )
                )
            }
            enqueueOutbox(finalRecord.workspaceId, "INCOME", finalRecord.id, "UPSERT", "{\"amount\":${finalRecord.expectedAmountPaise}}")
        }
    }

    suspend fun markIncomeReceived(income: IncomeRecordEntity, actualAmountPaise: Long, dateIso: String, accountId: String?) {
        if (income.status == "RECEIVED") return
        val effectiveAmt = actualAmountPaise.coerceAtLeast(1L)
        db.withTransaction {
            dao.upsertIncome(
                income.copy(
                    actualAmountPaise = effectiveAmt,
                    receivedDateIso = dateIso,
                    destinationAccountId = accountId ?: income.destinationAccountId,
                    status = "RECEIVED",
                    updatedAt = System.currentTimeMillis()
                )
            )
            val destId = accountId ?: income.destinationAccountId
            if (destId != null) {
                dao.adjustAccountBalance(destId, effectiveAmt)
            }
            val tx = TransactionEntity(
                workspaceId = income.workspaceId,
                title = income.sourceName,
                category = income.category,
                type = "INCOME",
                amountPaise = effectiveAmt,
                dateIso = dateIso,
                accountId = destId
            )
            dao.upsertTransaction(tx)
            persistJournal(
                income.workspaceId,
                AccountingEngine.recordIncome(
                    date = ApexDate.parseIso(dateIso),
                    refId = tx.id,
                    amountPaise = effectiveAmt,
                    narration = "Received: ${income.sourceName}"
                )
            )
        }
    }

    suspend fun saveBillerRule(rule: BillerRuleEntity) {
        db.withTransaction {
            dao.upsertBillerRule(rule)
            enqueueOutbox(rule.workspaceId, "BILLER_RULE", rule.id, "UPSERT", "{\"name\":\"${rule.name}\"}")
        }
    }

    suspend fun saveBillOccurrence(bill: BillOccurrenceEntity) {
        db.withTransaction {
            dao.upsertBill(bill)
            enqueueOutbox(bill.workspaceId, "BILL", bill.id, "UPSERT", "{\"title\":\"${bill.title}\"}")
        }
    }

    /**
     * Atomically records a full or partial bill payment, updates the linked account,
     * posts balanced double-entry journal, and prevents double-counting.
     */
    suspend fun payBill(
        bill: BillOccurrenceEntity,
        payAmountPaise: Long,
        accountId: String?,
        paymentMethod: String,
        paidDateIso: String,
        referenceNo: String = "",
        lateFeePaise: Long = 0L
    ) {
        if (payAmountPaise <= 0L) return
        db.withTransaction {
            val totalOutflow = payAmountPaise + lateFeePaise
            val newPaid = bill.paidAmountPaise + payAmountPaise
            val newStatus = if (newPaid >= bill.amountPaise) "PAID" else "PARTIALLY_PAID"

            dao.upsertBill(
                bill.copy(
                    paidAmountPaise = newPaid,
                    lateFeePaise = bill.lateFeePaise + lateFeePaise,
                    status = newStatus,
                    linkedAccountId = accountId ?: bill.linkedAccountId,
                    paymentMethod = paymentMethod,
                    referenceNo = referenceNo.ifBlank { bill.referenceNo },
                    paidDateIso = paidDateIso,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val payAcc = (accountId ?: bill.linkedAccountId)?.let { dao.getAccountById(it) }
            val isCc = payAcc?.accountType == "CREDIT_CARD"
            if (payAcc != null) {
                dao.adjustAccountBalance(payAcc.id, if (isCc) totalOutflow else -totalOutflow)
            }

            val tx = TransactionEntity(
                workspaceId = bill.workspaceId,
                title = "Bill Paid: ${bill.title}",
                category = bill.category,
                type = "BILL_PAYMENT",
                amountPaise = totalOutflow,
                dateIso = paidDateIso,
                accountId = payAcc?.id,
                paymentMethod = paymentMethod,
                referenceNo = referenceNo
            )
            dao.upsertTransaction(tx)

            persistJournal(
                bill.workspaceId,
                AccountingEngine.recordExpense(
                    date = ApexDate.parseIso(paidDateIso),
                    refId = tx.id,
                    amountPaise = totalOutflow,
                    narration = "Bill Payment: ${bill.title}",
                    isCreditCard = isCc
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    workspaceId = bill.workspaceId,
                    action = "PAY_BILL",
                    entityType = "BILL",
                    entityId = bill.id,
                    summary = "Paid ${bill.title} (${newStatus})"
                )
            )
        }
    }

    suspend fun skipOrCancelBill(bill: BillOccurrenceEntity, status: String) {
        db.withTransaction {
            dao.upsertBill(bill.copy(status = status, updatedAt = System.currentTimeMillis()))
        }
    }

    // ==========================================
    // Budgets, Savings Goals & Loans
    // ==========================================

    suspend fun saveBudget(budget: BudgetEntity) = dao.upsertBudget(budget)
    suspend fun deleteBudget(id: String) = dao.deleteBudget(id)

    suspend fun saveSavingsGoal(goal: SavingsGoalEntity) = dao.upsertSavingsGoal(goal)

    suspend fun contributeToSavingsGoal(
        goal: SavingsGoalEntity,
        amountPaise: Long,
        fromAccountId: String?,
        dateIso: String
    ) {
        if (amountPaise <= 0L) return
        db.withTransaction {
            dao.upsertSavingsGoal(
                goal.copy(
                    savedAmountPaise = goal.savedAmountPaise + amountPaise,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (fromAccountId != null) {
                dao.adjustAccountBalance(fromAccountId, -amountPaise)
                val fromAcc = dao.getAccountById(fromAccountId)
                // Savings transfer is NOT an expense
                val tx = TransactionEntity(
                    workspaceId = goal.workspaceId,
                    title = "Savings: ${goal.name}",
                    category = "Savings Goal",
                    type = "SAVINGS_TRANSFER",
                    amountPaise = amountPaise,
                    dateIso = dateIso,
                    accountId = fromAccountId
                )
                dao.upsertTransaction(tx)
                persistJournal(
                    goal.workspaceId,
                    AccountingEngine.recordAccountTransfer(
                        date = ApexDate.parseIso(dateIso),
                        refId = tx.id,
                        amountPaise = amountPaise,
                        fromAccountName = fromAcc?.name ?: "Account",
                        toAccountName = "Goal: ${goal.name}"
                    )
                )
            }
        }
    }

    suspend fun saveLoan(loan: LoanEntity, createRecurringEmiRule: Boolean = true) {
        val computedEmi = if (loan.emiAmountPaise > 0L) loan.emiAmountPaise else {
            LoanCalculator.calculateEmiPaise(loan.principalPaise, loan.annualInterestRate, loan.tenureMonths)
        }
        val finalLoan = loan.copy(emiAmountPaise = computedEmi)
        db.withTransaction {
            dao.upsertLoan(finalLoan)
            if (createRecurringEmiRule && !finalLoan.isClosed) {
                dao.upsertBillerRule(
                    BillerRuleEntity(
                        id = "emi_${finalLoan.id}",
                        workspaceId = finalLoan.workspaceId,
                        name = "${finalLoan.name} EMI",
                        category = "Loan EMI",
                        defaultAmountPaise = computedEmi,
                        frequency = "MONTHLY",
                        dayOfMonth = finalLoan.emiDueDay.coerceIn(1, 28),
                        startDateIso = finalLoan.startDateIso,
                        maxOccurrences = (finalLoan.tenureMonths - finalLoan.paidInstallments).coerceAtLeast(1),
                        linkedAccountId = finalLoan.linkedAccountId,
                        isEmi = true,
                        notes = "Lender: ${finalLoan.lender}"
                    )
                )
            }
        }
    }

    suspend fun recordLoanPayment(loan: LoanEntity, amountPaise: Long, isPrepayment: Boolean, accountId: String?, dateIso: String) {
        if (amountPaise <= 0L) return
        db.withTransaction {
            val newOutstanding = (loan.outstandingPrincipalPaise - amountPaise).coerceAtLeast(0L)
            val newPaidInstallments = if (isPrepayment) loan.paidInstallments else loan.paidInstallments + 1
            val isClosed = newOutstanding == 0L || newPaidInstallments >= loan.tenureMonths
            dao.upsertLoan(
                loan.copy(
                    outstandingPrincipalPaise = newOutstanding,
                    paidInstallments = newPaidInstallments,
                    isClosed = isClosed,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (accountId != null) {
                dao.adjustAccountBalance(accountId, -amountPaise)
            }
            val tx = TransactionEntity(
                workspaceId = loan.workspaceId,
                title = if (isPrepayment) "Prepayment: ${loan.name}" else "EMI: ${loan.name}",
                category = "Loan EMI",
                type = "EXPENSE",
                amountPaise = amountPaise,
                dateIso = dateIso,
                accountId = accountId
            )
            dao.upsertTransaction(tx)
            persistJournal(
                loan.workspaceId,
                AccountingEngine.recordExpense(
                    date = ApexDate.parseIso(dateIso),
                    refId = tx.id,
                    amountPaise = amountPaise,
                    narration = tx.title
                )
            )
        }
    }

    // ==========================================
    // Business Workspace: Parties & Digital Khata
    // ==========================================

    suspend fun saveParty(party: PartyEntity) {
        db.withTransaction {
            val existing = dao.getPartyById(party.id)
            val entity = if (existing == null) {
                party.copy(currentBalancePaise = party.openingBalancePaise)
            } else {
                party
            }
            dao.upsertParty(entity)
            enqueueOutbox(entity.workspaceId, "PARTY", entity.id, "UPSERT", "{\"name\":\"${entity.name}\"}")
        }
    }

    /**
     * Records a Digital Khata ledger entry (You Gave / You Got / Purchase Credit / Supplier Payment).
     * Positive balance on Party = Customer owes business (Receivable).
     * Negative balance on Party = Business owes supplier/party (Payable).
     */
    suspend fun recordKhataEntry(
        workspaceId: String,
        partyId: String,
        entryType: String, // YOU_GAVE | YOU_GOT | PURCHASE_CREDIT | SUPPLIER_PAYMENT
        amountPaise: Long,
        dateIso: String,
        dueDateIso: String? = null,
        description: String = "",
        paymentMethod: String = "CASH",
        accountId: String? = null,
        linkedInvoiceId: String? = null
    ) {
        if (amountPaise <= 0L) return
        db.withTransaction {
            val party = dao.getPartyById(partyId) ?: return@withTransaction
            val signedDelta = when (entryType) {
                "YOU_GAVE", "SUPPLIER_PAYMENT" -> amountPaise
                "YOU_GOT", "PURCHASE_CREDIT" -> -amountPaise
                else -> 0L
            }
            val newRunning = party.currentBalancePaise + signedDelta
            dao.upsertParty(party.copy(currentBalancePaise = newRunning, updatedAt = System.currentTimeMillis()))

            val entry = LedgerEntryEntity(
                workspaceId = workspaceId,
                partyId = partyId,
                entryType = entryType,
                amountPaise = amountPaise,
                signedDeltaPaise = signedDelta,
                runningBalancePaise = newRunning,
                dateIso = dateIso,
                dueDateIso = dueDateIso,
                description = description,
                linkedInvoiceId = linkedInvoiceId,
                paymentMethod = paymentMethod,
                accountId = accountId
            )
            dao.insertLedgerEntry(entry)

            // Update cash/bank account & post accounting journal
            when (entryType) {
                "YOU_GOT" -> {
                    accountId?.let { dao.adjustAccountBalance(it, amountPaise) }
                    persistJournal(
                        workspaceId,
                        AccountingEngine.recordCustomerReceipt(
                            date = ApexDate.parseIso(dateIso),
                            refId = entry.id,
                            partyName = party.name,
                            amountPaise = amountPaise
                        )
                    )
                }
                "SUPPLIER_PAYMENT" -> {
                    accountId?.let { dao.adjustAccountBalance(it, -amountPaise) }
                    persistJournal(
                        workspaceId,
                        AccountingEngine.recordExpense(
                            date = ApexDate.parseIso(dateIso),
                            refId = entry.id,
                            amountPaise = amountPaise,
                            narration = "Supplier Payment: ${party.name}",
                            isBusiness = true
                        )
                    )
                }
                "YOU_GAVE" -> {
                    if (linkedInvoiceId == null) {
                        persistJournal(
                            workspaceId,
                            AccountingEngine.recordSalesInvoice(
                                date = ApexDate.parseIso(dateIso),
                                invoiceId = entry.id,
                                invoiceNumber = "KHATA-${entry.id.take(6)}",
                                taxableAmountPaise = amountPaise,
                                taxAmountPaise = 0L
                            )
                        )
                    }
                }
                "PURCHASE_CREDIT" -> {
                    if (linkedInvoiceId == null) {
                        persistJournal(
                            workspaceId,
                            AccountingEngine.recordPurchaseInvoice(
                                date = ApexDate.parseIso(dateIso),
                                refId = entry.id,
                                supplierName = party.name,
                                taxableAmountPaise = amountPaise,
                                taxAmountPaise = 0L
                            )
                        )
                    }
                }
            }
            enqueueOutbox(workspaceId, "LEDGER_ENTRY", entry.id, "UPSERT", "{\"amount\":$amountPaise}")
        }
    }

    // ==========================================
    // Business Workspace: Inventory & Products
    // ==========================================

    suspend fun saveProduct(product: ProductEntity) {
        db.withTransaction {
            val existing = dao.getProductById(product.id)
            val entity = if (existing == null) {
                product.copy(weightedAvgCostPaise = product.purchasePricePaise)
            } else {
                product
            }
            dao.upsertProduct(entity)
            if (existing == null && entity.currentStock > 0.0) {
                dao.insertStockMovement(
                    StockMovementEntity(
                        workspaceId = entity.workspaceId,
                        productId = entity.id,
                        movementType = "OPENING",
                        quantityDelta = entity.currentStock,
                        unitCostPaise = entity.purchasePricePaise,
                        balanceAfter = entity.currentStock,
                        notes = "Opening Stock",
                        dateIso = ApexDate.today().toIsoString()
                    )
                )
            }
        }
    }

    suspend fun adjustStock(
        workspaceId: String,
        productId: String,
        movementType: String,
        quantityDelta: Double,
        unitCostPaise: Long,
        notes: String,
        allowNegativeStock: Boolean = false
    ): Boolean {
        var succeeded = false
        db.withTransaction {
            val product = dao.getProductById(productId) ?: return@withTransaction
            val nextStock = product.currentStock + quantityDelta
            if (!allowNegativeStock && nextStock < 0.0) {
                succeeded = false
                return@withTransaction
            }
            val newAvgCost = if (quantityDelta > 0.0 && unitCostPaise > 0L) {
                AccountingEngine.computeWeightedAverageCostPaise(
                    currentQty = product.currentStock.coerceAtLeast(0.0),
                    currentAvgCostPaise = product.weightedAvgCostPaise.takeIf { it > 0 } ?: product.purchasePricePaise,
                    addedQty = quantityDelta,
                    addedUnitCostPaise = unitCostPaise
                )
            } else {
                product.weightedAvgCostPaise
            }

            dao.upsertProduct(
                product.copy(
                    currentStock = nextStock,
                    weightedAvgCostPaise = newAvgCost,
                    updatedAt = System.currentTimeMillis()
                )
            )
            dao.insertStockMovement(
                StockMovementEntity(
                    workspaceId = workspaceId,
                    productId = productId,
                    movementType = movementType,
                    quantityDelta = quantityDelta,
                    unitCostPaise = unitCostPaise,
                    balanceAfter = nextStock,
                    notes = notes,
                    dateIso = ApexDate.today().toIsoString()
                )
            )
            succeeded = true
        }
        return succeeded
    }

    // ==========================================
    // Business Workspace: GST Sales & Purchase Invoicing
    // ==========================================

    suspend fun createInvoice(
        workspaceId: String,
        partyId: String,
        documentType: String, // SALES_INVOICE | QUOTATION | PURCHASE_INVOICE
        invoiceDateIso: String,
        dueDateIso: String,
        isGstEnabled: Boolean,
        isInterState: Boolean,
        lineInputs: List<Pair<String?, InvoiceLineInput>>, // productId to line input
        discountPaise: Long = 0L,
        shippingPaise: Long = 0L,
        initialPaidPaise: Long = 0L,
        accountId: String? = null,
        templateStyle: String = "MODERN_BLUE",
        notes: String = ""
    ): InvoiceEntity? {
        if (lineInputs.isEmpty()) return null
        var created: InvoiceEntity? = null

        db.withTransaction {
            val ws = dao.getWorkspaceById(workspaceId) ?: return@withTransaction
            val party = dao.getPartyById(partyId) ?: return@withTransaction

            val prefix = when (documentType) {
                "QUOTATION" -> "QTN"
                "PURCHASE_INVOICE" -> "PUR"
                else -> ws.invoicePrefix.ifBlank { "INV" }
            }
            val seq = ws.nextInvoiceSeq
            val invoiceNumber = "%s-%04d".format(prefix, seq)
            dao.upsertWorkspace(ws.copy(nextInvoiceSeq = seq + 1))

            val computed = GstCalculator.calculateInvoice(
                items = lineInputs.map { it.second },
                isGstEnabled = isGstEnabled,
                isInterState = isInterState,
                invoiceDiscountPaise = discountPaise,
                shippingPaise = shippingPaise
            )

            val paidClamped = initialPaidPaise.coerceIn(0L, computed.grandTotalPaise)
            val status = when {
                documentType == "QUOTATION" -> "DRAFT"
                paidClamped >= computed.grandTotalPaise -> "PAID"
                paidClamped > 0L -> "PARTIALLY_PAID"
                else -> "ISSUED"
            }

            val invoice = InvoiceEntity(
                workspaceId = workspaceId,
                partyId = party.id,
                partyName = party.name,
                partyGstin = party.gstin,
                documentType = documentType,
                invoiceNumber = invoiceNumber,
                invoiceDateIso = invoiceDateIso,
                dueDateIso = dueDateIso,
                isGstEnabled = isGstEnabled,
                isInterState = isInterState,
                subtotalTaxablePaise = computed.subtotalTaxablePaise,
                discountPaise = computed.totalDiscountPaise,
                cgstPaise = computed.totalCgstPaise,
                sgstPaise = computed.totalSgstPaise,
                igstPaise = computed.totalIgstPaise,
                shippingPaise = shippingPaise,
                roundOffPaise = computed.roundOffPaise,
                grandTotalPaise = computed.grandTotalPaise,
                paidAmountPaise = paidClamped,
                status = status,
                templateStyle = templateStyle,
                notes = notes
            )
            dao.upsertInvoice(invoice)

            var totalCogs = 0L
            val itemEntities = computed.lines.mapIndexed { idx, line ->
                val prodId = lineInputs[idx].first
                if (prodId != null && documentType != "QUOTATION") {
                    val product = dao.getProductById(prodId)
                    if (product != null) {
                        if (documentType == "SALES_INVOICE") {
                            val unitCost = product.weightedAvgCostPaise.takeIf { it > 0 } ?: product.purchasePricePaise
                            totalCogs += (unitCost * line.input.quantity).toLong()
                            val nextStock = (product.currentStock - line.input.quantity).coerceAtLeast(0.0)
                            dao.upsertProduct(product.copy(currentStock = nextStock))
                            dao.insertStockMovement(
                                StockMovementEntity(
                                    workspaceId = workspaceId,
                                    productId = prodId,
                                    movementType = "SALE",
                                    quantityDelta = -line.input.quantity,
                                    unitCostPaise = unitCost,
                                    balanceAfter = nextStock,
                                    referenceId = invoice.id,
                                    notes = "Invoice $invoiceNumber",
                                    dateIso = invoiceDateIso
                                )
                            )
                        } else if (documentType == "PURCHASE_INVOICE") {
                            val newAvg = AccountingEngine.computeWeightedAverageCostPaise(
                                product.currentStock,
                                product.weightedAvgCostPaise.takeIf { it > 0 } ?: product.purchasePricePaise,
                                line.input.quantity,
                                line.input.ratePaise
                            )
                            val nextStock = product.currentStock + line.input.quantity
                            dao.upsertProduct(product.copy(currentStock = nextStock, weightedAvgCostPaise = newAvg))
                            dao.insertStockMovement(
                                StockMovementEntity(
                                    workspaceId = workspaceId,
                                    productId = prodId,
                                    movementType = "PURCHASE",
                                    quantityDelta = line.input.quantity,
                                    unitCostPaise = line.input.ratePaise,
                                    balanceAfter = nextStock,
                                    referenceId = invoice.id,
                                    notes = "Purchase $invoiceNumber",
                                    dateIso = invoiceDateIso
                                )
                            )
                        }
                    }
                }

                InvoiceItemEntity(
                    invoiceId = invoice.id,
                    productId = prodId,
                    itemName = line.input.name,
                    hsnCode = line.input.hsnCode,
                    quantity = line.input.quantity,
                    unit = line.input.unit,
                    ratePaise = line.input.ratePaise,
                    discountPercent = line.input.discountPercent,
                    gstRatePercent = line.input.gstRatePercent,
                    taxablePaise = line.taxablePaise,
                    cgstPaise = line.cgstPaise,
                    sgstPaise = line.sgstPaise,
                    igstPaise = line.igstPaise,
                    lineTotalPaise = line.lineTotalPaise
                )
            }
            dao.insertInvoiceItems(itemEntities)

            // Automatically update Party Ledger & Double-Entry Accounting (excluding Draft Quotations)
            if (documentType == "SALES_INVOICE") {
                val taxTotal = computed.totalCgstPaise + computed.totalSgstPaise + computed.totalIgstPaise
                val newPartyBal = party.currentBalancePaise + computed.grandTotalPaise - paidClamped
                dao.upsertParty(party.copy(currentBalancePaise = newPartyBal, updatedAt = System.currentTimeMillis()))

                dao.insertLedgerEntry(
                    LedgerEntryEntity(
                        workspaceId = workspaceId,
                        partyId = party.id,
                        entryType = "YOU_GAVE",
                        amountPaise = computed.grandTotalPaise,
                        signedDeltaPaise = computed.grandTotalPaise,
                        runningBalancePaise = party.currentBalancePaise + computed.grandTotalPaise,
                        dateIso = invoiceDateIso,
                        dueDateIso = dueDateIso,
                        description = "Sales Invoice $invoiceNumber",
                        linkedInvoiceId = invoice.id
                    )
                )

                persistJournal(
                    workspaceId,
                    AccountingEngine.recordSalesInvoice(
                        date = ApexDate.parseIso(invoiceDateIso),
                        invoiceId = invoice.id,
                        invoiceNumber = invoiceNumber,
                        taxableAmountPaise = computed.subtotalTaxablePaise,
                        taxAmountPaise = taxTotal,
                        cogsPaise = totalCogs
                    )
                )

                if (paidClamped > 0L) {
                    dao.insertLedgerEntry(
                        LedgerEntryEntity(
                            workspaceId = workspaceId,
                            partyId = party.id,
                            entryType = "YOU_GOT",
                            amountPaise = paidClamped,
                            signedDeltaPaise = -paidClamped,
                            runningBalancePaise = newPartyBal,
                            dateIso = invoiceDateIso,
                            description = "Payment against $invoiceNumber",
                            linkedInvoiceId = invoice.id,
                            accountId = accountId
                        )
                    )
                    accountId?.let { dao.adjustAccountBalance(it, paidClamped) }
                    persistJournal(
                        workspaceId,
                        AccountingEngine.recordCustomerReceipt(
                            date = ApexDate.parseIso(invoiceDateIso),
                            refId = invoice.id,
                            partyName = party.name,
                            amountPaise = paidClamped
                        )
                    )
                }
            } else if (documentType == "PURCHASE_INVOICE") {
                val taxTotal = computed.totalCgstPaise + computed.totalSgstPaise + computed.totalIgstPaise
                val newPartyBal = party.currentBalancePaise - computed.grandTotalPaise + paidClamped
                dao.upsertParty(party.copy(currentBalancePaise = newPartyBal, updatedAt = System.currentTimeMillis()))
                dao.insertLedgerEntry(
                    LedgerEntryEntity(
                        workspaceId = workspaceId,
                        partyId = party.id,
                        entryType = "PURCHASE_CREDIT",
                        amountPaise = computed.grandTotalPaise,
                        signedDeltaPaise = -computed.grandTotalPaise,
                        runningBalancePaise = party.currentBalancePaise - computed.grandTotalPaise,
                        dateIso = invoiceDateIso,
                        dueDateIso = dueDateIso,
                        description = "Purchase Invoice $invoiceNumber",
                        linkedInvoiceId = invoice.id
                    )
                )
                persistJournal(
                    workspaceId,
                    AccountingEngine.recordPurchaseInvoice(
                        date = ApexDate.parseIso(invoiceDateIso),
                        refId = invoice.id,
                        supplierName = party.name,
                        taxableAmountPaise = computed.subtotalTaxablePaise,
                        taxAmountPaise = taxTotal
                    )
                )
                if (paidClamped > 0L) {
                    accountId?.let { dao.adjustAccountBalance(it, -paidClamped) }
                }
            }

            enqueueOutbox(workspaceId, "INVOICE", invoice.id, "UPSERT", "{\"number\":\"$invoiceNumber\"}")
            created = invoice
        }

        return created
    }

    suspend fun recordInvoicePayment(
        invoice: InvoiceEntity,
        amountPaise: Long,
        accountId: String?,
        dateIso: String,
        paymentMethod: String = "UPI"
    ) {
        if (amountPaise <= 0L || invoice.status == "CANCELLED") return
        db.withTransaction {
            val newPaid = (invoice.paidAmountPaise + amountPaise).coerceAtMost(invoice.grandTotalPaise)
            val newStatus = if (newPaid >= invoice.grandTotalPaise) "PAID" else "PARTIALLY_PAID"
            dao.upsertInvoice(invoice.copy(paidAmountPaise = newPaid, status = newStatus, updatedAt = System.currentTimeMillis()))

            val party = dao.getPartyById(invoice.partyId)
            if (party != null) {
                val isSales = invoice.documentType == "SALES_INVOICE"
                val delta = if (isSales) -amountPaise else amountPaise
                val nextBal = party.currentBalancePaise + delta
                dao.upsertParty(party.copy(currentBalancePaise = nextBal, updatedAt = System.currentTimeMillis()))
                dao.insertLedgerEntry(
                    LedgerEntryEntity(
                        workspaceId = invoice.workspaceId,
                        partyId = party.id,
                        entryType = if (isSales) "YOU_GOT" else "SUPPLIER_PAYMENT",
                        amountPaise = amountPaise,
                        signedDeltaPaise = delta,
                        runningBalancePaise = nextBal,
                        dateIso = dateIso,
                        description = "Payment for ${invoice.invoiceNumber}",
                        linkedInvoiceId = invoice.id,
                        paymentMethod = paymentMethod,
                        accountId = accountId
                    )
                )
                if (isSales) {
                    accountId?.let { dao.adjustAccountBalance(it, amountPaise) }
                    persistJournal(
                        invoice.workspaceId,
                        AccountingEngine.recordCustomerReceipt(
                            date = ApexDate.parseIso(dateIso),
                            refId = invoice.id,
                            partyName = party.name,
                            amountPaise = amountPaise
                        )
                    )
                } else {
                    accountId?.let { dao.adjustAccountBalance(it, -amountPaise) }
                }
            }
        }
    }

    suspend fun cancelInvoice(invoice: InvoiceEntity) {
        if (invoice.status == "CANCELLED") return
        db.withTransaction {
            dao.upsertInvoice(invoice.copy(status = "CANCELLED", updatedAt = System.currentTimeMillis()))
            val unpaidBalance = (invoice.grandTotalPaise - invoice.paidAmountPaise).coerceAtLeast(0L)
            if (unpaidBalance > 0L && invoice.documentType == "SALES_INVOICE") {
                val party = dao.getPartyById(invoice.partyId)
                if (party != null) {
                    val nextBal = party.currentBalancePaise - unpaidBalance
                    dao.upsertParty(party.copy(currentBalancePaise = nextBal))
                    dao.insertLedgerEntry(
                        LedgerEntryEntity(
                            workspaceId = invoice.workspaceId,
                            partyId = party.id,
                            entryType = "ADJUSTMENT",
                            amountPaise = unpaidBalance,
                            signedDeltaPaise = -unpaidBalance,
                            runningBalancePaise = nextBal,
                            dateIso = ApexDate.today().toIsoString(),
                            description = "Cancelled ${invoice.invoiceNumber}",
                            linkedInvoiceId = invoice.id
                        )
                    )
                }
            }
            dao.insertAuditLog(
                AuditLogEntity(
                    workspaceId = invoice.workspaceId,
                    action = "CANCEL_INVOICE",
                    entityType = "INVOICE",
                    entityId = invoice.id,
                    summary = "Cancelled invoice ${invoice.invoiceNumber}"
                )
            )
        }
    }

    // Forecast Scenarios & Staff
    suspend fun saveForecastScenario(scenario: ForecastScenarioEntity) = dao.upsertForecastScenario(scenario)
    suspend fun deleteForecastScenario(id: String) = dao.deleteForecastScenario(id)
    suspend fun saveStaff(staff: StaffMemberEntity) = dao.upsertStaff(staff)
    suspend fun deleteStaff(id: String) = dao.deleteStaff(id)
    suspend fun getPendingOutbox(): List<SyncOutboxEntity> = dao.getPendingOutbox()
    suspend fun markOutboxStatus(id: String, status: String) = dao.updateOutboxStatus(id, status)

    private suspend fun persistJournal(workspaceId: String, spec: JournalEntrySpec) {
        AccountingEngine.verifyBalanced(spec)
        val entry = JournalEntryEntity(
            workspaceId = workspaceId,
            dateIso = spec.entryDate.toIsoString(),
            referenceType = spec.referenceType,
            referenceId = spec.referenceId,
            narration = spec.narration,
            totalAmountPaise = spec.totalDebitPaise
        )
        dao.insertJournalEntry(entry)
        dao.insertJournalLines(
            spec.lines.map { line ->
                JournalLineEntity(
                    journalEntryId = entry.id,
                    workspaceId = workspaceId,
                    accountCode = line.accountCode,
                    accountName = line.accountName,
                    accountClass = line.accountClass.name,
                    debitPaise = line.debitPaise,
                    creditPaise = line.creditPaise
                )
            }
        )
    }

    private suspend fun enqueueOutbox(
        workspaceId: String,
        entityType: String,
        entityId: String,
        operation: String,
        payloadJson: String
    ) {
        dao.insertOutbox(
            SyncOutboxEntity(
                workspaceId = workspaceId,
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = payloadJson
            )
        )
    }
}
