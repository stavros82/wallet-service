# Wallet Service gRPC Test Suite
# Usage: powershell -ExecutionPolicy Bypass -File test.ps1

$GRPC_ADDR = "localhost:9090"
$GRPCURL   = "$PSScriptRoot\grpcurl.exe"
$PASS      = 0
$FAIL      = 0

# Download grpcurl if not present
if (-not (Test-Path $GRPCURL)) {
    Write-Host "Downloading grpcurl..." -ForegroundColor Yellow
    $zip = "$PSScriptRoot\grpcurl.zip"
    Invoke-WebRequest -Uri "https://github.com/fullstorydev/grpcurl/releases/download/v1.9.1/grpcurl_1.9.1_windows_x86_64.zip" -OutFile $zip
    Expand-Archive -Path $zip -DestinationPath $PSScriptRoot -Force
    Remove-Item $zip
    Write-Host "grpcurl ready." -ForegroundColor Green
}

function Invoke-Grpc($method, $payload) {
    $out = cmd /c "echo $payload | `"$GRPCURL`" -plaintext -d @ $GRPC_ADDR wallet.WalletService/$method" 2>&1
    return @{ Output = $out; Success = ($LASTEXITCODE -eq 0) }
}

function Assert-Pass($name, $result) {
    if ($result.Success) {
        Write-Host "  PASS  $name" -ForegroundColor Green
        Write-Host "        $($result.Output)" -ForegroundColor DarkGray
        $script:PASS++
    } else {
        Write-Host "  FAIL  $name" -ForegroundColor Red
        Write-Host "        $($result.Output)" -ForegroundColor DarkRed
        $script:FAIL++
    }
}

function Assert-Fail($name, $result) {
    if (-not $result.Success) {
        Write-Host "  PASS  $name (got expected error)" -ForegroundColor Green
        Write-Host "        $($result.Output -join ' ')" -ForegroundColor DarkGray
        $script:PASS++
    } else {
        Write-Host "  FAIL  $name (expected error but got success)" -ForegroundColor Red
        Write-Host "        $($result.Output)" -ForegroundColor DarkRed
        $script:FAIL++
    }
}

function Get-WalletBalance($playerId) {
    $r = Invoke-Grpc "GetBalance" "{`"player_id`": $playerId}"
    if ($r.Success) { return [long]($r.Output | ConvertFrom-Json).balance }
    return $null
}

# ---------------------------------------------------------------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " 1. Basic Scenarios" -ForegroundColor Cyan
Write-Host "============================================================"

Assert-Pass "GetBalance player 1"        (Invoke-Grpc "GetBalance" '{"player_id": 1}')
Assert-Pass "GetBalance player 2 (EUR)"  (Invoke-Grpc "GetBalance" '{"player_id": 2}')
Assert-Pass "GetBalance player 3 (zero)" (Invoke-Grpc "GetBalance" '{"player_id": 3}')
Assert-Fail "GetBalance not found"       (Invoke-Grpc "GetBalance" '{"player_id": 99999}')

# ---------------------------------------------------------------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " 2. Credit & Debit" -ForegroundColor Cyan
Write-Host "============================================================"

Assert-Pass "Credit player 1"          (Invoke-Grpc "Credit" '{"transaction_id":"test-credit-001","player_id":1,"currency":"USD","amount":50000,"provider_id":"test"}')
Assert-Pass "Credit duplicate"         (Invoke-Grpc "Credit" '{"transaction_id":"test-credit-001","player_id":1,"currency":"USD","amount":50000,"provider_id":"test"}')
Assert-Pass "Debit player 1"           (Invoke-Grpc "Debit"  '{"transaction_id":"test-debit-001","player_id":1,"currency":"USD","amount":10000,"provider_id":"test"}')
Assert-Pass "Debit duplicate"          (Invoke-Grpc "Debit"  '{"transaction_id":"test-debit-001","player_id":1,"currency":"USD","amount":10000,"provider_id":"test"}')
Assert-Fail "Debit insufficient funds" (Invoke-Grpc "Debit"  '{"transaction_id":"test-debit-overdraft","player_id":1,"currency":"USD","amount":999999999,"provider_id":"test"}')
Assert-Fail "Debit currency mismatch"  (Invoke-Grpc "Debit"  '{"transaction_id":"test-debit-currency","player_id":1,"currency":"EUR","amount":1000,"provider_id":"test"}')

# ---------------------------------------------------------------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " 3. Concurrent Debits (10 threads, unique txn IDs)" -ForegroundColor Cyan
Write-Host "============================================================"

$balanceBefore = Get-WalletBalance 1
Write-Host "  Balance before: $balanceBefore"

$jobs = 1..10 | ForEach-Object {
    $txnId = "txn-cd-$([guid]::NewGuid())"
    Start-Job -ScriptBlock {
        param($addr, $exe, $txnId)
        $payload = '{"transaction_id":"' + $txnId + '","player_id":1,"currency":"USD","amount":1000,"provider_id":"test"}'
        $out = cmd /c "echo $payload | `"$exe`" -plaintext -d @ $addr wallet.WalletService/Debit" 2>&1
        @{ ExitCode = $LASTEXITCODE; Output = $out }
    } -ArgumentList $GRPC_ADDR, $GRPCURL, $txnId
}

$results      = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job
$succeeded    = ($results | Where-Object { $_.ExitCode -eq 0 }).Count
$rejected     = ($results | Where-Object { $_.ExitCode -ne 0 }).Count
$balanceAfter = Get-WalletBalance 1
$expected     = $balanceBefore - ($succeeded * 1000)

Write-Host "  Succeeded: $succeeded  |  Rejected: $rejected"
Write-Host "  Balance after: $balanceAfter  |  Expected: $expected"

if ($null -ne $balanceAfter -and $balanceAfter -eq $expected -and $balanceAfter -ge 0) {
    Write-Host "  PASS  Balance correct, no negative" -ForegroundColor Green; $PASS++
} else {
    Write-Host "  FAIL  Balance mismatch or negative!" -ForegroundColor Red; $FAIL++
}

# ---------------------------------------------------------------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " 4. Concurrent Credits (10 threads, unique txn IDs)" -ForegroundColor Cyan
Write-Host "============================================================"

$balanceBefore = Get-WalletBalance 1
Write-Host "  Balance before: $balanceBefore"

$jobs = 1..10 | ForEach-Object {
    $txnId = "txn-cc-$([guid]::NewGuid())"
    Start-Job -ScriptBlock {
        param($addr, $exe, $txnId)
        $payload = '{"transaction_id":"' + $txnId + '","player_id":1,"currency":"USD","amount":5000,"provider_id":"test"}'
        for ($i = 0; $i -lt 10; $i++) {
            $out = cmd /c "echo $payload | `"$exe`" -plaintext -d @ $addr wallet.WalletService/Credit" 2>&1
            if ($LASTEXITCODE -eq 0) { return @{ ExitCode = 0; Output = $out } }
            Start-Sleep -Milliseconds (200 * ($i + 1))
        }
        @{ ExitCode = 1; Output = $out }
    } -ArgumentList $GRPC_ADDR, $GRPCURL, $txnId
}

$results      = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job
$succeeded    = ($results | Where-Object { $_.ExitCode -eq 0 }).Count
$failed       = ($results | Where-Object { $_.ExitCode -ne 0 }).Count
$balanceAfter = Get-WalletBalance 1
$expected     = $balanceBefore + ($succeeded * 5000)

Write-Host "  Succeeded: $succeeded  |  Failed: $failed"
Write-Host "  Balance after: $balanceAfter  |  Expected: $expected"

if ($null -ne $balanceAfter -and $balanceAfter -eq $expected -and $failed -eq 0) {
    Write-Host "  PASS  All credits applied exactly once" -ForegroundColor Green; $PASS++
} else {
    Write-Host "  FAIL  Balance mismatch or failures!" -ForegroundColor Red; $FAIL++
}

# ---------------------------------------------------------------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " 5. Duplicate Idempotency (10 threads, same txn ID)" -ForegroundColor Cyan
Write-Host "============================================================"

$sharedTxnId  = "txn-dup-$([guid]::NewGuid())"
$firstPayload = '{"transaction_id":"' + $sharedTxnId + '","player_id":2,"currency":"EUR","amount":1000,"provider_id":"test"}'
cmd /c "echo $firstPayload | `"$GRPCURL`" -plaintext -d @ $GRPC_ADDR wallet.WalletService/Credit" | Out-Null

$jobs = 1..10 | ForEach-Object {
    Start-Job -ScriptBlock {
        param($addr, $exe, $txnId)
        $payload = '{"transaction_id":"' + $txnId + '","player_id":2,"currency":"EUR","amount":1000,"provider_id":"test"}'
        for ($i = 0; $i -lt 10; $i++) {
            $out = cmd /c "echo $payload | `"$exe`" -plaintext -d @ $addr wallet.WalletService/Credit" 2>&1
            if ($LASTEXITCODE -eq 0) { return @{ ExitCode = 0; Output = $out } }
            Start-Sleep -Milliseconds (200 * ($i + 1))
        }
        @{ ExitCode = 1; Output = $out }
    } -ArgumentList $GRPC_ADDR, $GRPCURL, $sharedTxnId
}

$results = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job
$allTrue = ($results | Where-Object { $_.ExitCode -eq 0 } | ForEach-Object {
    ($_.Output | ConvertFrom-Json).duplicate
} | Where-Object { $_ -eq $true }).Count

Write-Host "  Duplicate=true responses: $allTrue / 10"

if ($allTrue -eq 10) {
    Write-Host "  PASS  All 10 returned duplicate=true" -ForegroundColor Green; $PASS++
} else {
    Write-Host "  FAIL  Some requests were not marked as duplicate!" -ForegroundColor Red; $FAIL++
}

# ---------------------------------------------------------------
Write-Host ""
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host " Results: $PASS passed, $FAIL failed" -ForegroundColor $(if ($FAIL -eq 0) { "Green" } else { "Red" })
Write-Host "============================================================"
Write-Host ""
