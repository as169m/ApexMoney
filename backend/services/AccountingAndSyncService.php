<?php
declare(strict_types=1);

/**
 * ApexMoney Procedural Services: Double-Entry Accounting, RBAC Authorization & Idempotent Sync.
 * Uses MySQLi prepared statements exclusively (zero string-concatenated SQL).
 */

function apex_db(): mysqli {
    static $conn = null;
    if ($conn instanceof mysqli) {
        return $conn;
    }
    $host = getenv('DB_HOST') ?: '127.0.0.1';
    $user = getenv('DB_USER') ?: 'root';
    $pass = getenv('DB_PASS') ?: '';
    $name = getenv('DB_NAME') ?: 'apexmoney';
    $port = (int)(getenv('DB_PORT') ?: 3306);

    mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
    $conn = new mysqli($host, $user, $pass, $name, $port);
    $conn->set_charset('utf8mb4');
    return $conn;
}

function apex_uuid_v4(): string {
    $data = random_bytes(16);
    $data[6] = chr((ord($data[6]) & 0x0f) | 0x40);
    $data[8] = chr((ord($data[8]) & 0x3f) | 0x80);
    return vsprintf('%s%s-%s-%s-%s-%s%s%s', str_split(bin2hex($data), 4));
}

function apex_verify_workspace_permission(mysqli $db, string $userId, string $workspaceId, array $allowedRoles): bool {
    $stmt = $db->prepare(
        'SELECT role FROM workspace_members WHERE workspace_id = ? AND user_id = ? AND is_active = 1 LIMIT 1'
    );
    $stmt->bind_param('ss', $workspaceId, $userId);
    $stmt->execute();
    $res = $stmt->get_result()->fetch_assoc();
    $stmt->close();
    if (!$res) {
        return false;
    }
    return in_array($res['role'], $allowedRoles, true);
}

/**
 * Posts a balanced double-entry journal inside an active MySQL transaction.
 */
function apex_post_balanced_journal(
    mysqli $db,
    string $workspaceId,
    string $entryDate,
    string $refType,
    string $refId,
    string $narration,
    array $lines
): string {
    $totalDr = 0;
    $totalCr = 0;
    foreach ($lines as $line) {
        $totalDr += (int)($line['debit_paise'] ?? 0);
        $totalCr += (int)($line['credit_paise'] ?? 0);
    }
    if ($totalDr <= 0 || $totalDr !== $totalCr) {
        throw new InvalidArgumentException("Unbalanced journal entry: DR=$totalDr CR=$totalCr");
    }

    $entryId = apex_uuid_v4();
    $stmt = $db->prepare(
        'INSERT INTO journal_entries (id, workspace_id, entry_date, reference_type, reference_id, narration, total_amount_paise)
         VALUES (?, ?, ?, ?, ?, ?, ?)'
    );
    $stmt->bind_param('ssssssi', $entryId, $workspaceId, $entryDate, $refType, $refId, $narration, $totalDr);
    $stmt->execute();
    $stmt->close();

    $lineStmt = $db->prepare(
        'INSERT INTO journal_entry_lines (id, journal_entry_id, workspace_id, account_code, account_name, account_class, debit_paise, credit_paise)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)'
    );
    foreach ($lines as $line) {
        $lineId = apex_uuid_v4();
        $dr = (int)($line['debit_paise'] ?? 0);
        $cr = (int)($line['credit_paise'] ?? 0);
        $lineStmt->bind_param(
            'ssssssii',
            $lineId,
            $entryId,
            $workspaceId,
            $line['account_code'],
            $line['account_name'],
            $line['account_class'],
            $dr,
            $cr
        );
        $lineStmt->execute();
    }
    $lineStmt->close();
    return $entryId;
}

/**
 * Concurrency-safe invoice sequence allocation using row-level lock (SELECT ... FOR UPDATE).
 */
function apex_allocate_invoice_number(mysqli $db, string $workspaceId, string $docType): string {
    $stmt = $db->prepare('SELECT invoice_prefix, next_invoice_seq FROM workspaces WHERE id = ? FOR UPDATE');
    $stmt->bind_param('s', $workspaceId);
    $stmt->execute();
    $row = $stmt->get_result()->fetch_assoc();
    $stmt->close();
    if (!$row) {
        throw new RuntimeException('Workspace not found');
    }
    $seq = (int)$row['next_invoice_seq'];
    $prefix = match ($docType) {
        'QUOTATION' => 'QTN',
        'PURCHASE_INVOICE' => 'PUR',
        default => ($row['invoice_prefix'] ?: 'INV')
    };
    $nextSeq = $seq + 1;
    $upd = $db->prepare('UPDATE workspaces SET next_invoice_seq = ? WHERE id = ?');
    $upd->bind_param('is', $nextSeq, $workspaceId);
    $upd->execute();
    $upd->close();

    return sprintf('%s-%04d', $prefix, $seq);
}

/**
 * Idempotent batch sync processor rejecting duplicate keys and verifying workspace access.
 */
function apex_process_sync_push(mysqli $db, string $userId, string $deviceId, array $items): array {
    $processed = 0;
    $conflicts = [];

    $db->begin_transaction();
    try {
        foreach ($items as $item) {
            $idemKey = (string)($item['idempotencyKey'] ?? '');
            $wsId = (string)($item['workspaceId'] ?? '');
            $entityType = (string)($item['entityType'] ?? '');
            $entityId = (string)($item['entityId'] ?? '');

            if ($idemKey === '' || $wsId === '') {
                continue;
            }
            if (!apex_verify_workspace_permission($db, $userId, $wsId, ['OWNER', 'ADMIN', 'ACCOUNTANT', 'SALESPERSON', 'INVENTORY_MANAGER'])) {
                $conflicts[] = $entityId;
                continue;
            }

            $chk = $db->prepare('SELECT idempotency_key FROM sync_idempotency_log WHERE idempotency_key = ? LIMIT 1');
            $chk->bind_param('s', $idemKey);
            $chk->execute();
            $exists = $chk->get_result()->fetch_assoc();
            $chk->close();
            if ($exists) {
                $processed++;
                continue;
            }

            $ins = $db->prepare(
                'INSERT INTO sync_idempotency_log (idempotency_key, workspace_id, entity_type, entity_id, device_id)
                 VALUES (?, ?, ?, ?, ?)'
            );
            $ins->bind_param('sssss', $idemKey, $wsId, $entityType, $entityId, $deviceId);
            $ins->execute();
            $ins->close();

            $auditId = apex_uuid_v4();
            $summary = "Synced $entityType ($entityId) from $deviceId";
            $aud = $db->prepare(
                'INSERT INTO audit_logs (id, workspace_id, actor_user_id, action, entity_type, entity_id, summary)
                 VALUES (?, ?, ?, "SYNC_PUSH", ?, ?, ?)'
            );
            $aud->bind_param('ssssss', $auditId, $wsId, $userId, $entityType, $entityId, $summary);
            $aud->execute();
            $aud->close();
            $processed++;
        }
        $db->commit();
    } catch (Throwable $e) {
        $db->rollback();
        throw $e;
    }

    return ['processedCount' => $processed, 'conflictIds' => $conflicts];
}
