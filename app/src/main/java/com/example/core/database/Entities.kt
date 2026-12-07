package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

fun newGuid(): String = UUID.randomUUID().toString()

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String = newGuid(),
    val name: String,
    val type: String, // PERSONAL | BUSINESS
    val currencyCode: String = "INR",
    val timezone: String = "Asia/Kolkata",
    val ownerName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val gstin: String = "",
    val pan: String = "",
    val stateName: String = "Maharashtra",
    val stateCode: String = "27",
    val upiId: String = "",
    val bankDetails: String = "",
    val invoicePrefix: String = "INV",
    val nextInvoiceSeq: Int = 1,
    val invoiceTerms: String = "Payment due within 15 days. Thank you for your business.",
    val salaryCreditDay: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val serverVersion: Long = 0L,
    val syncStatus: String = "PENDING",
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "financial_accounts",
    indices = [Index(value = ["workspaceId"])]
)
data class FinancialAccountEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val bankName: String = "",
    val accountType: String, // CASH | SAVINGS | CURRENT | CREDIT_CARD | WALLET | UPI_BANK | FD | INVESTMENT | LOAN
    val balancePaise: Long = 0L,
    val openingBalancePaise: Long = 0L,
    val creditLimitPaise: Long = 0L,
    val billingDay: Int = 1,
    val dueDay: Int = 18,
    val maskedRef: String = "",
    val includeInNetWorth: Boolean = true,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "biller_rules",
    indices = [Index(value = ["workspaceId"])]
)
data class BillerRuleEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val category: String,
    val consumerNumber: String = "",
    val defaultAmountPaise: Long,
    val isVariable: Boolean = false,
    val estimationMode: String = "FIXED", // FIXED | PREVIOUS_BILL | AVERAGE_RECENT | USER_FORECAST
    val frequency: String = "MONTHLY",
    val intervalCount: Int = 1,
    val dayOfMonth: Int = 5,
    val startDateIso: String,
    val endDateIso: String? = null,
    val maxOccurrences: Int? = null,
    val weekendAdjustment: String = "NONE",
    val linkedAccountId: String? = null,
    val paymentMethod: String = "UPI",
    val reminderDaysBefore: Int = 3,
    val isAutoDebit: Boolean = false,
    val priority: String = "NORMAL", // HIGH | NORMAL | LOW
    val isPaused: Boolean = false,
    val isCancelled: Boolean = false,
    val isSubscription: Boolean = false,
    val isEmi: Boolean = false,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "bill_occurrences",
    indices = [Index(value = ["workspaceId", "dueDateIso"]), Index(value = ["occurrenceKey"], unique = true)]
)
data class BillOccurrenceEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val billerRuleId: String? = null,
    val occurrenceKey: String = newGuid(),
    val title: String,
    val category: String,
    val dueDateIso: String,
    val amountPaise: Long,
    val paidAmountPaise: Long = 0L,
    val lateFeePaise: Long = 0L,
    val discountPaise: Long = 0L,
    val status: String = "UPCOMING", // UPCOMING | PENDING | PARTIALLY_PAID | PAID | OVERDUE | SKIPPED | CANCELLED
    val isEstimated: Boolean = false,
    val priority: String = "NORMAL",
    val linkedAccountId: String? = null,
    val paymentMethod: String = "UPI",
    val referenceNo: String = "",
    val paidDateIso: String? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "income_records",
    indices = [Index(value = ["workspaceId", "expectedDateIso"])]
)
data class IncomeRecordEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val sourceName: String,
    val category: String, // Salary, Freelancing, Rental, Business, Bonus, Interest, etc.
    val expectedAmountPaise: Long,
    val actualAmountPaise: Long = 0L,
    val expectedDateIso: String,
    val receivedDateIso: String? = null,
    val isRecurring: Boolean = false,
    val frequency: String = "MONTHLY",
    val status: String = "EXPECTED", // EXPECTED | CONFIRMED | RECEIVED | PARTIAL | DELAYED
    val isOptional: Boolean = false,
    val destinationAccountId: String? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "financial_transactions",
    indices = [Index(value = ["workspaceId", "dateIso"])]
)
data class TransactionEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val title: String,
    val category: String,
    val type: String, // EXPENSE | INCOME | TRANSFER | BILL_PAYMENT | CC_REPAYMENT | SAVINGS_TRANSFER | BUSINESS_EXPENSE
    val amountPaise: Long,
    val dateIso: String,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val paymentMethod: String = "UPI",
    val merchant: String = "",
    val referenceNo: String = "",
    val notes: String = "",
    val isReversed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["workspaceId"])]
)
data class BudgetEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val category: String, // "ALL" or specific category
    val periodType: String = "MONTHLY", // WEEKLY | MONTHLY | ANNUAL
    val limitAmountPaise: Long,
    val alertThresholdPercent: Int = 80,
    val rolloverEnabled: Boolean = false,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "savings_goals",
    indices = [Index(value = ["workspaceId"])]
)
data class SavingsGoalEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val targetAmountPaise: Long,
    val savedAmountPaise: Long = 0L,
    val monthlyContributionPaise: Long = 0L,
    val targetDateIso: String,
    val priority: String = "HIGH",
    val isEmergencyFund: Boolean = false,
    val linkedAccountId: String? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "loans",
    indices = [Index(value = ["workspaceId"])]
)
data class LoanEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val lender: String,
    val loanType: String = "PERSONAL", // HOME | PERSONAL | VEHICLE | EDUCATION | BUSINESS | CC_EMI | INFORMAL
    val principalPaise: Long,
    val outstandingPrincipalPaise: Long,
    val annualInterestRate: Double,
    val tenureMonths: Int,
    val paidInstallments: Int = 0,
    val emiAmountPaise: Long,
    val emiDueDay: Int = 7,
    val startDateIso: String,
    val linkedAccountId: String? = null,
    val isClosed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "parties",
    indices = [Index(value = ["workspaceId", "partyType"])]
)
data class PartyEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val businessName: String = "",
    val partyType: String, // CUSTOMER | SUPPLIER | BOTH
    val phone: String = "",
    val whatsappNumber: String = "",
    val email: String = "",
    val billingAddress: String = "",
    val gstin: String = "",
    val pan: String = "",
    val openingBalancePaise: Long = 0L, // Positive = receivable from party, Negative = payable to party
    val currentBalancePaise: Long = 0L,
    val creditLimitPaise: Long = 0L,
    val paymentTermsDays: Int = 15,
    val notes: String = "",
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "party_ledger_entries",
    indices = [Index(value = ["workspaceId", "partyId", "dateIso"])]
)
data class LedgerEntryEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val partyId: String,
    val entryType: String, // YOU_GAVE | YOU_GOT | PURCHASE_CREDIT | SUPPLIER_PAYMENT | ADJUSTMENT
    val amountPaise: Long,
    val signedDeltaPaise: Long, // + increases receivable (You Gave), - reduces receivable / increases payable (You Got)
    val runningBalancePaise: Long,
    val dateIso: String,
    val dueDateIso: String? = null,
    val description: String = "",
    val referenceNo: String = "",
    val linkedInvoiceId: String? = null,
    val paymentMethod: String = "CASH",
    val accountId: String? = null,
    val isReversed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "products",
    indices = [Index(value = ["workspaceId"])]
)
data class ProductEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val sku: String = "",
    val barcode: String = "",
    val category: String = "General",
    val unit: String = "Pcs",
    val hsnCode: String = "",
    val gstRatePercent: Double = 18.0,
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val mrpPaise: Long = 0L,
    val currentStock: Double = 0.0,
    val minStockLevel: Double = 5.0,
    val weightedAvgCostPaise: Long = 0L,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "stock_movements",
    indices = [Index(value = ["workspaceId", "productId"])]
)
data class StockMovementEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val productId: String,
    val movementType: String, // OPENING | PURCHASE | SALE | SALES_RETURN | PURCHASE_RETURN | DAMAGED | ADJUSTMENT
    val quantityDelta: Double,
    val unitCostPaise: Long,
    val balanceAfter: Double,
    val referenceId: String? = null,
    val notes: String = "",
    val dateIso: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "invoices",
    indices = [Index(value = ["workspaceId", "invoiceDateIso"])]
)
data class InvoiceEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val partyId: String,
    val partyName: String,
    val partyGstin: String = "",
    val documentType: String = "SALES_INVOICE", // SALES_INVOICE | QUOTATION | PROFORMA | CREDIT_NOTE | PURCHASE_INVOICE
    val invoiceNumber: String,
    val invoiceDateIso: String,
    val dueDateIso: String,
    val isGstEnabled: Boolean = true,
    val isInterState: Boolean = false,
    val subtotalTaxablePaise: Long,
    val discountPaise: Long = 0L,
    val cgstPaise: Long = 0L,
    val sgstPaise: Long = 0L,
    val igstPaise: Long = 0L,
    val shippingPaise: Long = 0L,
    val roundOffPaise: Long = 0L,
    val grandTotalPaise: Long,
    val paidAmountPaise: Long = 0L,
    val status: String = "ISSUED", // DRAFT | ISSUED | PARTIALLY_PAID | PAID | OVERDUE | CANCELLED
    val templateStyle: String = "MODERN_BLUE",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING"
)

@Entity(
    tableName = "invoice_items",
    indices = [Index(value = ["invoiceId"])]
)
data class InvoiceItemEntity(
    @PrimaryKey val id: String = newGuid(),
    val invoiceId: String,
    val productId: String? = null,
    val itemName: String,
    val hsnCode: String = "",
    val quantity: Double,
    val unit: String = "Pcs",
    val ratePaise: Long,
    val discountPercent: Double = 0.0,
    val gstRatePercent: Double = 18.0,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val lineTotalPaise: Long
)

@Entity(
    tableName = "journal_entries",
    indices = [Index(value = ["workspaceId", "dateIso"])]
)
data class JournalEntryEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val dateIso: String,
    val referenceType: String,
    val referenceId: String,
    val narration: String,
    val totalAmountPaise: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "journal_lines",
    indices = [Index(value = ["journalEntryId"]), Index(value = ["workspaceId", "accountCode"])]
)
data class JournalLineEntity(
    @PrimaryKey val id: String = newGuid(),
    val journalEntryId: String,
    val workspaceId: String,
    val accountCode: String,
    val accountName: String,
    val accountClass: String, // ASSET | LIABILITY | EQUITY | INCOME | EXPENSE
    val debitPaise: Long = 0L,
    val creditPaise: Long = 0L
)

@Entity(
    tableName = "forecast_scenarios",
    indices = [Index(value = ["workspaceId"])]
)
data class ForecastScenarioEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val salaryDeltaPaise: Long = 0L,
    val freelanceDeltaPaise: Long = 0L,
    val newEmiPaise: Long = 0L,
    val rentDeltaPaise: Long = 0L,
    val expenseReductionPaise: Long = 0L,
    val extraSavingsPaise: Long = 0L,
    val oneTimePurchasePaise: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "staff_members",
    indices = [Index(value = ["workspaceId"])]
)
data class StaffMemberEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val name: String,
    val emailOrPhone: String,
    val role: String, // OWNER | ADMIN | ACCOUNTANT | SALESPERSON | INVENTORY_MANAGER | VIEWER
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val entityType: String,
    val entityId: String,
    val operation: String, // UPSERT | CANCEL | REVERSE
    val payloadJson: String,
    val idempotencyKey: String = newGuid(),
    val status: String = "PENDING", // PENDING | SYNCED | FAILED
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["workspaceId"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String = newGuid(),
    val workspaceId: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val summary: String,
    val timestamp: Long = System.currentTimeMillis()
)
