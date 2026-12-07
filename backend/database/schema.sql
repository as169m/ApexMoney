-- ApexMoney MySQL 8.0 Production Schema
-- Monetary values stored as BIGINT minor units (paise = 1/100 INR) to guarantee zero floating-point drift.

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS users (
    id CHAR(36) PRIMARY KEY,
    email VARCHAR(191) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    is_email_verified TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_sessions (
    id CHAR(36) PRIMARY KEY,
    user_id CHAR(36) NOT NULL,
    device_id VARCHAR(120) NOT NULL,
    device_name VARCHAR(120) NOT NULL,
    refresh_token_hash CHAR(64) NOT NULL,
    revoked_at TIMESTAMP NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_sessions_user (user_id, revoked_at),
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS workspaces (
    id CHAR(36) PRIMARY KEY,
    owner_user_id CHAR(36) NOT NULL,
    name VARCHAR(150) NOT NULL,
    workspace_type ENUM('PERSONAL', 'BUSINESS') NOT NULL,
    currency_code CHAR(3) NOT NULL DEFAULT 'INR',
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    gstin VARCHAR(20) NULL,
    pan VARCHAR(20) NULL,
    state_code VARCHAR(10) NULL,
    upi_id VARCHAR(120) NULL,
    invoice_prefix VARCHAR(16) NOT NULL DEFAULT 'INV',
    next_invoice_seq INT NOT NULL DEFAULT 1,
    server_version BIGINT NOT NULL DEFAULT 1,
    deleted_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_workspaces_owner (owner_user_id, workspace_type),
    CONSTRAINT fk_workspaces_owner FOREIGN KEY (owner_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS workspace_members (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    role ENUM('OWNER', 'ADMIN', 'ACCOUNTANT', 'SALESPERSON', 'INVENTORY_MANAGER', 'VIEWER') NOT NULL DEFAULT 'VIEWER',
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_workspace_member (workspace_id, user_id),
    CONSTRAINT fk_wm_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT fk_wm_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS financial_accounts (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    name VARCHAR(120) NOT NULL,
    bank_name VARCHAR(120) NULL,
    account_type ENUM('CASH','SAVINGS','CURRENT','CREDIT_CARD','WALLET','UPI_BANK','FD','INVESTMENT','LOAN','OTHER') NOT NULL,
    balance_paise BIGINT NOT NULL DEFAULT 0,
    opening_balance_paise BIGINT NOT NULL DEFAULT 0,
    credit_limit_paise BIGINT NOT NULL DEFAULT 0,
    include_in_net_worth TINYINT(1) NOT NULL DEFAULT 1,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    server_version BIGINT NOT NULL DEFAULT 1,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_accounts_ws (workspace_id, is_active),
    CONSTRAINT fk_accounts_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS biller_rules (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(80) NOT NULL,
    consumer_number VARCHAR(80) NULL,
    default_amount_paise BIGINT NOT NULL,
    is_variable TINYINT(1) NOT NULL DEFAULT 0,
    estimation_mode ENUM('FIXED','PREVIOUS_BILL','AVERAGE_RECENT','USER_FORECAST') NOT NULL DEFAULT 'FIXED',
    frequency VARCHAR(32) NOT NULL DEFAULT 'MONTHLY',
    interval_count INT NOT NULL DEFAULT 1,
    day_of_month TINYINT NOT NULL DEFAULT 5,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    max_occurrences INT NULL,
    weekend_adjustment ENUM('NONE','PREVIOUS_FRIDAY','NEXT_MONDAY') NOT NULL DEFAULT 'NONE',
    is_paused TINYINT(1) NOT NULL DEFAULT 0,
    is_cancelled TINYINT(1) NOT NULL DEFAULT 0,
    is_subscription TINYINT(1) NOT NULL DEFAULT 0,
    is_emi TINYINT(1) NOT NULL DEFAULT 0,
    server_version BIGINT NOT NULL DEFAULT 1,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_billers_ws (workspace_id, is_cancelled),
    CONSTRAINT fk_billers_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS bill_occurrences (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    biller_rule_id CHAR(36) NULL,
    occurrence_key VARCHAR(120) NOT NULL,
    title VARCHAR(160) NOT NULL,
    category VARCHAR(80) NOT NULL,
    due_date DATE NOT NULL,
    amount_paise BIGINT NOT NULL,
    paid_amount_paise BIGINT NOT NULL DEFAULT 0,
    late_fee_paise BIGINT NOT NULL DEFAULT 0,
    status ENUM('UPCOMING','PENDING','PARTIALLY_PAID','PAID','OVERDUE','SKIPPED','CANCELLED') NOT NULL DEFAULT 'UPCOMING',
    is_estimated TINYINT(1) NOT NULL DEFAULT 0,
    paid_date DATE NULL,
    server_version BIGINT NOT NULL DEFAULT 1,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_bill_occ_key (workspace_id, occurrence_key),
    INDEX idx_bills_ws_due (workspace_id, due_date, status),
    CONSTRAINT fk_bills_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS parties (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    name VARCHAR(150) NOT NULL,
    party_type ENUM('CUSTOMER','SUPPLIER','BOTH') NOT NULL,
    phone VARCHAR(30) NULL,
    gstin VARCHAR(20) NULL,
    opening_balance_paise BIGINT NOT NULL DEFAULT 0,
    current_balance_paise BIGINT NOT NULL DEFAULT 0,
    credit_limit_paise BIGINT NOT NULL DEFAULT 0,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    server_version BIGINT NOT NULL DEFAULT 1,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_parties_ws (workspace_id, party_type),
    CONSTRAINT fk_parties_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS party_ledger_entries (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    party_id CHAR(36) NOT NULL,
    entry_type ENUM('YOU_GAVE','YOU_GOT','PURCHASE_CREDIT','SUPPLIER_PAYMENT','ADJUSTMENT') NOT NULL,
    amount_paise BIGINT NOT NULL,
    signed_delta_paise BIGINT NOT NULL,
    running_balance_paise BIGINT NOT NULL,
    entry_date DATE NOT NULL,
    due_date DATE NULL,
    description VARCHAR(255) NULL,
    linked_invoice_id CHAR(36) NULL,
    is_reversed TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ledger_party (workspace_id, party_id, entry_date),
    CONSTRAINT fk_ledger_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT fk_ledger_party FOREIGN KEY (party_id) REFERENCES parties(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS products (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    name VARCHAR(160) NOT NULL,
    sku VARCHAR(64) NULL,
    hsn_code VARCHAR(20) NULL,
    unit VARCHAR(24) NOT NULL DEFAULT 'Pcs',
    gst_rate DECIMAL(5,2) NOT NULL DEFAULT 18.00,
    purchase_price_paise BIGINT NOT NULL DEFAULT 0,
    selling_price_paise BIGINT NOT NULL DEFAULT 0,
    weighted_avg_cost_paise BIGINT NOT NULL DEFAULT 0,
    current_stock DECIMAL(14,3) NOT NULL DEFAULT 0.000,
    min_stock_level DECIMAL(14,3) NOT NULL DEFAULT 5.000,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    server_version BIGINT NOT NULL DEFAULT 1,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_products_ws (workspace_id, is_active),
    CONSTRAINT fk_products_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS stock_movements (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    product_id CHAR(36) NOT NULL,
    movement_type ENUM('OPENING','PURCHASE','SALE','SALES_RETURN','PURCHASE_RETURN','DAMAGED','ADJUSTMENT') NOT NULL,
    quantity_delta DECIMAL(14,3) NOT NULL,
    unit_cost_paise BIGINT NOT NULL,
    balance_after DECIMAL(14,3) NOT NULL,
    reference_id CHAR(36) NULL,
    notes VARCHAR(255) NULL,
    movement_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_stock_prod (workspace_id, product_id, movement_date),
    CONSTRAINT fk_stock_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT fk_stock_prod FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS invoices (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    party_id CHAR(36) NOT NULL,
    document_type ENUM('SALES_INVOICE','QUOTATION','PROFORMA','CREDIT_NOTE','PURCHASE_INVOICE') NOT NULL,
    invoice_number VARCHAR(64) NOT NULL,
    invoice_date DATE NOT NULL,
    due_date DATE NOT NULL,
    is_gst_enabled TINYINT(1) NOT NULL DEFAULT 1,
    is_inter_state TINYINT(1) NOT NULL DEFAULT 0,
    subtotal_taxable_paise BIGINT NOT NULL,
    discount_paise BIGINT NOT NULL DEFAULT 0,
    cgst_paise BIGINT NOT NULL DEFAULT 0,
    sgst_paise BIGINT NOT NULL DEFAULT 0,
    igst_paise BIGINT NOT NULL DEFAULT 0,
    grand_total_paise BIGINT NOT NULL,
    paid_amount_paise BIGINT NOT NULL DEFAULT 0,
    status ENUM('DRAFT','ISSUED','PARTIALLY_PAID','PAID','OVERDUE','CANCELLED','REFUNDED') NOT NULL DEFAULT 'ISSUED',
    server_version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_invoice_num (workspace_id, document_type, invoice_number),
    INDEX idx_invoices_ws_date (workspace_id, invoice_date),
    CONSTRAINT fk_invoices_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT fk_invoices_party FOREIGN KEY (party_id) REFERENCES parties(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS journal_entries (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    entry_date DATE NOT NULL,
    reference_type VARCHAR(40) NOT NULL,
    reference_id CHAR(36) NOT NULL,
    narration VARCHAR(255) NOT NULL,
    total_amount_paise BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_je_ws_date (workspace_id, entry_date),
    CONSTRAINT fk_je_ws FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS journal_entry_lines (
    id CHAR(36) PRIMARY KEY,
    journal_entry_id CHAR(36) NOT NULL,
    workspace_id CHAR(36) NOT NULL,
    account_code VARCHAR(16) NOT NULL,
    account_name VARCHAR(120) NOT NULL,
    account_class ENUM('ASSET','LIABILITY','EQUITY','INCOME','EXPENSE') NOT NULL,
    debit_paise BIGINT NOT NULL DEFAULT 0,
    credit_paise BIGINT NOT NULL DEFAULT 0,
    INDEX idx_jel_ws_code (workspace_id, account_code),
    CONSTRAINT fk_jel_entry FOREIGN KEY (journal_entry_id) REFERENCES journal_entries(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sync_idempotency_log (
    idempotency_key CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id CHAR(36) NOT NULL,
    device_id VARCHAR(120) NOT NULL,
    processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_sync_ws (workspace_id, processed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS audit_logs (
    id CHAR(36) PRIMARY KEY,
    workspace_id CHAR(36) NOT NULL,
    actor_user_id CHAR(36) NULL,
    action VARCHAR(64) NOT NULL,
    entity_type VARCHAR(48) NOT NULL,
    entity_id CHAR(36) NOT NULL,
    summary VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_audit_ws (workspace_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET FOREIGN_KEY_CHECKS = 1;
