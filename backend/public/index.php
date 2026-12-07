<?php
declare(strict_types=1);

/**
 * ApexMoney REST API Front Controller (/api/v1/)
 * Compatible with PHP 8.2+ on affordable shared hosting and VPS environments.
 */

require_once __DIR__ . '/../services/AccountingAndSyncService.php';

header('Content-Type: application/json; charset=utf-8');
header('X-Content-Type-Options: nosniff');

$requestId = apex_uuid_v4();
$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
$path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
$path = preg_replace('#^/api/v1#', '', $path);

function json_response(int $status, bool $success, mixed $data = null, ?string $errorCode = null, ?string $message = null): never {
    global $requestId;
    http_response_code($status);
    echo json_encode([
        'success' => $success,
        'data' => $data,
        'errorCode' => $errorCode,
        'message' => $message,
        'requestId' => $requestId,
    ], JSON_UNESCAPED_UNICODE);
    exit;
}

function read_json_body(): array {
    $raw = file_get_contents('php://input') ?: '';
    $decoded = json_decode($raw, true);
    return is_array($decoded) ? $decoded : [];
}

function sign_jwt(array $payload): string {
    $secret = getenv('JWT_SECRET') ?: 'change-me-in-production';
    $header = rtrim(strtr(base64_encode(json_encode(['alg' => 'HS256', 'typ' => 'JWT'])), '+/', '-_'), '=');
    $body = rtrim(strtr(base64_encode(json_encode($payload)), '+/', '-_'), '=');
    $sig = rtrim(strtr(base64_encode(hash_hmac('sha256', "$header.$body", $secret, true)), '+/', '-_'), '=');
    return "$header.$body.$sig";
}

function verify_bearer_user_id(): string {
    $auth = $_SERVER['HTTP_AUTHORIZATION'] ?? '';
    if (!preg_match('/^Bearer\s+(.+)$/i', $auth, $m)) {
        json_response(401, false, null, 'UNAUTHORIZED', 'Missing Bearer token');
    }
    $parts = explode('.', $m[1]);
    if (count($parts) !== 3) {
        json_response(401, false, null, 'INVALID_TOKEN', 'Malformed JWT');
    }
    $secret = getenv('JWT_SECRET') ?: 'change-me-in-production';
    $expected = rtrim(strtr(base64_encode(hash_hmac('sha256', "$parts[0].$parts[1]", $secret, true)), '+/', '-_'), '=');
    if (!hash_equals($expected, $parts[2])) {
        json_response(401, false, null, 'INVALID_SIGNATURE', 'Token signature verification failed');
    }
    $payload = json_decode(base64_decode(strtr($parts[1], '-_', '+/')), true);
    if (!is_array($payload) || ($payload['exp'] ?? 0) < time()) {
        json_response(401, false, null, 'TOKEN_EXPIRED', 'Access token has expired');
    }
    return (string)($payload['sub'] ?? '');
}

try {
    if ($method === 'GET' && $path === '/sync/status') {
        json_response(200, true, ['serverTime' => time(), 'apiVersion' => 'v1']);
    }

    if ($method === 'POST' && $path === '/auth/register') {
        $body = read_json_body();
        $email = strtolower(trim((string)($body['email'] ?? '')));
        $password = (string)($body['password'] ?? '');
        $name = trim((string)($body['fullName'] ?? 'ApexMoney User'));
        if (!filter_var($email, FILTER_VALIDATE_EMAIL) || strlen($password) < 8) {
            json_response(422, false, null, 'VALIDATION_ERROR', 'Valid email and 8+ character password required');
        }
        $db = apex_db();
        $id = apex_uuid_v4();
        $hash = password_hash($password, PASSWORD_ARGON2ID);
        $stmt = $db->prepare('INSERT INTO users (id, email, password_hash, full_name) VALUES (?, ?, ?, ?)');
        $stmt->bind_param('ssss', $id, $email, $hash, $name);
        $stmt->execute();
        $stmt->close();

        $access = sign_jwt(['sub' => $id, 'email' => $email, 'exp' => time() + 3600]);
        json_response(201, true, ['userId' => $id, 'accessToken' => $access]);
    }

    if ($method === 'POST' && $path === '/auth/login') {
        $body = read_json_body();
        $email = strtolower(trim((string)($body['email'] ?? '')));
        $password = (string)($body['password'] ?? '');
        $db = apex_db();
        $stmt = $db->prepare('SELECT id, password_hash FROM users WHERE email = ? LIMIT 1');
        $stmt->bind_param('s', $email);
        $stmt->execute();
        $user = $stmt->get_result()->fetch_assoc();
        $stmt->close();

        if (!$user || !password_verify($password, $user['password_hash'])) {
            json_response(401, false, null, 'INVALID_CREDENTIALS', 'Invalid email or password');
        }
        $access = sign_jwt(['sub' => $user['id'], 'email' => $email, 'exp' => time() + 3600]);
        json_response(200, true, ['accessToken' => $access]);
    }

    if ($method === 'POST' && $path === '/sync/push') {
        $userId = verify_bearer_user_id();
        $body = read_json_body();
        $deviceId = (string)($body['deviceId'] ?? 'unknown');
        $items = is_array($body['items'] ?? null) ? $body['items'] : [];
        $result = apex_process_sync_push(apex_db(), $userId, $deviceId, $items);
        json_response(200, true, $result);
    }

    if ($method === 'GET' && $path === '/reports/profit-loss') {
        $userId = verify_bearer_user_id();
        $wsId = (string)($_GET['workspaceId'] ?? '');
        $db = apex_db();
        if (!apex_verify_workspace_permission($db, $userId, $wsId, ['OWNER', 'ADMIN', 'ACCOUNTANT', 'VIEWER'])) {
            json_response(403, false, null, 'FORBIDDEN', 'Unauthorized workspace access');
        }
        $stmt = $db->prepare(
            "SELECT account_code, SUM(debit_paise) AS dr, SUM(credit_paise) AS cr
             FROM journal_entry_lines WHERE workspace_id = ? GROUP BY account_code"
        );
        $stmt->bind_param('s', $wsId);
        $stmt->execute();
        $rows = $stmt->get_result()->fetch_all(MYSQLI_ASSOC);
        $stmt->close();
        json_response(200, true, ['accounts' => $rows]);
    }

    json_response(404, false, null, 'NOT_FOUND', "Endpoint not found: $method $path");
} catch (Throwable $e) {
    json_response(500, false, null, 'SERVER_ERROR', 'Internal server error');
}
